import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { getErrorMessage, getFieldErrors } from '../../shared/api/errors';
import { ApiError } from '../../shared/api/types';
import { formatDateTime } from '../../shared/lib/format';
import { Alert } from '../../shared/ui/Alert';
import { BrandMark } from '../../shared/ui/BrandMark';
import { Button } from '../../shared/ui/Button';
import { TextField } from '../../shared/ui/TextField';
import { useAuth } from '../auth/AuthContext';
import { createProject, deleteProject, listProjects, updateProject } from './api';
import type { Project } from './types';
import styles from './ProjectsWorkspace.module.css';

interface CreateFieldErrors {
  name?: string;
  description?: string;
}

export function ProjectsWorkspace() {
  const { user, logout } = useAuth();

  const [projects, setProjects] = useState<Project[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [createName, setCreateName] = useState('');
  const [createDescription, setCreateDescription] = useState('');
  const [createFieldErrors, setCreateFieldErrors] = useState<CreateFieldErrors>({});
  const [createError, setCreateError] = useState<string | null>(null);
  const [creating, setCreating] = useState(false);

  const [editingId, setEditingId] = useState<number | null>(null);
  const [editName, setEditName] = useState('');
  const [editError, setEditError] = useState<string | null>(null);
  const [pendingId, setPendingId] = useState<number | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const [loggingOut, setLoggingOut] = useState(false);
  const [logoutError, setLogoutError] = useState<string | null>(null);

  const loadProjects = useCallback(async (options?: { silent?: boolean }): Promise<Project[] | null> => {
    if (!options?.silent) {
      setLoading(true);
    }
    setLoadError(null);
    try {
      const data = await listProjects();
      setProjects(data);
      return data;
    } catch (error) {
      if (options?.silent) {
        setActionError(getErrorMessage(error, 'Не удалось обновить список проектов.'));
      } else {
        setLoadError(getErrorMessage(error, 'Не удалось загрузить проекты.'));
      }
      return null;
    } finally {
      if (!options?.silent) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    void loadProjects();
  }, [loadProjects]);

  useEffect(() => {
    if (editingId !== null && !projects.some((project) => project.id === editingId)) {
      setEditingId(null);
      setEditName('');
      setEditError(null);
    }
  }, [projects, editingId]);

  async function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setCreateError(null);

    const name = createName.trim();
    const description = createDescription.trim();
    const errors: CreateFieldErrors = {};
    if (!name) {
      errors.name = 'Введите название проекта.';
    } else if (name.length > 120) {
      errors.name = 'Название должно быть не длиннее 120 символов.';
    }
    if (description.length > 1000) {
      errors.description = 'Описание должно быть не длиннее 1000 символов.';
    }
    setCreateFieldErrors(errors);
    if (errors.name || errors.description) {
      return;
    }

    setCreating(true);
    try {
      const created = await createProject({ name, description: description || undefined });
      setProjects((previous) => [created, ...previous.filter((project) => project.id !== created.id)]);
      setCreateName('');
      setCreateDescription('');
      setCreateFieldErrors({});
    } catch (error) {
      const serverFields = getFieldErrors(error);
      if (serverFields.name || serverFields.description) {
        setCreateFieldErrors({
          name: serverFields.name,
          description: serverFields.description,
        });
      }
      setCreateError(getErrorMessage(error, 'Не удалось создать проект.'));
    } finally {
      setCreating(false);
    }
  }

  function startRename(project: Project) {
    setEditingId(project.id);
    setEditName(project.name);
    setEditError(null);
    setActionError(null);
  }

  function cancelRename() {
    setEditingId(null);
    setEditName('');
    setEditError(null);
  }

  async function handleRename(event: FormEvent<HTMLFormElement>, project: Project) {
    event.preventDefault();
    const name = editName.trim();
    if (!name) {
      setEditError('Введите название проекта.');
      return;
    }
    if (name.length > 120) {
      setEditError('Название должно быть не длиннее 120 символов.');
      return;
    }

    setPendingId(project.id);
    setEditError(null);
    setActionError(null);
    try {
      const updated = await updateProject(project.id, { name, expectedVersion: project.version });
      setProjects((previous) => [updated, ...previous.filter((item) => item.id !== updated.id)]);
      setEditingId(null);
      setEditName('');
    } catch (error) {
      if (error instanceof ApiError && error.status === 409 && error.code === 'PROJECT_VERSION_CONFLICT') {
        setEditError(
          'Проект уже изменён в другом месте. Список обновлён: проверьте название и сохраните ещё раз.',
        );
        const refreshed = await loadProjects({ silent: true });
        const actual = refreshed?.find((item) => item.id === project.id);
        if (actual) {
          setEditError(
            `Проект уже изменён в другом месте. Актуальное название на сервере: «${actual.name}». Проверьте название и сохраните ещё раз.`,
          );
        }
      } else if (error instanceof ApiError && error.status === 404) {
        setActionError('Проект больше не существует. Список обновлён.');
        await loadProjects({ silent: true });
      } else {
        const serverFields = getFieldErrors(error);
        setEditError(serverFields.name ?? getErrorMessage(error, 'Не удалось переименовать проект.'));
      }
    } finally {
      setPendingId(null);
    }
  }

  async function handleDelete(project: Project) {
    const confirmed = window.confirm(`Удалить проект «${project.name}»? Это действие нельзя отменить.`);
    if (!confirmed) {
      return;
    }

    setPendingId(project.id);
    setActionError(null);
    setEditError(null);
    try {
      await deleteProject(project.id, project.version);
      setProjects((previous) => previous.filter((item) => item.id !== project.id));
      if (editingId === project.id) {
        setEditingId(null);
        setEditName('');
      }
    } catch (error) {
      if (error instanceof ApiError && error.status === 409 && error.code === 'PROJECT_VERSION_CONFLICT') {
        setActionError('Проект уже изменён в другом месте. Список обновлён — проверьте его перед удалением.');
        await loadProjects({ silent: true });
      } else if (error instanceof ApiError && error.status === 404) {
        setActionError('Проект уже удалён. Список обновлён.');
        await loadProjects({ silent: true });
      } else {
        setActionError(getErrorMessage(error, 'Не удалось удалить проект.'));
      }
    } finally {
      setPendingId(null);
    }
  }

  async function handleLogout() {
    setLoggingOut(true);
    setLogoutError(null);
    try {
      await logout();
    } catch (error) {
      setLogoutError(getErrorMessage(error, 'Не удалось выйти. Попробуйте ещё раз.'));
      setLoggingOut(false);
    }
  }

  return (
    <div className={styles.page}>
      <header className={styles.topbar}>
        <div className={styles.topbarInner}>
          <div className={styles.brand}>
            <BrandMark size={32} />
            <span>NetLab</span>
          </div>
          <div className={styles.userArea}>
            <span className={styles.userName} title="Текущий пользователь">
              {user?.username}
            </span>
            <Button variant="ghost" onClick={() => void handleLogout()} loading={loggingOut}>
              Выйти
            </Button>
          </div>
        </div>
      </header>

      <main className={styles.main}>
        {logoutError && <Alert tone="error">{logoutError}</Alert>}

        <section className={styles.hero}>
          <p className={styles.eyebrow}>Рабочее пространство</p>
          <h1 className={styles.title}>Мои проекты</h1>
          <p className={styles.lead}>
            Создавайте проекты сетей и возвращайтесь к ним, когда будете готовы.
          </p>
        </section>

        <section className={styles.createCard} aria-labelledby="create-project-title">
          <h2 id="create-project-title" className={styles.sectionTitle}>
            Новый проект
          </h2>
          <form className={styles.createForm} onSubmit={handleCreate} noValidate>
            <TextField
              label="Название"
              name="projectName"
              placeholder="Например, «Сеть кампуса»"
              value={createName}
              onChange={(event) => {
                setCreateName(event.target.value);
                if (createFieldErrors.name) {
                  setCreateFieldErrors((previous) => ({ ...previous, name: undefined }));
                }
              }}
              error={createFieldErrors.name}
              maxLength={120}
              disabled={creating}
            />
            <TextField
              label="Описание (необязательно)"
              name="projectDescription"
              placeholder="Кратко о проекте"
              value={createDescription}
              onChange={(event) => {
                setCreateDescription(event.target.value);
                if (createFieldErrors.description) {
                  setCreateFieldErrors((previous) => ({ ...previous, description: undefined }));
                }
              }}
              error={createFieldErrors.description}
              maxLength={1000}
              disabled={creating}
            />
            <Button type="submit" loading={creating}>
              Создать проект
            </Button>
          </form>
          {createError && (
            <div className={styles.sectionAlert}>
              <Alert tone="error">{createError}</Alert>
            </div>
          )}
        </section>

        <section aria-labelledby="projects-list-title">
          <div className={styles.listHeader}>
            <h2 id="projects-list-title" className={styles.sectionTitle}>
              Список проектов
            </h2>
            {!loading && !loadError && <span className={styles.count}>{projects.length}</span>}
          </div>

          {actionError && (
            <div className={styles.sectionAlert}>
              <Alert tone="error">{actionError}</Alert>
            </div>
          )}

          {loading ? (
            <div className={styles.stateCard} role="status">
              <span className={styles.spinner} aria-hidden="true" />
              <p>Загружаем проекты…</p>
            </div>
          ) : loadError ? (
            <div className={styles.stateCard}>
              <Alert tone="error">{loadError}</Alert>
              <Button variant="secondary" onClick={() => void loadProjects()}>
                Повторить
              </Button>
            </div>
          ) : projects.length === 0 ? (
            <div className={styles.emptyState}>
              <div className={styles.emptyIcon}>
                <BrandMark size={56} />
              </div>
              <h3>Пока нет проектов</h3>
              <p>
                Создайте первый проект в форме выше — он появится здесь и сохранится в вашем аккаунте.
              </p>
            </div>
          ) : (
            <ul className={styles.list}>
              {projects.map((project) => (
                <li key={project.id} className={styles.card}>
                  {editingId === project.id ? (
                    <form
                      className={styles.renameForm}
                      onSubmit={(event) => void handleRename(event, project)}
                      noValidate
                    >
                      <TextField
                        label="Новое название"
                        name="renameProject"
                        value={editName}
                        onChange={(event) => {
                          setEditName(event.target.value);
                          if (editError) {
                            setEditError(null);
                          }
                        }}
                        error={editError ?? undefined}
                        maxLength={120}
                        disabled={pendingId === project.id}
                        autoFocus
                      />
                      <div className={styles.cardActions}>
                        <Button type="submit" loading={pendingId === project.id}>
                          Сохранить
                        </Button>
                        <Button
                          variant="secondary"
                          onClick={cancelRename}
                          disabled={pendingId === project.id}
                        >
                          Отмена
                        </Button>
                      </div>
                    </form>
                  ) : (
                    <>
                      <div className={styles.cardBody}>
                        <h3 className={styles.projectName}>{project.name}</h3>
                        {project.description && (
                          <p className={styles.projectDescription}>{project.description}</p>
                        )}
                        <p className={styles.projectMeta}>
                          Изменён {formatDateTime(project.updatedAt)}
                          <span aria-hidden="true">·</span>
                          версия {project.version}
                        </p>
                      </div>
                      <div className={styles.cardActions}>
                        <Button
                          variant="secondary"
                          onClick={() => startRename(project)}
                          disabled={pendingId !== null}
                          aria-label={`Переименовать проект «${project.name}»`}
                        >
                          Переименовать
                        </Button>
                        <Button
                          variant="danger"
                          onClick={() => void handleDelete(project)}
                          loading={pendingId === project.id}
                          disabled={pendingId !== null && pendingId !== project.id}
                          aria-label={`Удалить проект «${project.name}»`}
                        >
                          Удалить
                        </Button>
                      </div>
                    </>
                  )}
                </li>
              ))}
            </ul>
          )}
        </section>
      </main>
    </div>
  );
}
