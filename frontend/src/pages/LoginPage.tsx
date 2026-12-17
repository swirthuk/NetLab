import { useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../features/auth/AuthContext';
import { AuthLayout } from '../features/auth/AuthLayout';
import authStyles from '../features/auth/AuthPages.module.css';
import { getErrorMessage } from '../shared/api/errors';
import { readRedirectTarget } from '../shared/lib/redirect';
import { validateRequired } from '../shared/lib/validation';
import { Alert } from '../shared/ui/Alert';
import { Button } from '../shared/ui/Button';
import { TextField } from '../shared/ui/TextField';

interface LoginFieldErrors {
  username?: string;
  password?: string;
}

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [fieldErrors, setFieldErrors] = useState<LoginFieldErrors>({});
  const [serverError, setServerError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const registered = Boolean((location.state as { registered?: boolean } | null)?.registered);

  function handleUsernameChange(event: ChangeEvent<HTMLInputElement>) {
    setUsername(event.target.value);
    if (fieldErrors.username) {
      setFieldErrors((previous) => ({ ...previous, username: undefined }));
    }
  }

  function handlePasswordChange(event: ChangeEvent<HTMLInputElement>) {
    setPassword(event.target.value);
    if (fieldErrors.password) {
      setFieldErrors((previous) => ({ ...previous, password: undefined }));
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setServerError(null);

    const errors: LoginFieldErrors = {
      username: validateRequired(username, 'Введите имя пользователя.'),
      password: validateRequired(password, 'Введите пароль.'),
    };
    setFieldErrors(errors);
    if (errors.username || errors.password) {
      return;
    }

    setSubmitting(true);
    try {
      await login({ username: username.trim(), password });
      navigate(readRedirectTarget(location.state), { replace: true });
    } catch (error) {
      setServerError(getErrorMessage(error, 'Не удалось войти. Попробуйте ещё раз.'));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout title="Вход" subtitle="Войдите, чтобы продолжить работу со своими проектами.">
      <div className={authStyles.fields} style={{ marginBottom: registered || serverError ? '1rem' : 0 }}>
        {registered && <Alert tone="success">Аккаунт создан. Теперь войдите.</Alert>}
        {serverError && <Alert tone="error">{serverError}</Alert>}
      </div>

      <form className={authStyles.form} onSubmit={handleSubmit} noValidate>
        <div className={authStyles.fields}>
          <TextField
            label="Имя пользователя"
            name="username"
            autoComplete="username"
            placeholder="student1"
            value={username}
            onChange={handleUsernameChange}
            error={fieldErrors.username}
            disabled={submitting}
            autoFocus
          />
          <TextField
            label="Пароль"
            name="password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={handlePasswordChange}
            error={fieldErrors.password}
            disabled={submitting}
          />
        </div>
        <Button type="submit" className={authStyles.submit} loading={submitting}>
          Войти
        </Button>
      </form>

      <p className={authStyles.footer}>
        Нет аккаунта?{' '}
        <Link to="/register" state={location.state}>
          Зарегистрироваться
        </Link>
      </p>
    </AuthLayout>
  );
}
