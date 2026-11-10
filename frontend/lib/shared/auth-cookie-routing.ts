export function authCookieNames(endpoint: string): string[] {
  const match = /^auth\/(guest|partner|admin)\/(?:login|register|refresh|logout|me|session)$/.exec(endpoint);
  if (match) return [`${match[1]}_token`, `${match[1]}_refresh_token`];
  return [];
}

export function authCookieHeader(endpoint: string, read: (name: string) => string | undefined): string | null {
  const values = authCookieNames(endpoint).flatMap(name => {
    const value = read(name);
    return value && /^[!#-+\--:<-\[\]-~]+$/.test(value) ? [`${name}=${value}`] : [];
  });
  return values.length ? values.join("; ") : null;
}
