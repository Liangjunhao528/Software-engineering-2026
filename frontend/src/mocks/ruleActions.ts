import type { Meeting, ActionItem, Question, Schema } from "../api/types";

// Local, deterministic rules only. This is not an LLM or backend implementation.
export function ruleActions(
  meeting: Meeting,
  transcript: Schema["TranscriptResponse"],
  firstId: number,
) {
  const actions: ActionItem[] = [];
  const questions: Question[] = [];
  const missingOwner =
    /(?:谁负责.{0,12}(?:没有|未|待|不).{0,6}(?:确定|明确)|负责人.{0,8}(?:待确定|待确认|待补全|未确定|未明确)|没有确定谁负责|未指定负责人)/;
  for (const paragraph of transcript.items) {
    const content = paragraph.content;
    // Extract explicit commitments, not discussion or a meeting's closing recap.
    if (
      !/(?:我(?:也)?负责|还需要(?:整理|准备|完成)|需要(?:整理|准备|完成))/.test(
        content,
      ) ||
      /总结一下|最后确认/.test(content)
    )
      continue;
    const owner = missingOwner.test(content)
      ? undefined
      : /我(?:也)?负责/.test(content)
        ? meeting.members.find(
            (m) =>
              m.name === paragraph.speaker || m.alias === paragraph.speaker,
          )
        : undefined;
    const date = content.match(/(20\d{2})[年\/-](\d{1,2})[月\/-](\d{1,2})日?/);
    let deadline = date
      ? `${date[1]}-${date[2].padStart(2, "0")}-${date[3].padStart(2, "0")}`
      : null;
    if (
      deadline &&
      (Number.isNaN(Date.parse(deadline)) ||
        new Date(deadline).toISOString().slice(0, 10) !== deadline ||
        deadline < meeting.meetingDate)
    )
      deadline = null;
    const task = content
      .replace(/^.*?(?:我(?:也)?负责|还需要|需要)/, "")
      .split(/[。！？]/)[0]
      .slice(0, 460);
    const a: ActionItem = {
      id: firstId + actions.length,
      meetingId: meeting.id,
      task: `${task}（本地规则）`,
      ownerMemberId: owner?.id ?? null,
      ownerName: owner?.name ?? null,
      deadline,
      status: "PENDING",
      sourceRef: paragraph.refCode,
      confirmable: !!owner && !!deadline,
      blockReasons: [],
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString(),
    };
    if (!owner) a.blockReasons.push("负责人未绑定");
    if (!deadline) a.blockReasons.push("截止日期未填写");
    actions.push(a);
    for (const field of ["OWNER_MEMBER_ID", "DEADLINE"] as const) {
      if (field === "OWNER_MEMBER_ID" ? !!owner : !!deadline) continue;
      questions.push({
        id: a.id * 10 + (field === "OWNER_MEMBER_ID" ? 1 : 2),
        actionItemId: a.id,
        field,
        prompt: `「${task.slice(0, 90)}」${field === "OWNER_MEMBER_ID" ? "由谁负责？" : "的截止日期是？"}`,
        options:
          field === "OWNER_MEMBER_ID"
            ? meeting.members.map((m) => ({
                value: String(m.id),
                label: m.name,
              }))
            : [],
        status: "OPEN",
        answer: null,
        createdAt: new Date().toISOString(),
        answeredAt: null,
      });
    }
  }
  return { actions, questions };
}
