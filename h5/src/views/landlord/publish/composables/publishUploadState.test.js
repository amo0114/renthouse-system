import test from 'node:test'
import assert from 'node:assert/strict'
import {
  buildCoverFileList,
  mapDoneItemsToFormState,
  normalizePublishMediaState,
  resolveNextCoverUrl,
  validatePublishUploadFile
} from './publishUploadState.js'

test('mapDoneItemsToFormState keeps imageIds aligned with imageUrls', () => {
  const result = mapDoneItemsToFormState([
    { status: 'done', url: 'https://files.example.com/a.jpg', fileId: null },
    { status: 'uploading', url: 'https://files.example.com/uploading.jpg', fileId: 'temp-1' },
    { status: 'done', url: 'https://files.example.com/b.jpg', fileId: 'fid-2' }
  ])

  assert.deepEqual(result.imageUrls, [
    'https://files.example.com/a.jpg',
    'https://files.example.com/b.jpg'
  ])
  assert.deepEqual(result.imageIds, [null, 'fid-2'])
})

test('normalizePublishMediaState normalizes relative publish media for preview', () => {
  const result = normalizePublishMediaState({
    imageUrls: ['upload/house/image/a.jpg'],
    coverUrl: 'upload/house/image/a.jpg'
  })

  assert.deepEqual(result, {
    imageUrls: ['upload/house/image/a.jpg'],
    coverUrl: 'upload/house/image/a.jpg'
  })
})

test('validatePublishUploadFile rejects house images larger than 20MB before request', () => {
  assert.equal(
    validatePublishUploadFile({
      size: 20 * 1024 * 1024 + 1
    }),
    '房源图片不能超过20MB'
  )
})

test('resolveNextCoverUrl replaces existing cover when upload comes from cover editor', () => {
  assert.equal(
    resolveNextCoverUrl(
      'https://files.example.com/old-cover.jpg',
      'https://files.example.com/new-cover.jpg',
      { replaceExisting: true }
    ),
    'https://files.example.com/new-cover.jpg'
  )
})

test('buildCoverFileList returns a single done preview item for current cover', () => {
  assert.deepEqual(
    buildCoverFileList('https://files.example.com/cover.jpg'),
    [{
      url: 'https://files.example.com/cover.jpg',
      status: 'done',
      message: '已上传'
    }]
  )
})
