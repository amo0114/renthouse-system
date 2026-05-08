import { normalizeFileUrl } from '../../utils/fileUrl.js'

export function normalizeHistoryMediaFields(data = {}, normalize = normalizeFileUrl) {
  const normalizeFn = typeof normalize === 'function' ? normalize : normalizeFileUrl

  return {
    ...data,
    coverUrl: normalizeFn(data.coverUrl || '')
  }
}
