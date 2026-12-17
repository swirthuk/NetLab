import { ApiError, type ProblemDetails } from './types';

interface CsrfToken {
  headerName: string;
  token: string;
}

let csrfToken: CsrfToken | null = null;
let csrfInFlight: Promise<CsrfToken> | null = null;

export function resetCsrfToken(): void {
  csrfToken = null;
  csrfInFlight = null;
}

async function readProblem(response: Response): Promise<ApiError> {
  let problem: ProblemDetails = {
    status: response.status,
    title: response.statusText || 'Ошибка запроса',
    code: 'HTTP_ERROR',
    detail: `Ошибка запроса (${response.status}).`,
  };

  const contentType = response.headers.get('content-type') ?? '';
  if (contentType.includes('json')) {
    try {
      const parsed = (await response.json()) as Partial<ProblemDetails>;
      if (parsed && typeof parsed === 'object') {
        problem = { ...problem, ...parsed };
      }
    } catch {
      // Ответ не является JSON — оставляем безопасный общий текст.
    }
  }

  if (!problem.detail) {
    problem.detail = `Ошибка запроса (${response.status}).`;
  }
  return new ApiError(problem);
}

async function loadCsrfToken(): Promise<CsrfToken> {
  if (csrfToken) {
    return csrfToken;
  }
  if (!csrfInFlight) {
    csrfInFlight = (async () => {
      let response: Response;
      try {
        response = await fetch('/api/auth/csrf', {
          method: 'GET',
          credentials: 'same-origin',
          headers: { Accept: 'application/json' },
        });
      } catch {
        throw new ApiError({
          status: 0,
          code: 'NETWORK_ERROR',
          detail: 'Не удалось подключиться к серверу. Проверьте, что Backend запущен.',
        });
      }

      if (!response.ok) {
        throw await readProblem(response);
      }

      const data = (await response.json()) as Partial<CsrfToken>;
      if (!data.token || !data.headerName) {
        throw new ApiError({
          status: 0,
          code: 'CSRF_BOOTSTRAP_FAILED',
          detail: 'Не удалось получить CSRF-токен.',
        });
      }

      csrfToken = { headerName: data.headerName, token: data.token };
      return csrfToken;
    })().finally(() => {
      csrfInFlight = null;
    });
  }
  return csrfInFlight;
}

export async function primeCsrfToken(): Promise<void> {
  await loadCsrfToken();
}

export async function apiRequest<T>(
  path: string,
  init: RequestInit = {},
  retryOnCsrfFailure = true,
): Promise<T> {
  const method = (init.method ?? 'GET').toUpperCase();
  const mutating = !['GET', 'HEAD', 'OPTIONS'].includes(method);
  const headers = new Headers(init.headers);
  headers.set('Accept', 'application/json');

  if (init.body !== undefined && init.body !== null && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  if (mutating) {
    const csrf = await loadCsrfToken();
    headers.set(csrf.headerName, csrf.token);
  }

  let response: Response;
  try {
    response = await fetch(path, {
      ...init,
      method,
      headers,
      credentials: 'same-origin',
    });
  } catch {
    throw new ApiError({
      status: 0,
      code: 'NETWORK_ERROR',
      detail: 'Не удалось подключиться к серверу. Проверьте соединение и повторите попытку.',
    });
  }

  if (!response.ok) {
    const error = await readProblem(response);
    if (mutating && retryOnCsrfFailure && error.status === 403 && error.code === 'CSRF_INVALID') {
      resetCsrfToken();
      return apiRequest<T>(path, init, false);
    }
    throw error;
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const contentType = response.headers.get('content-type') ?? '';
  if (contentType.includes('json')) {
    return (await response.json()) as T;
  }
  return undefined as T;
}
