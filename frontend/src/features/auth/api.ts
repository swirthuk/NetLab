import { apiRequest, primeCsrfToken, resetCsrfToken } from '../../shared/api/client';
import { ApiError } from '../../shared/api/types';
import type { LoginInput, RegisterInput, User } from './types';

export async function fetchCurrentUser(): Promise<User | null> {
  try {
    return await apiRequest<User>('/api/auth/me');
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      return null;
    }
    throw error;
  }
}

export async function registerAccount(input: RegisterInput): Promise<User> {
  return apiRequest<User>('/api/auth/register', {
    method: 'POST',
    body: JSON.stringify(input),
  });
}

export async function loginAccount(input: LoginInput): Promise<User> {
  const user = await apiRequest<User>('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify(input),
  });

  // После входа сервер создаёт новую сессию, поэтому CSRF-токен получаем заново.
  resetCsrfToken();
  try {
    await primeCsrfToken();
  } catch {
    resetCsrfToken();
  }
  return user;
}

export async function logoutAccount(): Promise<void> {
  await apiRequest<void>('/api/auth/logout', { method: 'POST' });

  resetCsrfToken();
  try {
    await primeCsrfToken();
  } catch {
    resetCsrfToken();
  }
}
