export interface ProblemDetails {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  code?: string;
  traceId?: string;
  errors?: Record<string, string>;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly problem: ProblemDetails;

  constructor(problem: ProblemDetails) {
    super(problem.detail || problem.title || 'Не удалось выполнить запрос.');
    this.name = 'ApiError';
    this.problem = problem;
    this.status = problem.status ?? 0;
    this.code = problem.code ?? (this.status === 0 ? 'NETWORK_ERROR' : 'HTTP_ERROR');
  }
}
