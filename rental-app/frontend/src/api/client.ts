// Small fetch wrapper for the Rentaly REST API.
// - Sends the session cookie (credentials: 'include').
// - Sends the X-XSRF-TOKEN header on state-changing requests (CSRF protection).

const CSRF_COOKIE = 'XSRF-TOKEN'

export class ApiError extends Error {
  status: number
  constructor(message: string, status: number) {
    super(message)
    this.status = status
  }
}

function readCookie(name: string): string | null {
  const match = document.cookie.match(new RegExp('(^|;\\s*)' + name + '=([^;]*)'))
  return match ? decodeURIComponent(match[2]) : null
}

export async function ensureCsrf(): Promise<void> {
  try {
    await fetch('/api/csrf-token', { credentials: 'include' })
  } catch {
    // ignore; a mutation will retry
  }
}

async function csrfHeaders(): Promise<Record<string, string>> {
  let token = readCookie(CSRF_COOKIE)
  if (!token) {
    await ensureCsrf()
    token = readCookie(CSRF_COOKIE)
  }
  return token ? { 'X-XSRF-TOKEN': token } : {}
}

async function extractError(res: Response): Promise<string> {
  const text = await res.text()
  if (!text) return `Request failed (${res.status})`
  try {
    const parsed = JSON.parse(text)
    return parsed.message || parsed.error || text
  } catch {
    return text
  }
}

export async function apiGet<T>(path: string): Promise<T> {
  const res = await fetch(path, { credentials: 'include' })
  if (!res.ok) throw new ApiError(await extractError(res), res.status)
  return res.json() as Promise<T>
}

async function mutate<T>(
  method: string,
  path: string,
  body?: BodyInit,
  contentType?: string,
): Promise<T> {
  const headers: Record<string, string> = { ...(await csrfHeaders()) }
  if (contentType) headers['Content-Type'] = contentType
  const res = await fetch(path, {
    method,
    headers,
    body,
    credentials: 'include',
  })
  if (!res.ok) throw new ApiError(await extractError(res), res.status)
  const text = await res.text()
  if (!text) return undefined as T
  try {
    return JSON.parse(text) as T
  } catch {
    return text as unknown as T
  }
}

export function apiPostJson<T>(path: string, body: unknown): Promise<T> {
  return mutate<T>('POST', path, JSON.stringify(body), 'application/json')
}

export function apiPutJson<T>(path: string, body: unknown): Promise<T> {
  return mutate<T>('PUT', path, JSON.stringify(body), 'application/json')
}

export function apiDelete<T>(path: string): Promise<T> {
  return mutate<T>('DELETE', path)
}

export function apiPostForm<T>(path: string, params: Record<string, string>): Promise<T> {
  return mutate<T>('POST', path, new URLSearchParams(params).toString(), 'application/x-www-form-urlencoded')
}

export function apiPost<T>(path: string, body?: unknown): Promise<T> {
  if (body === undefined) return mutate<T>('POST', path)
  return apiPostJson<T>(path, body)
}

export function apiPostMultipart<T>(path: string, formData: FormData): Promise<T> {
  return mutate<T>('POST', path, formData)
}
