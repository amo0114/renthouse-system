import request from "@/utils/request";

/**
 * 上传文件 (带业务标识)
 * @param {File} file 文件对象
 * @param {string} businessType 业务类型 (例如: HOUSE_IMAGE)
 * @param {object} options 其他可选参数 { objectId, objectType, customFilename }
 */
export function uploadFile(file, businessType, options = {}) {
  const formData = new FormData();
  formData.append("file", file);
  formData.append("businessType", businessType);
  
  if (options.objectId) formData.append("objectId", options.objectId);
  if (options.objectType) formData.append("objectType", options.objectType);
  if (options.customFilename) formData.append("customFilename", options.customFilename);

  return request({
    url: "/file/upload-business",
    method: "post",
    data: formData,
    headers: {
      "Content-Type": "multipart/form-data",
    },
  });
}
