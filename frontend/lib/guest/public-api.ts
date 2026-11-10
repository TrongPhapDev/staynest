import "server-only";

export async function publicGet(path: string) {
  try {
    const response = await fetch(
      new URL(
        `/api/v1/${path.startsWith("public/") ? path : `public/${path}`}`,
        process.env.STAYNEST_API_URL || "http://127.0.0.1:8080",
      ),
      {
        cache: "no-store",
        signal: AbortSignal.timeout(8000),
      },
    );
    if (!response.ok)
      return {
        ok: false as const,
        status:
          response.status === 404 ? 404 : response.status === 400 ? 400 : 503,
      };
    return { ok: true as const, body: await response.json() };
  } catch {
    return { ok: false as const, status: 503 };
  }
}

export function positiveId(value: string) {
  return /^[1-9]\d*$/.test(value) && Number.isSafeInteger(Number(value));
}
