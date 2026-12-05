import { request } from "./http";
import type { Schema } from "./types";
type MeetingQuery = {
  page: number;
  size: number;
  status?: Schema["MeetingStatus"];
  keyword?: string;
};
async function listMeetings(
  params: MeetingQuery,
): Promise<Schema["MeetingListResponse"]> {
  const { keyword, page, size, status } = params;
  if (!keyword?.trim())
    return request({ url: "/meetings", params: { page, size, status } });
  // The frozen contract has no keyword query. Fetch contract pages and filter titles locally.
  const all: Schema["MeetingListItem"][] = [];
  let cursor = 1,
    total = Infinity;
  while (all.length < total) {
    const response = await request<Schema["MeetingListResponse"]>({
      url: "/meetings",
      params: { page: cursor++, size: 100, status },
    });
    total = response.total;
    all.push(...response.items);
    if (!response.items.length) break;
  }
  const unique = [...new Map(all.map((item) => [item.id, item])).values()];
  const filtered = unique.filter((item) =>
    item.title.toLocaleLowerCase().includes(keyword.trim().toLocaleLowerCase()),
  );
  return {
    items: filtered.slice((page - 1) * size, page * size),
    total: filtered.length,
    page,
    size,
  };
}
export const api = {
  login: (data: Schema["LoginRequest"]) =>
    request<Schema["LoginResponse"]>({
      url: "/auth/login",
      method: "POST",
      data,
    }),
  me: () => request<Schema["User"]>({ url: "/auth/me" }),
  dashboard: () =>
    request<Schema["DashboardSummary"]>({ url: "/dashboard/summary" }),
  meetings: listMeetings,
  create: (data: Schema["MeetingCreateRequest"], key: string) =>
    request<Schema["MeetingCreateResponse"]>({
      url: "/meetings",
      method: "POST",
      data,
      headers: { "Idempotency-Key": key },
    }),
  meeting: (id: number) =>
    request<Schema["MeetingDetail"]>({ url: `/meetings/${id}` }),
  process: (id: number) =>
    request<Schema["ProcessResponse"]>({
      url: `/meetings/${id}/process`,
      method: "POST",
    }),
  progress: (id: number) =>
    request<Schema["ProgressResponse"]>({ url: `/meetings/${id}/progress` }),
  minutes: (id: number) =>
    request<Schema["MinutesResponse"]>({ url: `/meetings/${id}/minutes` }),
  transcript: (id: number) =>
    request<Schema["TranscriptResponse"]>({
      url: `/meetings/${id}/transcript`,
    }),
  actions: (id: number) =>
    request<Schema["ActionListResponse"]>({ url: `/meetings/${id}/actions` }),
  patchAction: (id: number, data: Schema["ActionPatchRequest"]) =>
    request<Schema["ActionItem"]>({
      url: `/actions/${id}`,
      method: "PATCH",
      data,
    }),
  batchConfirm: (ids: number[]) =>
    request<Schema["BatchConfirmResponse"]>({
      url: "/actions/batch-confirm",
      method: "POST",
      data: { ids },
    }),
  questions: (id: number) =>
    request<Schema["QuestionListResponse"]>({
      url: `/meetings/${id}/questions`,
    }),
  answer: (id: number, data: Schema["QuestionAnswerRequest"]) =>
    request<Schema["QuestionAnswerResponse"]>({
      url: `/questions/${id}/answer`,
      method: "POST",
      data,
    }),
  skip: (id: number) =>
    request<Schema["QuestionSkipResponse"]>({
      url: `/questions/${id}/skip`,
      method: "POST",
    }),
  export: (id: number) =>
    request<Schema["ExportResponse"]>({
      url: `/meetings/${id}/export`,
      method: "POST",
      data: { format: "MARKDOWN" },
    }),
  admin: () => request<Schema["AdminStats"]>({ url: "/admin/stats" }),
};
