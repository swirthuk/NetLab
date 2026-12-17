import { useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { registerAccount } from '../features/auth/api';
import { AuthLayout } from '../features/auth/AuthLayout';
import authStyles from '../features/auth/AuthPages.module.css';
import { getErrorMessage, getFieldErrors } from '../shared/api/errors';
import {
  normalizeUsername,
  validatePasswordForRegistration,
  validateUsername,
} from '../shared/lib/validation';
import { Alert } from '../shared/ui/Alert';
import { Button } from '../shared/ui/Button';
import { TextField } from '../shared/ui/TextField';

interface RegisterFieldErrors {
  username?: string;
  password?: string;
  confirmPassword?: string;
}

export function RegisterPage() {
  const navigate = useNavigate();
  const location = useLocation();

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [fieldErrors, setFieldErrors] = useState<RegisterFieldErrors>({});
  const [serverError, setServerError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  function clearFieldError(field: keyof RegisterFieldErrors) {
    if (fieldErrors[field]) {
      setFieldErrors((previous) => ({ ...previous, [field]: undefined }));
    }
  }

  function handleUsernameChange(event: ChangeEvent<HTMLInputElement>) {
    setUsername(event.target.value);
    clearFieldError('username');
  }

  function handlePasswordChange(event: ChangeEvent<HTMLInputElement>) {
    setPassword(event.target.value);
    clearFieldError('password');
  }

  function handleConfirmChange(event: ChangeEvent<HTMLInputElement>) {
    setConfirmPassword(event.target.value);
    clearFieldError('confirmPassword');
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setServerError(null);

    const errors: RegisterFieldErrors = {
      username: validateUsername(username),
      password: validatePasswordForRegistration(password),
      confirmPassword: !confirmPassword
        ? 'Повторите пароль.'
        : confirmPassword !== password
          ? 'Пароли не совпадают.'
          : undefined,
    };
    setFieldErrors(errors);
    if (errors.username || errors.password || errors.confirmPassword) {
      return;
    }

    setSubmitting(true);
    try {
      await registerAccount({ username: normalizeUsername(username), password });
      const from = (location.state as { from?: unknown } | null)?.from;
      navigate('/login', { replace: true, state: { registered: true, from } });
    } catch (error) {
      const serverFields = getFieldErrors(error);
      if (serverFields.username || serverFields.password) {
        setFieldErrors((previous) => ({
          ...previous,
          username: serverFields.username ?? previous.username,
          password: serverFields.password ?? previous.password,
        }));
      }
      setServerError(getErrorMessage(error, 'Не удалось создать аккаунт. Попробуйте ещё раз.'));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout title="Регистрация" subtitle="Создайте аккаунт, чтобы сохранять свои проекты.">
      {serverError && (
        <div style={{ marginBottom: '1rem' }}>
          <Alert tone="error">{serverError}</Alert>
        </div>
      )}

      <form className={authStyles.form} onSubmit={handleSubmit} noValidate>
        <div className={authStyles.fields}>
          <TextField
            label="Имя пользователя"
            name="username"
            autoComplete="username"
            placeholder="student1"
            hint="От 3 до 50 символов: латинские буквы, цифры, _, . и -."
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
            autoComplete="new-password"
            hint="От 10 до 72 символов."
            value={password}
            onChange={handlePasswordChange}
            error={fieldErrors.password}
            disabled={submitting}
          />
          <TextField
            label="Повторите пароль"
            name="confirmPassword"
            type="password"
            autoComplete="new-password"
            value={confirmPassword}
            onChange={handleConfirmChange}
            error={fieldErrors.confirmPassword}
            disabled={submitting}
          />
        </div>
        <Button type="submit" className={authStyles.submit} loading={submitting}>
          Создать аккаунт
        </Button>
      </form>

      <p className={authStyles.footer}>
        Уже есть аккаунт?{' '}
        <Link to="/login" state={location.state}>
          Войти
        </Link>
      </p>
    </AuthLayout>
  );
}
