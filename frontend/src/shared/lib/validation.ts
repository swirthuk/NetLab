const USERNAME_PATTERN = /^[a-z0-9_.-]{3,50}$/;

export function normalizeUsername(value: string): string {
  return value.trim().toLowerCase();
}

export function validateUsername(value: string): string | undefined {
  const normalized = normalizeUsername(value);
  if (!normalized) {
    return 'Введите имя пользователя.';
  }
  if (!USERNAME_PATTERN.test(normalized)) {
    return 'От 3 до 50 символов: латинские буквы, цифры, _, . и -.';
  }
  return undefined;
}

export function validatePasswordForRegistration(password: string): string | undefined {
  if (!password) {
    return 'Введите пароль.';
  }
  if (password.length < 10 || password.length > 72) {
    return 'Пароль должен содержать от 10 до 72 символов.';
  }
  return undefined;
}

export function validateRequired(value: string, message: string): string | undefined {
  return value.trim().length === 0 ? message : undefined;
}
