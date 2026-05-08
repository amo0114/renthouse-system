import test from 'node:test'
import assert from 'node:assert/strict'
import { resolveFileUrl } from '../../utils/fileUrl.js'
import { normalizeAppointmentMediaFields } from './appointmentMedia.js'

test('normalizeAppointmentMediaFields normalizes relative house images for appointment cards and detail', () => {
  const normalized = normalizeAppointmentMediaFields({
    houseImage: 'upload/house/image/a.jpg'
  }, (rawUrl) => resolveFileUrl(rawUrl, {
    dev: true,
    pageOrigin: 'http://localhost:5173'
  }))

  assert.equal(
    normalized.houseImage,
    'http://localhost:9000/rent-house/upload/house/image/a.jpg'
  )
})
