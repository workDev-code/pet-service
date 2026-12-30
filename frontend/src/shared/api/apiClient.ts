import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';
import { queryClient } from '../../app/queryClient';
import { AuthResponse } from '../types/domain';
import { authToken } from './authToken';

export const API_BASE_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080/api';

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
});

const refreshClient = axios.create({
  baseURL: API_BASE_URL,
});

const NO_REFRESH_PATHS = [
  '/auth/login',
  '/auth/register',
  '/auth/refresh',
  '/auth/logout',
  '/auth/forgot-password',
  '/auth/reset-password',
  '/auth/verify-email',
  '/auth/resend-verification',
];

const PUBLIC_PATHS = [
  '/login',
  '/register',
  '/forgot-password',
  '/reset-password',
  '/verify-email',
];

type RetryableRequestConfig = InternalAxiosRequestConfig & {
  _retry?: boolean;
};

let refreshPromise: Promise<string> | null = null;

apiClient.interceptors.request.use((config) => {
  const token = authToken.get();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

export async function refreshAccessToken() {
  const refreshToken = authToken.getRefresh();
  if (!refreshToken) {
    throw new Error('No refresh token');
  }

  const { data } = await refreshClient.post<AuthResponse>('/auth/refresh', { refreshToken });
  if (!data.token || !data.refreshToken) {
    throw new Error('Invalid refresh response');
  }

  authToken.setSession(data.token, data.refreshToken);
  queryClient.setQueryData(['me'], data.user);
  return data.token;
}

function getRefreshedAccessToken() {
  if (!refreshPromise) {
    refreshPromise = refreshAccessToken().finally(() => {
      refreshPromise = null;
    });
  }
  return refreshPromise;
}

function clearSessionAndRedirect() {
  authToken.clear();
  queryClient.clear();
  if (!PUBLIC_PATHS.includes(window.location.pathname)) {
    window.location.replace('/login');
  }
}

apiClient.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const original = error.config as RetryableRequestConfig | undefined;
    const url = String(original?.url ?? '');
    const shouldRefresh =
      error.response?.status === 401 &&
      original &&
      !original._retry &&
      !NO_REFRESH_PATHS.some((path) => url.startsWith(path));

    if (shouldRefresh) {
      original._retry = true;
      try {
        const token = await getRefreshedAccessToken();
        original.headers.Authorization = `Bearer ${token}`;
        return apiClient(original);
      } catch {
        clearSessionAndRedirect();
        return Promise.reject(error);
      }
    }

    if (error.response?.status === 401 && !NO_REFRESH_PATHS.some((path) => url.startsWith(path))) {
      clearSessionAndRedirect();
    }

    return Promise.reject(error);
  },
);
