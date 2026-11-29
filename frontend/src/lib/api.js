import { read, write } from './storage.js'

const TOKEN_KEY = 'outliers.token'

export const API_URL = (import.meta.env.VITE_API_URL || '').replace(/\/+$/, '')

export const fileUrl = (url) => (url && url.startsWith('/') ? API_URL + url : url)

export const token = {
  get: () => read(TOKEN_KEY),
  set: (t) => write(TOKEN_KEY, t),
}

export class ApiError extends Error {
  constructor(status, code) {
    super(code)
    this.status = status
    this.code = code
  }
}

let onUnauthorized = () => {}
export const setUnauthorizedHandler = (fn) => {
  onUnauthorized = fn
}

export async function api(path, { method = 'GET', body, form } = {}) {
  const headers = {}
  const t = token.get()
  if (t) headers.Authorization = `Bearer ${t}`
  let payload
  if (form) payload = form
  else if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }

  let res
  try {
    res = await fetch(`${API_URL}/api${path}`, { method, headers, body: payload })
  } catch {
    throw new ApiError(0, 'network')
  }

  const text = await res.text()
  let data = null
  if (text) {
    try {
      data = JSON.parse(text)
    } catch {
      data = null
    }
  }
  if (res.status === 401 && t) onUnauthorized()
  if (!res.ok) throw new ApiError(res.status, data?.message || 'generic')
  return data
}

export function upload(path, file) {
  const form = new FormData()
  form.append('file', file)
  return api(path, { method: 'POST', form })
}

export function errorText(t, e) {
  const key = `errors.${e?.code}`
  const s = t(key)
  return s === key ? t('errors.generic') : s
}
