import { vi } from 'vitest';

export interface RecordedRequest {
  url: string;
  method: string;
  headers: Headers;
  body: unknown;
}

export type MockHandler = (request: RecordedRequest) => Response | Promise<Response>;

export function jsonResponse(body: unknown, status = 200, contentType = 'application/json'): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': contentType },
  });
}

export function problemResponse(
  status: number,
  code: string,
  detail: string,
  errors?: Record<string, string>,
): Response {
  return jsonResponse(
    {
      type: `urn:netlab:error:${code.toLowerCase().replace(/_/g, '-')}`,
      title: 'Error',
      status,
      detail,
      code,
      traceId: 'test-trace',
      ...(errors ? { errors } : {}),
    },
    status,
    'application/problem+json',
  );
}

export function mockFetch(handler: MockHandler) {
  return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
    const url =
      typeof input === 'string' ? input : input instanceof URL ? input.href : input.url;
    const method = (init?.method ?? 'GET').toUpperCase();
    const headers = new Headers(init?.headers);
    let body: unknown;
    if (typeof init?.body === 'string') {
      try {
        body = JSON.parse(init.body);
      } catch {
        body = init.body;
      }
    }
    return handler({ url, method, headers, body });
  });
}
