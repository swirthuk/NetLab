import { screen } from '@testing-library/react';
import { beforeEach, describe, expect, it } from 'vitest';
import { resetCsrfToken } from '../shared/api/client';
import { jsonResponse, mockFetch, problemResponse } from '../test/http';
import type { RecordedRequest } from '../test/http';
import { renderApp } from '../test/renderApp';

describe('routing and authentication guards', () => {
  beforeEach(() => {
    resetCsrfToken();
  });

  it('redirects an unauthenticated user from /projects to the login page', async () => {
    const requests: RecordedRequest[] = [];
    mockFetch((request) => {
      requests.push(request);
      if (request.url === '/api/auth/me') {
        return problemResponse(401, 'UNAUTHORIZED', 'Требуется вход в систему.');
      }
      throw new Error(`Unexpected request: ${request.method} ${request.url}`);
    });

    renderApp('/projects');

    expect(await screen.findByRole('heading', { name: 'Вход' })).toBeInTheDocument();
    expect(requests.some((request) => request.url === '/api/projects')).toBe(false);
  });

  it('redirects an authenticated user away from the login page to projects', async () => {
    const requests: RecordedRequest[] = [];
    mockFetch((request) => {
      requests.push(request);
      if (request.url === '/api/auth/me') {
        return jsonResponse({ id: 1, username: 'student1' });
      }
      if (request.url === '/api/projects') {
        return jsonResponse([]);
      }
      throw new Error(`Unexpected request: ${request.method} ${request.url}`);
    });

    renderApp('/login');

    expect(await screen.findByRole('heading', { name: 'Мои проекты' })).toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Вход' })).not.toBeInTheDocument();
    expect(await screen.findByText('Пока нет проектов')).toBeInTheDocument();
    expect(requests.some((request) => request.url === '/api/projects')).toBe(true);
  });
});
