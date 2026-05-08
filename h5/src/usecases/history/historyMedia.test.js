import test from 'node:test'
import assert from 'node:assert/strict'
import { resolveFileUrl } from '../../utils/fileUrl.js'
import { normalizeHistoryMediaFields } from './historyMedia.js'

test('normalizeHistoryMediaFields normalizes relative history cover images', () => {
  const normalized = normalizeHistoryMediaFields({
    coverUrl: 'upload/house/image/history-cover.jpg'
  }, (rawUrl) => resolveFileUrl(rawUrl, {
    dev: true,
    pageOrigin: 'http://localhost:5173'
  }))

  assert.equal(
    normalized.coverUrl,
    'http://localhost:9000/rent-house/upload/house/image/history-cover.jpg'
  )
})

test('normalizeHistoryMediaFields stays safe when used directly as an Array.map callback', () => {
  const normalized = [{
    coverUrl: 'upload/house/image/history-cover.jpg'
  }].map(normalizeHistoryMediaFields)

  assert.equal(normalized[0].coverUrl, 'upload/house/image/history-cover.jpg')
})
