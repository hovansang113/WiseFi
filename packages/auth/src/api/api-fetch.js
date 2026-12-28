const pagesBuild = import.meta.env?.MODE === 'pages'
const apiOrigin = pagesBuild ? httpsOrigin(import.meta.env.VITE_WISEFI_API_ORIGIN) : ''

function httpsOrigin(value) {
  if (!value?.trim()) return ''
  try {
    const url = new URL(value.trim())
    if (url.protocol === 'https:' && !url.username && !url.password && url.pathname === '/' && !url.search && !url.hash) {
      return url.origin
    }
  } catch {
    // Keep the Pages preview available until a valid HTTPS API origin is configured.
  }
  return ''
}

export const isApiPreview = pagesBuild && !apiOrigin

export function apiFetch(path, options) {
  if (isApiPreview) return Promise.reject(new Error('WiseFi API URL is not configured.'))
  return fetch(`${apiOrigin}${path}`, options)
}
