import { fireEvent, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it } from 'vitest';
import { resetCsrfToken } from '../../shared/api/client';
import { jsonResponse, mockFetch, problemResponse } from '../../test/http';
import type { RecordedRequest } from '../../test/http';
import { renderApp } from '../../test/renderApp';
import type { Project } from './types';

const CREATED_AT = '2026-12-17T10:00:00Z';

function project(overrides: Partial<Project> = {}): Project {
  return {
    id: 1,
    name: 'Проект',
    description: null,
    version: 0,
    createdAt: CREATED_AT,
    updatedAt: CREATED_AT,
    ...overrides,
  };
}

describe('ProjectsWorkspace', () => {
  beforeEach(() => {
    resetCsrfToken();
  });

  it('shows the empty state when the user has no projects', async () => {
    mockFetch((request) => {
      if (request.url === '/api/auth/me') {
        return jsonResponse({ id: 1, username: 'student1' });
      }
      if (request.url === '/api/projects' && request.method === 'GET') {
        return jsonResponse([]);
      }
      throw new Error(`Unexpected request: ${request.method} ${request.url}`);
    });

    renderApp('/projects');

    expect(await screen.findByRole('heading', { name: 'Мои проекты' })).toBeInTheDocument();
    expect(await screen.findByText('Пока нет проектов')).toBeInTheDocument();
    expect(screen.queryByRole('list')).not.toBeInTheDocument();
  });

  it('creates a project through the API and adds it to the list', async () => {
    const requests: RecordedRequest[] = [];
    let projects: Project[] = [];

    mockFetch((request) => {
      requests.push(request);
      if (request.url === '/api/auth/me') {
        return jsonResponse({ id: 1, username: 'student1' });
      }
      if (request.url === '/api/auth/csrf' && request.method === 'GET') {
        return jsonResponse({ headerName: 'X-XSRF-TOKEN', token: 'csrf-token' });
      }
      if (request.url === '/api/projects' && request.method === 'GET') {
        return jsonResponse(projects);
      }
      if (request.url === '/api/projects' && request.method === 'POST') {
        const body = request.body as { name: string; description?: string };
        const created = project({
          id: 10,
          name: body.name,
          description: body.description ?? null,
        });
        projects = [created];
        return jsonResponse(created, 201);
      }
      throw new Error(`Unexpected request: ${request.method} ${request.url}`);
    });

    renderApp('/projects');
    await screen.findByText('Пока нет проектов');

    fireEvent.change(screen.getByLabelText('Название'), {
      target: { value: 'Сеть кампуса' },
    });
    fireEvent.change(screen.getByLabelText('Описание (необязательно)'), {
      target: { value: 'Учебный проект' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Создать проект' }));

    expect(await screen.findByText('Сеть кампуса')).toBeInTheDocument();
    expect(screen.getByText('Учебный проект')).toBeInTheDocument();
    expect(screen.queryByText('Пока нет проектов')).not.toBeInTheDocument();

    const createRequest = requests.find(
      (request) => request.method === 'POST' && request.url === '/api/projects',
    );
    expect(createRequest?.body).toEqual({ name: 'Сеть кампуса', description: 'Учебный проект' });
    expect(createRequest?.headers.get('X-XSRF-TOKEN')).toBe('csrf-token');
  });

  it('shows a version conflict, refreshes the list and allows a safe retry', async () => {
    const requests: RecordedRequest[] = [];
    let current = project({ id: 7, name: 'Старое имя', version: 0 });

    mockFetch((request) => {
      requests.push(request);
      if (request.url === '/api/auth/me') {
        return jsonResponse({ id: 1, username: 'student1' });
      }
      if (request.url === '/api/auth/csrf' && request.method === 'GET') {
        return jsonResponse({ headerName: 'X-XSRF-TOKEN', token: 'csrf-token' });
      }
      if (request.url === '/api/projects' && request.method === 'GET') {
        return jsonResponse([current]);
      }
      if (request.url === '/api/projects/7' && request.method === 'PATCH') {
        const body = request.body as { name: string; expectedVersion: number };
        if (body.expectedVersion === 0) {
          current = project({
            id: 7,
            name: 'Имя из другой вкладки',
            version: 1,
            updatedAt: '2026-12-17T10:05:00Z',
          });
          return problemResponse(
            409,
            'PROJECT_VERSION_CONFLICT',
            'Проект уже изменён в другом месте. Обновите данные и повторите попытку.',
          );
        }
        current = project({
          id: 7,
          name: body.name,
          version: 2,
          updatedAt: '2026-12-17T10:10:00Z',
        });
        return jsonResponse(current);
      }
      throw new Error(`Unexpected request: ${request.method} ${request.url}`);
    });

    renderApp('/projects');
    await screen.findByText('Старое имя');

    fireEvent.click(screen.getByRole('button', { name: 'Переименовать проект «Старое имя»' }));
    const input = screen.getByLabelText('Новое название');
    fireEvent.change(input, { target: { value: 'Моё новое имя' } });
    fireEvent.click(screen.getByRole('button', { name: 'Сохранить' }));

    expect(
      await screen.findByText(/Актуальное название на сервере: «Имя из другой вкладки»/),
    ).toBeInTheDocument();
    expect(input).toHaveValue('Моё новое имя');

    fireEvent.click(screen.getByRole('button', { name: 'Сохранить' }));
    expect(await screen.findByText('Моё новое имя')).toBeInTheDocument();

    const patchRequests = requests.filter(
      (request) => request.method === 'PATCH' && request.url === '/api/projects/7',
    );
    expect(patchRequests).toHaveLength(2);
    expect(patchRequests[0].body).toEqual({ name: 'Моё новое имя', expectedVersion: 0 });
    expect(patchRequests[1].body).toEqual({ name: 'Моё новое имя', expectedVersion: 1 });
  });
});
