interface RedirectState {
  from?: unknown;
}

export function readRedirectTarget(state: unknown): string {
  const from = (state as RedirectState | null | undefined)?.from;
  if (typeof from !== 'string' || !from.startsWith('/') || from.startsWith('//')) {
    return '/projects';
  }
  if (from === '/login' || from === '/register') {
    return '/projects';
  }
  return from;
}
