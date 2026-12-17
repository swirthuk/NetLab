import { fireEvent, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it } from 'vitest';
import { resetCsrfToken } from '../shared/api/client';
import { jsonResponse, mockFetch, problemResponse } from '../test/http';
import type { RecordedRequest } from '../test/http';
import { renderApp } from '../test/renderApp';

describe('LoginPage', () => {
  beforeEach(() => {
    resetCsrfToken();
  });

  it('shows client-side validation errors and does not send the login request', async () => {
    const requests: RecordedRequest[] = [];
    mockFetch((request) => {
      requests.push(request);
      if (request.url === '/api/auth/me') {
        return problemResponse(401, 'UNAUTHORIZED', 'Требуется вход в систему.');
      }
      throw new Error(`Unexpected request: ${request.method} ${request.url}`);
    });

    renderApp('/login');
    await screen.findByRole('heading', { name: 'Вход' });

    fireEvent.click(screen.getByRole('button', { name: 'Войти' }));

    expect(await screen.findByText('Введите имя пользователя.')).toBeInTheDocument();
    expect(screen.getByText('Введите пароль.')).toBeInTheDocument();
    expect(requests.some((request) => request.url === '/api/auth/login')).toBe(false);
  });

  it('sends CSRF header and shows the server error for invalid credentials', async () => {
    const requests: RecordedRequest[] = [];
    mockFetch((request) => {
      requests.push(request);
      if (request.url === '/api/auth/me') {
        return problemResponse(401, 'UNAUTHORIZED', 'Требуется вход в систему.');
      }
      if (request.url === '/api/auth/csrf' && request.method === 'GET') {
        return jsonResponse({ headerName: 'X-XSRF-TOKEN', token: 'csrf-token-1' });
      }
      if (request.url === '/api/auth/login' && request.method === 'POST') {
        return problemResponse(
          401,
          'INVALID_CREDENTIALS',
          'Неверное имя пользователя или пароль.',
        );
      }
      throw new Error(`Unexpected request: ${request.method} ${request.url}`);
    });

    renderApp('/login');
    await screen.findByRole('heading', { name: 'Вход' });

    fireEvent.change(screen.getByLabelText('Имя пользователя'), {
      target: { value: 'student1' },
    });
    fireEvent.change(screen.getByLabelText('Пароль'), {
      target: { value: 'wrong-password' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Войти' }));

    expect(await screen.findByText('Неверное имя пользователя или пароль.')).toBeInTheDocument();

    const loginRequest = requests.find((request) => request.url === '/api/auth/login');
    expect(loginRequest?.body).toEqual({ username: 'student1', password: 'wrong-password' });
    expect(loginRequest?.headers.get('X-XSRF-TOKEN')).toBe('csrf-token-1');
  });
});
