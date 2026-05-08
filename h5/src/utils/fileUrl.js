function getImportMetaEnv() {
  return typeof import.meta !== 'undefined' && import.meta.env
    ? import.meta.env
    : {}
}

function ensureTrailingSlash(url) {
  return url.endsWith('/') ? url : `${url}/`
}

function inferDevFileBaseUrl(pageOrigin) {
  if (!pageOrigin) {
    return ''
  }

  try {
    const { protocol, hostname } = new URL(pageOrigin)
    return `${protocol}//${hostname}:9000/rent-house/`
  } catch {
    return ''
  }
}

export function resolveFileUrl(rawUrl, options = {}) {
  const trimmedUrl = typeof rawUrl === 'string' ? rawUrl.trim() : ''
  if (!trimmedUrl) {
    return ''
  }

  if (/^(https?:)?\/\//i.test(trimmedUrl) || /^(data|blob):/i.test(trimmedUrl)) {
    return trimmedUrl
  }

  const fileBaseUrl = options.fileBaseUrl?.trim() || ''
  const fallbackBaseUrl = !fileBaseUrl && options.dev
    ? inferDevFileBaseUrl(options.pageOrigin)
    : ''
  const baseUrl = fileBaseUrl || fallbackBaseUrl

  if (!baseUrl) {
    return trimmedUrl
  }

  const normalizedPath = trimmedUrl.replace(/^\/+/, '')
  return new URL(normalizedPath, ensureTrailingSlash(baseUrl)).toString()
}

export function normalizeFileUrl(rawUrl) {
  const env = getImportMetaEnv()

  return resolveFileUrl(rawUrl, {
    fileBaseUrl: env.VITE_FILE_BASE_URL,
    dev: env.DEV,
    pageOrigin: typeof window !== 'undefined' ? window.location.origin : ''
  })
}

export function normalizeFileUrls(urls = []) {
  return Array.isArray(urls) ? urls.map(normalizeFileUrl) : []
}
