import { normalizeFileUrl, normalizeFileUrls } from '../../../../utils/fileUrl.js'

export const HOUSE_IMAGE_MAX_SIZE = 20 * 1024 * 1024

export function normalizePublishMediaState(state = {}) {
  const imageUrls = normalizeFileUrls(state.imageUrls || [])
  const coverUrl = normalizeFileUrl(state.coverUrl || '')

  return {
    imageUrls,
    coverUrl
  }
}

export function validatePublishUploadFile(file) {
  if (file?.size > HOUSE_IMAGE_MAX_SIZE) {
    return '房源图片不能超过20MB'
  }

  return ''
}

export function resolveNextCoverUrl(currentCoverUrl, uploadedUrl, options = {}) {
  const normalizedCurrentCoverUrl = normalizeFileUrl(currentCoverUrl || '')
  const normalizedUploadedUrl = normalizeFileUrl(uploadedUrl || '')
  const replaceExisting = options.replaceExisting === true

  if (!normalizedUploadedUrl) {
    return normalizedCurrentCoverUrl
  }

  if (replaceExisting || !normalizedCurrentCoverUrl) {
    return normalizedUploadedUrl
  }

  return normalizedCurrentCoverUrl
}

export function buildCoverFileList(coverUrl) {
  const normalizedCoverUrl = normalizeFileUrl(coverUrl || '')

  if (!normalizedCoverUrl) {
    return []
  }

  return [{
    url: normalizedCoverUrl,
    status: 'done',
    message: '已上传'
  }]
}

export function mapDoneItemsToFormState(fileList = []) {
  const doneItems = fileList.filter(item => item?.status === 'done' && item?.url)

  return {
    imageUrls: doneItems.map(item => item.url),
    imageIds: doneItems.map(item => item.fileId ?? null)
  }
}
