// Thin fetch wrapper around the MA Turf Park backend API.
// Handles base URL, JSON (de)serialization, bearer auth, and RFC 7807 errors.

const BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api/v1'
const TOKEN_KEY = 'ssa_admin_token'

export const getToken = () => {
  try {
    return localStorage.getItem(TOKEN_KEY)
  } catch {
    return null
  }
}

export const setToken = (token) => {
  try {
    if (token) localStorage.setItem(TOKEN_KEY, token)
    else localStorage.removeItem(TOKEN_KEY)
  } catch {
    /* ignore */
  }
}

export class ApiError extends Error {
  constructor(message, status, code) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
  }
}

export async function apiFetch(path, { method = 'GET', body, auth = false, token } = {}) {
  const headers = { Accept: 'application/json' }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  // An explicit `token` (e.g. the customer JWT) wins; otherwise `auth: true`
  // falls back to the stored admin token.
  const bearer = token || (auth ? getToken() : null)
  if (bearer) headers.Authorization = `Bearer ${bearer}`

  let res
  try {
    res = await fetch(`${BASE_URL}${path}`, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch (networkError) {
    throw new ApiError('Cannot reach the server. Is the backend running?', 0, 'NETWORK_ERROR')
  }

  if (res.status === 204) return null

  const text = await res.text()
  const data = text ? safeParse(text) : null

  if (!res.ok) {
    const message = data?.detail || data?.title || `Request failed (${res.status})`
    throw new ApiError(message, res.status, data?.code)
  }
  return data
}

function safeParse(text) {
  try {
    return JSON.parse(text)
  } catch {
    return null
  }
}
