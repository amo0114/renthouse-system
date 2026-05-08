import test from 'node:test'
import assert from 'node:assert/strict'
import { resolveFileUrl } from './fileUrl.js'

test('resolveFileUrl keeps absolute URLs unchanged', () => {
  assert.equal(
    resolveFileUrl('https://static.example.com/upload/house/image/a.jpg', {
      fileBaseUrl: 'https://files.example.com/'
    }),
    'https://static.example.com/upload/house/image/a.jpg'
  )
})

test('resolveFileUrl joins relative paths with explicit file base url', () => {
  assert.equal(
    resolveFileUrl('upload/house/image/a.jpg', {
      fileBaseUrl: 'https://files.example.com/base/'
    }),
    'https://files.example.com/base/upload/house/image/a.jpg'
  )
})

test('resolveFileUrl infers local minio base url during development', () => {
  assert.equal(
    resolveFileUrl('upload/house/image/a.jpg', {
      dev: true,
      pageOrigin: 'http://localhost:5173'
    }),
    'http://localhost:9000/rent-house/upload/house/image/a.jpg'
  )
})

test('resolveFileUrl uses configured development file base url when provided', () => {
  assert.equal(
    resolveFileUrl('upload/house/image/a.jpg', {
      fileBaseUrl: 'http://10.123.203.3:9000/rent-house/',
      dev: true,
      pageOrigin: 'http://localhost:5173'
    }),
    'http://10.123.203.3:9000/rent-house/upload/house/image/a.jpg'
  )
})
