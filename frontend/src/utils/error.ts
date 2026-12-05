import { ElMessage } from "element-plus";
export interface ApiError {
  code: string;
  message: string;
  traceId?: string;
  details?: { field: string; reason: string }[];
  status?: number;
}
export const errorMessages: Record<string, string> = {
  AUTH_001: "用户名或密码错误",
  AUTH_002: "登录已过期，请重新登录",
  AUTH_003: "账号已被禁用",
  AUTH_004: "没有管理员权限",
  MEETING_001: "请检查会议标题、日期和原文",
  MEETING_002: "请检查成员信息",
  MEETING_003: "当前会议状态不能执行该操作",
  MEETING_004: "会议不存在或无权访问",
  MEETING_005: "正在整理或已完成，请勿重复操作",
  ACTION_001: "缺少负责人，不能确认",
  ACTION_002: "截止日期不合法",
  ACTION_003: "状态已变化，请刷新后重试",
  ACTION_004: "不允许的状态流转",
  ACTION_005: "行动项不存在",
  QUESTION_001: "该追问已关闭",
  QUESTION_002: "追问不存在",
  AGENT_001: "整理服务暂时不可用，请稍后重试",
  AGENT_002: "整理结果格式异常，请联系后端排查",
  EXPORT_001: "不支持的导出格式",
  COMMON_400: "请检查输入内容",
  COMMON_500: "服务异常，请稍后重试",
  NETWORK_ERROR: "服务未启动或网络异常，请检查后端连接",
};
export function errorText(error: unknown) {
  const e = error as ApiError;
  return (
    (errorMessages[e?.code] || e?.message || "操作失败，请稍后重试") +
    (e?.traceId ? `（追踪号：${e.traceId}）` : "")
  );
}
export function notifyError(error: unknown) {
  const e = error as ApiError;
  if (e?.code !== "AUTH_002") ElMessage.error(errorText(error));
}
