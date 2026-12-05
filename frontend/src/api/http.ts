import axios, { AxiosError, type AxiosRequestConfig } from 'axios';

export interface ApiError {
  code: string;
  message: string;
  traceId?: string;
  details?: unknown;
  status?: number;
}

type ErrorBody = {
  code?: string;
  message?: string;
  traceId?: string;
  details?: unknown;
};

const client = axios.create({
  baseURL: '/api',
  timeout: 15000,
  headers: { 'Content-Type': 'application/json' }
});

client.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

client.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ErrorBody>) => {
    const status = error.response?.status;
    const body = error.response?.data;
    const apiError: ApiError = {
      code: body?.code ?? (status ? `COMMON_${status}` : 'NETWORK_ERROR'),
      message: body?.message ?? error.message ?? '网络异常，请稍后重试',
      traceId: body?.traceId,
      details: body?.details,
      status
    };

    if (status === 401 && !window.location.pathname.startsWith('/login')) {
      localStorage.removeItem('token');
      localStorage.removeItem('user');
      window.location.href = '/login';
    }

    return Promise.reject(apiError);
  }
);

export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await client.request<T>(config);
  return response.data;
}

export default client;
