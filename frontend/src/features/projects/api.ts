import { apiRequest } from '../../shared/api/client';
import type { CreateProjectInput, Project, UpdateProjectInput } from './types';

export function listProjects(): Promise<Project[]> {
  return apiRequest<Project[]>('/api/projects');
}

export function createProject(input: CreateProjectInput): Promise<Project> {
  return apiRequest<Project>('/api/projects', {
    method: 'POST',
    body: JSON.stringify(input),
  });
}

export function updateProject(id: number, input: UpdateProjectInput): Promise<Project> {
  return apiRequest<Project>(`/api/projects/${id}`, {
    method: 'PATCH',
    body: JSON.stringify(input),
  });
}

export function deleteProject(id: number, expectedVersion: number): Promise<void> {
  return apiRequest<void>(`/api/projects/${id}?expectedVersion=${expectedVersion}`, {
    method: 'DELETE',
  });
}
