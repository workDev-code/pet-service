import { apiClient } from '../../shared/api/apiClient';
import { authToken } from '../../shared/api/authToken';
import { AuthResponse, MessageResponse, UserResponse } from '../../shared/types/domain';

export interface LoginPayload {
  email: string;
  password: string;
}

export interface RegisterPayload extends LoginPayload {
  fullName: string;
}

export async function login(payload: LoginPayload) {
  const { data } = await apiClient.post<AuthResponse>('/auth/login', payload);
  if (data.token && data.refreshToken) {
    authToken.setSession(data.token, data.refreshToken);
  }
  return data;
}

export async function register(payload: RegisterPayload) {
  const { data } = await apiClient.post<AuthResponse>('/auth/register', payload);
  if (data.token && data.refreshToken) {
    authToken.setSession(data.token, data.refreshToken);
  }
  return data;
}

export async function getMe() {
  const { data } = await apiClient.get<UserResponse>('/auth/me');
  return data;
}

export async function logout() {
  const refreshToken = authToken.getRefresh();
  try {
    if (refreshToken) {
      await apiClient.post('/auth/logout', { refreshToken });
    }
  } catch {
    // Local logout still succeeds when the session is already expired.
  } finally {
    authToken.clear();
  }
}

export async function logoutAll() {
  try {
    await apiClient.post('/auth/logout-all');
  } finally {
    authToken.clear();
  }
}

export async function forgotPassword(email: string) {
  const { data } = await apiClient.post<MessageResponse>('/auth/forgot-password', { email });
  return data;
}

export async function resetPassword(token: string, password: string) {
  const { data } = await apiClient.post<MessageResponse>('/auth/reset-password', { token, password });
  return data;
}

export async function verifyEmail(token: string) {
  const { data } = await apiClient.post<MessageResponse>('/auth/verify-email', { token });
  return data;
}

export async function resendVerification(email: string) {
  const { data } = await apiClient.post<MessageResponse>('/auth/resend-verification', { email });
  return data;
}
