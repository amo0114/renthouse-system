import request from "@/utils/request";

/**
 * 获取字典列表（分页）
 * @param {Object} params - 查询参数
 */
export function getDictPage(params) {
  return request({
    url: "/admin/dict/page",
    method: "get",
    params,
  });
}

/**
 * 获取字典树形结构
 */
export function getDictTree() {
  return request({
    url: "/admin/dict/tree",
    method: "get",
  });
}

/**
 * 根据编码获取字典项
 * @param {string} code - 字典编码
 */
export function getDictByCode(code) {
  return request({
    url: `/admin/dict/code/${code}`,
    method: "get",
  });
}

/**
 * 添加字典
 * @param {Object} data - 字典信息
 */
export function addDict(data) {
  return request({
    url: "/admin/dict",
    method: "post",
    data,
  });
}

/**
 * 更新字典
 * @param {number} id - 字典ID
 * @param {Object} data - 字典信息
 */
export function updateDict(id, data) {
  return request({
    url: `/admin/dict/${id}`,
    method: "put",
    data,
  });
}

/**
 * 删除字典
 * @param {number} id - 字典ID
 */
export function deleteDict(id) {
  return request({
    url: `/admin/dict/${id}`,
    method: "delete",
  });
}
