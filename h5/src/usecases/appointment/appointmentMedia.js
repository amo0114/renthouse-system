import { normalizeFileUrl } from '../../utils/fileUrl.js'

export function normalizeAppointmentMediaFields(data = {}, normalize = normalizeFileUrl) {
  return {
    ...data,
    houseImage: normalize(data.houseImage || '')
  }
}
