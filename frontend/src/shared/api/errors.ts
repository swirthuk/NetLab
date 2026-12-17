import { ApiError } from './types';

export function getErrorMessage(
  error: unknown,
  fallback = 'Не удалось выполнить действие. Попробуйте ещё раз.',
): string {
  if (error instanceof ApiError) {
    return error.message;
  }
  return fallback;
}

export function getFieldErrors(error: unknown): Record<string, string> {
  if (error instanceof ApiError) {
    return error.problem.errors ?? {};
  }
  return {};
}
