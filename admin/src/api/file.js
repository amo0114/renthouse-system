import request from "@/utils/request";

/**
 * 文件上传 (带业务标识)
 * @param {Object} params - 上传参数
 * @param {File} params.file - 文件对象
 * @param {string} params.businessType - 业务类型 (例如: HOUSE_IMAGE, USER_AVATAR)
 * @param {string} [params.objectId] - 业务对象ID
 * @param {string} [params.objectType] - 业务对象类型
 * @param {string} [params.customFilename] - 自定义文件名
 */
export function uploadFile(params) {
  const formData = new FormData();
  formData.append("file", params.file);
  formData.append("businessType", params.businessType);
  if (params.objectId) formData.append("objectId", params.objectId);
  if (params.objectType) formData.append("objectType", params.objectType);
  if (params.customFilename) formData.append("customFilename", params.customFilename);

  return request({
    url: "/file/upload-business",
    method: "post",
    data: formData,
    headers: {
      "Content-Type": undefined,
    },
  });
}

/**
 * 获取所有业务类型
 */
export function getBusinessTypes() {
  return request({
    url: "/file/business-types",
    method: "get",
  });
}
