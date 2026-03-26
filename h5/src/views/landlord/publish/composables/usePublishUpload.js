import { ref } from 'vue';
import { uploadFile } from '@/api/file';
import { showToast } from 'vant';

export function usePublishUpload(form) {
  const fileList = ref([]);

  // Sync initial images from form to fileList (for Edit mode)
  const syncFromFileList = (imageUrls, imageIds, coverUrl) => {
    fileList.value = imageUrls.map((url, index) => ({
      url,
      status: 'done',
      message: '已上传',
      fileId: imageIds ? imageIds[index] : null,
      isCover: url === coverUrl
    }));
  };

  const afterRead = async (fileItem) => {
    const items = Array.isArray(fileItem) ? fileItem : [fileItem];
    for (const item of items) {
      item.status = 'uploading';
      item.message = '上传中...';
      try {
        const res = await uploadFile(item.file, 'HOUSE_IMAGE');
        if (res.code === 200 && res.data) {
          item.status = 'done';
          item.url = res.data.fullUrl;
          item.fileId = res.data.fileId;
          
          // Auto-set first image as cover if none exists
          if (!form.coverUrl) {
            form.coverUrl = item.url;
            item.isCover = true;
          }
          
          updateForm();
        } else {
          item.status = 'failed';
          item.message = '上传失败';
          showToast('上传失败');
        }
      } catch (error) {
        item.status = 'failed';
        item.message = '网络错误';
      }
    }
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
    const doneItems = fileList.value.filter(i => i.status === 'done' && i.url);
    form.imageUrls = doneItems.map(i => i.url);
    form.imageIds = doneItems.map(i => i.fileId).filter(id => id);
  };

  return {
    fileList,
    afterRead,
    deleteImage,
    setCover,
    syncFromFileList
  };
}
