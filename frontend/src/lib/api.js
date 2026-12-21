export class ApiError extends Error {
  constructor(status, message, fields) {
    super(message)
    this.status = status
    this.fields = fields || {}
  }
}

let onSignedOut = () => {}
/** Called when the server says the session is over. */
export const setSignedOutHandler = (handler) => {
  onSignedOut = handler
}

async function request(method, path, body, signal) {
  const isForm = body instanceof FormData
  let response
  try {
    response = await fetch('/api' + path, {
      method,
      signal,
      headers: {
        'X-Requested-With': 'SecureWatch', // required by the server's CSRF check
        ...(body && !isForm ? { 'Content-Type': 'application/json' } : {}),
      },
      body: isForm ? body : body && JSON.stringify(body),
    })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError(0, 'Cannot reach the server. Check your connection and try again.')
  }
  const text = await response.text()
  let data = null
  try {
    data = text ? JSON.parse(text) : null
  } catch {
    /* a proxy error page, not JSON */
  }
  if (!response.ok) {
    if (response.status === 401 && path !== '/auth/login') onSignedOut()
    throw new ApiError(response.status, data?.message || 'The server is not responding properly. Try again.', data?.fields)
  }
  return data
}

export const api = {
  get: (path, signal) => request('GET', path, undefined, signal),
  post: (path, body = {}) => request('POST', path, body),
  put: (path, body = {}) => request('PUT', path, body),
  patch: (path, body = {}) => request('PATCH', path, body),
}

/** Builds a query string, leaving out empty values. */
export function query(params) {
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== '' && value !== false) search.set(key, value)
  }
  const text = search.toString()
  return text ? '?' + text : ''
}
