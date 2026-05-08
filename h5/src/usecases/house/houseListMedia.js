import { normalizeFileUrl } from '../../utils/fileUrl.js'

export function normalizeHouseListMediaFields(data = {}, normalize = normalizeFileUrl) {
  return {
    ...data,
    coverUrl: normalize(data.coverUrl || '')
  }
}
