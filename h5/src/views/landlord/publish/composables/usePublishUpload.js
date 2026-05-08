import { ref } from 'vue';
import { uploadFile } from '@/api/file';
import { showToast } from 'vant';
import {
  mapDoneItemsToFormState,
  normalizePublishMediaState,
  resolveNextCoverUrl,
  validatePublishUploadFile
} from './publishUploadState.js';

export function usePublishUpload(form) {
  const fileList = ref([]);

  // Sync initial images from form to fileList (for Edit mode)
  const syncFromFileList = (imageUrls, imageIds, coverUrl) => {
    const normalizedState = normalizePublishMediaState({ imageUrls, coverUrl });

    form.imageUrls = normalizedState.imageUrls;
    form.coverUrl = normalizedState.coverUrl;

    fileList.value = normalizedState.imageUrls.map((url, index) => ({
      url,
      status: 'done',
      message: '已上传',
      fileId: imageIds ? imageIds[index] : null,
      isCover: url === normalizedState.coverUrl
    }));
  };

  const uploadItems = async (fileItem, options = {}) => {
    const replaceCover = options.replaceCover === true;
    const syncGallery = options.syncGallery !== false;
    const items = Array.isArray(fileItem) ? fileItem : [fileItem];

    for (const item of items) {
      const validationMessage = validatePublishUploadFile(item.file);
      if (validationMessage) {
        item.status = 'failed';
        item.message = '文件过大';
        showToast(validationMessage);
        continue;
      }

      item.status = 'uploading';
      item.message = '上传中...';
      try {
        const res = await uploadFile(item.file, 'HOUSE_IMAGE');
        if (res.code === 200 && res.data) {
          item.status = 'done';
          item.url = res.data.fullUrl || res.data.url || '';
          item.fileId = res.data.fileId;

          if (!item.url) {
            item.status = 'failed';
            item.message = '上传失败';
            showToast('上传失败');
            continue;
          }
          
          const nextCoverUrl = resolveNextCoverUrl(form.coverUrl, item.url, {
            replaceExisting: replaceCover
          });

          if (nextCoverUrl) {
            form.coverUrl = nextCoverUrl;
          }

          // Gallery upload auto-selects first successful image as cover only when there is no cover yet.
          if (!replaceCover && nextCoverUrl === item.url) {
            item.isCover = true;
          }

          if (syncGallery) {
            updateForm();
          }
        } else {
          item.status = 'failed';
          item.message = '上传失败';
          showToast('上传失败');
        }
      } catch (error) {
        item.status = 'failed';
        item.message = error?.message || '上传失败';
      }
    }
  };

  const afterRead = async (fileItem) => {
    await uploadItems(fileItem);
  };

  const afterReadCover = async (fileItem) => {
    await uploadItems(fileItem, {
      replaceCover: true,
      syncGallery: false
    });
  };

  const deleteImage = (index) => {
    const deletedItem = fileList.value[index];
    fileList.value.splice(index, 1);
    
    // If deleted was cover, pick next available
    if (deletedItem.url === form.coverUrl) {
      if (fileList.value.length > 0) {
        const next = fileList.value.find(i => i.status === 'done');
        if (next) {
          form.coverUrl = next.url;
          next.isCover = true;
        } else {
          form.coverUrl = '';
        }
      } else {
        form.coverUrl = '';
      }
    }
    updateForm();
  };

  const setCover = (index) => {
    const item = fileList.value[index];
    if (item.status !== 'done') return;
    
    fileList.value.forEach(i => i.isCover = false);
    item.isCover = true;
    form.coverUrl = item.url;
    showToast('封面设置成功');
  };

  const updateForm = () => {
    const { imageUrls, imageIds } = mapDoneItemsToFormState(fileList.value);
    form.imageUrls = imageUrls;
    form.imageIds = imageIds;
  };

  return {
    fileList,
    afterRead,
    afterReadCover,
    deleteImage,
    setCover,
    syncFromFileList
  };
}
