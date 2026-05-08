import test from 'node:test'
import assert from 'node:assert/strict'
import { resolveFileUrl } from '../../utils/fileUrl.js'
import { normalizeHouseListMediaFields } from './houseListMedia.js'

test('normalizeHouseListMediaFields normalizes relative cover images for list cards', () => {
  const normalized = normalizeHouseListMediaFields({
    coverUrl: 'upload/house/image/list-cover.jpg'
  }, (rawUrl) => resolveFileUrl(rawUrl, {
    dev: true,
    pageOrigin: 'http://localhost:5173'
  }))

  assert.equal(
    normalized.coverUrl,
    'http://localhost:9000/rent-house/upload/house/image/list-cover.jpg'
  )
})
