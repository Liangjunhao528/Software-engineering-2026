import axios, { type AxiosRequestConfig, type AxiosError } from "axios";
import { ElMessage } from "element-plus";
import type { ApiError } from "../utils/error";
export type { ApiError } from "../utils/error";
export const isMock = import.meta.env.VITE_USE_MOCK === "true";
const client = axios.create({
  baseURL: "/api",
  timeout: 15000,
  headers: { "Content-Type": "application/json" },
});
client.interceptors.request.use((config) => {
  const token = localStorage.getItem("token");
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});
client.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiError>) =>
    Promise.reject({
      ...error.response?.data,
      code:
        error.response?.data?.code ??
        (error.response ? `COMMON_${error.response.status}` : "NETWORK_ERROR"),
      message: error.response?.data?.message || "服务未启动或网络异常",
      status: error.response?.status,
    } satisfies ApiError),
);
let redirecting = false;
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  try {
    if (isMock)
      return await (await import("../mocks/adapter")).mockRequest<T>(config);
    return (await client.request<T>(config)).data;
  } catch (error) {
    const e = error as ApiError;
    if (e.status === 401 && config.url !== "/auth/login") {
      localStorage.removeItem("token");
      localStorage.removeItem("user");
      if (!redirecting) {
        redirecting = true;
        ElMessage.warning("登录已过期，请重新登录");
        const target = window.location.pathname + window.location.search;
        window.location.assign(`/login?redirect=${encodeURIComponent(target)}`);
      }
    }
    throw error;
  }
}
