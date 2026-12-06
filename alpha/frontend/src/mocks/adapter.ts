import type { AxiosRequestConfig } from "axios";
import type { Schema, Meeting, ActionItem, Question, User } from "../api/types";
import fixture from "./fixtures.json";
import { ruleActions } from "./ruleActions";
import type { ApiError } from "../utils/error";
type Bundle = {
  meeting: Meeting;
  minutes: Schema["MinutesResponse"];
  transcript: Schema["TranscriptResponse"];
  actions: ActionItem[];
  questions: Question[];
  startedAt?: number;
  ruleVersion?: number;
};
type Database = { version: 1; bundles: Bundle[]; keys: Record<string, number> };
const key = "meetingaction.mock.v1";
const copy = <T>(value: T): T => JSON.parse(JSON.stringify(value));
const now = () => new Date().toISOString();
function initial(): Database {
  return {
    version: 1,
    keys: {},
    bundles: [
      {
        meeting: copy(fixture.meeting) as Meeting,
        minutes: copy(fixture.minutes) as Schema["MinutesResponse"],
        transcript: copy(fixture.transcript),
        actions: copy(fixture.actions.items) as ActionItem[],
        questions: copy(fixture.questions.items) as Question[],
      },
    ],
  };
}
function read(): Database {
  try {
    const saved = JSON.parse(localStorage.getItem(key) || "null");
    if (saved?.version === 1) return saved;
  } catch {}
  return initial();
}
let db = read();
function persist() {
  localStorage.setItem(key, JSON.stringify(db));
}
function fail(code: string, status = 400, message = code): never {
  throw { code, status, message, traceId: "local-mock" } satisfies ApiError;
}
function user(): User {
  const token = localStorage.getItem("token");
  if (!token?.startsWith("mock:")) return fail("AUTH_002", 401);
  const [, username, expires] = token.split(":");
  if (Number(expires) < Date.now()) return fail("AUTH_002", 401);
  const account = fixture.accounts[username as keyof typeof fixture.accounts];
  if (!account) return fail("AUTH_002", 401);
  return account.user as User;
}
function stats(items: ActionItem[]): Schema["ActionStats"] {
  const count = (status: string) =>
    items.filter((a) => a.status === status).length;
  const confirmed = count("CONFIRMED"),
    inProgress = count("IN_PROGRESS"),
    done = count("DONE");
  return {
    total: items.length,
    pending: count("PENDING"),
    confirmed,
    inProgress,
    done,
    cancelled: count("CANCELLED"),
    completionRate: done / (confirmed + inProgress + done || 1),
  };
}
function refreshAction(a: ActionItem, b: Bundle) {
  a.ownerName =
    b.meeting.members.find((m) => m.id === a.ownerMemberId)?.name ?? null;
  a.blockReasons =
    a.status !== "PENDING"
      ? ["当前状态不可确认"]
      : !a.ownerMemberId
        ? ["负责人未绑定"]
        : !a.deadline
          ? ["截止日期未填写"]
          : a.deadline < b.meeting.meetingDate
            ? ["截止日期不能早于会议日期"]
            : [];
  a.confirmable = a.status === "PENDING" && a.blockReasons.length === 0;
  a.updatedAt = now();
}
function actionRecord(id: number) {
  const bundle = db.bundles.find((b) => b.actions.some((a) => a.id === id));
  if (!bundle) return fail("ACTION_005", 404);
  return { bundle, item: bundle.actions.find((a) => a.id === id)! };
}
function patchAction(id: number, data: Schema["ActionPatchRequest"]) {
  const { bundle, item } = actionRecord(id);
  if (data.action === "CONFIRM") {
    if (item.status !== "PENDING") return fail("ACTION_003", 409);
    if (!item.ownerMemberId) return fail("ACTION_001", 409);
    if (!item.deadline || item.deadline < bundle.meeting.meetingDate)
      return fail("ACTION_002", 400);
    item.status = "CONFIRMED";
    item.confirmedAt = now();
  } else if (data.action === "UPDATE") {
    if (item.status !== "PENDING") return fail("ACTION_004");
    if (
      data.task !== undefined &&
      (!data.task.trim() || data.task.length > 500)
    )
      return fail("COMMON_400");
    if (data.deadline && data.deadline < bundle.meeting.meetingDate)
      return fail("ACTION_002");
    if (
      data.ownerMemberId &&
      !bundle.meeting.members.some((m) => m.id === data.ownerMemberId)
    )
      return fail("ACTION_001", 409);
    if (data.task !== undefined) item.task = data.task;
    if (data.ownerMemberId !== undefined)
      item.ownerMemberId = data.ownerMemberId;
    if (data.deadline !== undefined) item.deadline = data.deadline;
  } else {
    const next = { START: "IN_PROGRESS", DONE: "DONE", CANCEL: "CANCELLED" }[
      data.action
    ];
    if (
      (data.action === "START" && item.status !== "CONFIRMED") ||
      (data.action === "DONE" && item.status !== "IN_PROGRESS") ||
      (data.action === "CANCEL" &&
        ["DONE", "CANCELLED"].includes(item.status)) ||
      !next
    )
      return fail("ACTION_004");
    item.status = next as Schema["ActionStatus"];
  }
  refreshAction(item, bundle);
  persist();
  return item;
}
function complete(bundle: Bundle) {
  bundle.meeting.status = "READY";
  bundle.minutes.status = "READY";
  bundle.meeting.updatedAt = now();
  persist();
}
function listItem(bundle: Bundle): Schema["MeetingListItem"] {
  const m = bundle.meeting;
  return {
    id: m.id,
    title: m.title,
    meetingDate: m.meetingDate,
    durationMin: m.durationMin,
    status: m.status,
    actionCount: bundle.actions.length,
    pendingCount: bundle.actions.filter((a) => a.status === "PENDING").length,
    createdAt: m.createdAt,
  };
}
function dispatch(config: AxiosRequestConfig): unknown {
  db = read();
  const path = config.url || "",
    method = (config.method || "GET").toUpperCase(),
    data = config.data || {};
  if (path === "/auth/login" && method === "POST") {
    const account =
      fixture.accounts[data.username as keyof typeof fixture.accounts];
    if (!account || account.password !== data.password)
      return fail("AUTH_001", 401);
    return {
      token: `mock:${account.username}:${Date.now() + 7200000}`,
      expiresIn: 7200,
      user: account.user,
    };
  }
  const currentUser = user();
  // Backfill old custom meetings once, without replacing edited tasks or answers.
  let migrated = false;
  for (const b of db.bundles) {
    if (b.meeting.id === 101 || b.ruleVersion === 1) continue;
    const firstId =
      Math.max(
        10000,
        ...db.bundles.flatMap((x) => x.actions.map((a) => a.id)),
      ) + 1;
    const generated = ruleActions(b.meeting, b.transcript, firstId);
    b.actions.push(...generated.actions);
    b.questions.push(...generated.questions);
    b.ruleVersion = 1;
    migrated = true;
  }
  if (migrated) persist();
  if (path === "/auth/me") return currentUser;
  if (path === "/dashboard/summary") {
    const items = db.bundles.flatMap((b) => b.actions),
      s = stats(items);
    const today = new Date().toLocaleDateString("en-CA");
    return {
      meetingCount: db.bundles.length,
      pendingActionCount: s.pending,
      completionRate: s.completionRate,
      recentMeetings: db.bundles.slice().reverse().slice(0, 5).map(listItem),
      todayTodos: items
        .filter(
          (a) =>
            a.deadline &&
            a.deadline <= today &&
            !["DONE", "CANCELLED"].includes(a.status),
        )
        .map((a) => ({
          id: a.id,
          meetingId: a.meetingId,
          task: a.task,
          deadline: a.deadline!,
          status: a.status,
        })),
      agentHealth: {
        successRate: 1,
        totalRuns: db.bundles.filter((b) => b.meeting.status === "READY")
          .length,
        lastStatus: "SUCCESS",
        lastRunAt: fixture.meeting.updatedAt,
      },
    } satisfies Schema["DashboardSummary"];
  }
  if (path === "/meetings" && method === "GET") {
    const params = config.params || {};
    const all = db.bundles
      .map(listItem)
      .reverse()
      .filter(
        (m) =>
          (!params.status || m.status === params.status) &&
          (!params.keyword ||
            m.title
              .toLowerCase()
              .includes(String(params.keyword).toLowerCase())),
      );
    const page = Number(params.page) || 1,
      size = Number(params.size) || 20;
    return {
      items: all.slice((page - 1) * size, page * size),
      total: all.length,
      page,
      size,
    };
  }
  if (path === "/meetings" && method === "POST") {
    const body = data as Schema["MeetingCreateRequest"];
    if (
      !body.title?.trim() ||
      body.title.length > 120 ||
      !body.meetingDate ||
      !body.rawText ||
      body.rawText.trim().length < 20 ||
      body.rawText.length > 20000 ||
      !Number.isInteger(body.durationMin) ||
      body.durationMin < 1 ||
      body.durationMin > 1440
    )
      return fail("MEETING_001");
    const requestKey = String(config.headers?.["Idempotency-Key"] || "");
    if (requestKey && db.keys[requestKey]) {
      const existing = db.bundles.find(
        (b) => b.meeting.id === db.keys[requestKey],
      )!;
      return { id: existing.meeting.id, status: existing.meeting.status };
    }
    const id = Math.max(...db.bundles.map((b) => b.meeting.id)) + 1;
    const lines = body.rawText.split(/\r?\n/).filter((t) => t.trim());
    const names = body.members?.length
      ? body.members
      : [
          ...new Set(
            lines
              .filter((t) => t.includes("："))
              .map((t) => t.split("：")[0].slice(0, 40)),
          ),
        ]
          .slice(0, 50)
          .map((name) => ({ name }));
    const meeting: Meeting = {
      id,
      title: body.title,
      meetingDate: body.meetingDate,
      durationMin: body.durationMin,
      rawText: body.rawText,
      status: "DRAFT",
      createdAt: now(),
      updatedAt: now(),
      members: names.map((m, i) => ({
        id: id * 100 + i,
        name: m.name,
        alias: "alias" in m && typeof m.alias === "string" ? m.alias : null,
      })),
    };
    const transcript: Schema["TranscriptResponse"] = {
      meetingId: id,
      items: lines.map((line, i) => ({
        refCode: `P${i + 1}`,
        speaker: line.includes("：") ? line.split("：")[0] : "发言人",
        content: line.includes("：")
          ? line.slice(line.indexOf("：") + 1)
          : line,
        startMs: i * 15000,
      })),
    };
    const sections: Schema["MinutesSection"][] = [
      {
        type: "TOPIC",
        title: "议题",
        seq: 1,
        items: [
          {
            id: id * 1000,
            seq: 1,
            content: `本地演示摘要：${body.title}`,
            refs: ["P1"],
            confidence: 1,
          },
        ],
      },
      {
        type: "CONCLUSION",
        title: "结论",
        seq: 2,
        items: [
          {
            id: id * 1000 + 1,
            seq: 1,
            content: "本地模式仅演示流程，请连接真实后端获取整理结果。",
            refs: ["P1"],
            confidence: 1,
          },
        ],
      },
      { type: "DISPUTE", title: "争议", seq: 3, items: [] },
      { type: "PENDING", title: "待确认", seq: 4, items: [] },
    ];
    const firstId =
      Math.max(
        10000,
        ...db.bundles.flatMap((b) => b.actions.map((a) => a.id)),
      ) + 1;
    const generated = ruleActions(meeting, transcript, firstId);
    const bundle: Bundle = {
      meeting,
      transcript,
      minutes: { meetingId: id, status: "DRAFT", sections },
      actions: generated.actions,
      questions: generated.questions,
      ruleVersion: 1,
    };
    db.bundles.push(bundle);
    if (requestKey) db.keys[requestKey] = id;
    persist();
    return { id, status: "DRAFT" };
  }
  const meetingMatch = path.match(/^\/meetings\/(\d+)(?:\/(\w+))?$/);
  if (meetingMatch) {
    const id = Number(meetingMatch[1]),
      operation = meetingMatch[2];
    const b = db.bundles.find((b) => b.meeting.id === id);
    if (!b) return fail("MEETING_004", 404);
    if (!operation) return b.meeting;
    if (operation === "process" && method === "POST") {
      if (b.meeting.status !== "DRAFT") return fail("MEETING_005", 409);
      b.meeting.status = "PROCESSING";
      b.startedAt = Date.now();
      persist();
      return { meetingId: id, runId: id + 1000, status: "PROCESSING" };
    }
    if (operation === "progress") {
      const elapsed = Date.now() - (b.startedAt || Date.now());
      const stages: Schema["AgentStage"][] = [
        "QUEUED",
        "CLEANING",
        "MINUTES",
        "ACTIONS",
        "QUESTIONS",
        "DONE",
      ];
      const stage = stages[Math.min(5, Math.floor(elapsed / 1500))];
      if (b.meeting.status === "PROCESSING" && stage === "DONE") complete(b);
      return {
        meetingId: id,
        runId: id + 1000,
        status: b.meeting.status,
        stage: b.meeting.status === "READY" ? "DONE" : stage,
        elapsedMs: elapsed,
        ready: b.meeting.status === "READY",
        clarifying: b.meeting.status === "CLARIFYING",
        failed: b.meeting.status === "FAILED",
      } satisfies Schema["ProgressResponse"];
    }
    if (b.meeting.status !== "READY") return fail("MEETING_003", 409);
    if (operation === "minutes") return b.minutes;
    if (operation === "transcript") return b.transcript;
    if (operation === "actions")
      return { meetingId: id, items: b.actions, stats: stats(b.actions) };
    if (operation === "questions") return { meetingId: id, items: b.questions };
    if (operation === "export" && method === "POST") {
      if (data.format !== "MARKDOWN") return fail("EXPORT_001");
      return {
        fileName: `${b.meeting.title}.md`,
        contentType: "text/markdown;charset=utf-8",
        content:
          `# ${b.meeting.title}\n\n> 本地模拟数据导出\n\n日期：${b.meeting.meetingDate}\n\n` +
          b.minutes.sections
            .map(
              (s) =>
                `## ${s.title}\n\n${s.items.map((i) => "- " + i.content).join("\n") || "本段暂无内容"}`,
            )
            .join("\n\n") +
          "\n\n## 行动项\n\n" +
          b.actions
            .map(
              (a) =>
                `- [${a.status === "DONE" ? "x" : " "}] ${a.task} / ${a.ownerName || "待补全"} / ${a.deadline || "待补全"}`,
            )
            .join("\n"),
      };
    }
  }
  if (path === "/actions/batch-confirm" && method === "POST") {
    const results: Schema["BatchResult"][] = (data.ids as number[]).map(
      (id) => {
        try {
          patchAction(id, { action: "CONFIRM" });
          return { id, success: true };
        } catch (e) {
          const error = e as ApiError;
          return {
            id,
            success: false,
            code: error.code,
            message: error.message,
          };
        }
      },
    );
    return {
      results,
      successCount: results.filter((r) => r.success).length,
      failedCount: results.filter((r) => !r.success).length,
    };
  }
  const actionMatch = path.match(/^\/actions\/(\d+)$/);
  if (actionMatch && method === "PATCH")
    return patchAction(Number(actionMatch[1]), data);
  const questionMatch = path.match(/^\/questions\/(\d+)\/(answer|skip)$/);
  if (questionMatch && method === "POST") {
    const id = Number(questionMatch[1]);
    const b = db.bundles.find((b) => b.questions.some((q) => q.id === id));
    if (!b) return fail("QUESTION_002", 404);
    const q = b.questions.find((q) => q.id === id)!;
    if (q.status !== "OPEN") return fail("QUESTION_001", 409);
    if (questionMatch[2] === "skip") {
      q.status = "SKIPPED";
      persist();
      return { id, status: q.status, skippedAt: now() };
    }
    const answer = data.optionValue || data.answer;
    if (!answer) return fail("COMMON_400");
    const item = b.actions.find((a) => a.id === q.actionItemId)!;
    if (q.field === "OWNER_MEMBER_ID") {
      const m = b.meeting.members.find(
        (m) => String(m.id) === answer || m.name === answer,
      );
      if (!m) return fail("COMMON_400");
      item.ownerMemberId = m.id;
    } else if (q.field === "DEADLINE") {
      if (!/^\d{4}-\d{2}-\d{2}$/.test(answer) || answer < b.meeting.meetingDate)
        return fail("ACTION_002");
      item.deadline = answer;
    } else item.task = answer;
    q.status = "ANSWERED";
    q.answer = answer;
    q.answeredAt = now();
    refreshAction(item, b);
    persist();
    return {
      id,
      status: q.status,
      appliedTo: {
        actionItemId: item.id,
        ownerMemberId: item.ownerMemberId,
        deadline: item.deadline,
      },
      answeredAt: q.answeredAt,
    };
  }
  if (path === "/admin/stats") {
    if (currentUser.role !== "ADMIN") return fail("AUTH_004", 403);
    return {
      userCount: 2,
      meetingCount: db.bundles.length,
      agentRunCount: db.bundles.filter((b) => b.meeting.status === "READY")
        .length,
      successRate: 1,
      trend7d: Array.from({ length: 7 }, (_, i) => {
        const d = new Date();
        d.setDate(d.getDate() - 6 + i);
        return {
          date: d.toISOString().slice(0, 10),
          meetings: i === 6 ? db.bundles.length : 0,
          runs:
            i === 6
              ? db.bundles.filter((b) => b.meeting.status === "READY").length
              : 0,
        };
      }),
      modelShare: [{ model: "本地流程模拟", runs: db.bundles.length }],
      recentRuns: db.bundles
        .filter((b) => b.meeting.status === "READY")
        .map((b) => ({
          id: b.meeting.id + 1000,
          meetingId: b.meeting.id,
          stage: "DONE",
          model: "本地流程模拟",
          status: "SUCCESS",
          latencyMs: 7500,
          createdAt: b.meeting.updatedAt,
        })),
    } satisfies Schema["AdminStats"];
  }
  return fail("COMMON_404", 404, "本地模拟尚未提供此接口");
}
export async function mockRequest<T>(config: AxiosRequestConfig): Promise<T> {
  await new Promise((resolve) => setTimeout(resolve, 180));
  return copy(dispatch(config)) as T;
}
