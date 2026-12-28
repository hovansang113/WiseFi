import { apiFetch } from './api-fetch.js'

class AuthApiError extends Error {
  constructor(status, invalidFields = []) {
    super('Authentication request failed')
    this.status = status
    this.invalidFields = invalidFields
  }
}

async function request(path, { method = 'POST', body, token } = {}) {
  const headers = new Headers({ Accept: 'application/json' })
  if (body) headers.set('Content-Type', 'application/json')
  if (token) headers.set('Authorization', `Bearer ${token}`)

  const response = await apiFetch(`/api/auth/${path}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined,
  })
  if (response.status === 204) return

  const data = await response.json().catch(() => null)
  if (!response.ok || !data) {
    throw new AuthApiError(response.status, data?.invalidFields)
  }
  return data
}

export const authApi = {
  register: (body) => request('register', { body }),
  login: (body) => request('login', { body }),
  verifySession: (portal, token) => request(`session/${portal}`, { method: 'GET', token }),
  logout: (token) => request('logout', { token }),
}
