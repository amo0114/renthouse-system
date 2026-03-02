import request from "@/utils/request";

/**
 * 获取字典列表（分页）
 * @param {Object} params - 查询参数
 */
export function getDictPage(params) {
  return request({
    url: "/dict/page",
    method: "get",
    params,
  });
}

/**
 * 获取字典树形结构
 */
export function getDictTree() {
  return request({
    url: "/dict/tree",
    method: "get",
  });
}

/**
 * 获取字典列表（通用接口，支持枚举/数据库）
 * @param {string} code - 字典编码
 * @returns {Promise<{label: string, value: any}[]>}
 */
export function getDictList(code) {
  return request({
    url: `/dict/list/${code}`,
    method: "get",
  });
}

/**
 * 根据编码获取字典项（旧接口，建议使用getDictList）
 * @param {string} code - 字典编码
 */
export function getDictByCode(code) {
  return request({
    url: `/dict/code/${code}`,
    method: "get",
  });
}

/**
 * 新增字典类型
 * @param {Object} data - 字典类型信息
 */
export function addDictType(data) {
  return request({
    url: "/dict/type",
    method: "post",
    data,
  });
}

/**
 * 新增字典项
 * @param {Object} data - 字典项信息
 */
export function addDictItem(data) {
  return request({
    url: "/dict",
    method: "post",
    data,
  });
}

/**
 * 更新字典
 * @param {Object} data - 字典信息（包含id）
 */
export function updateDict(data) {
  return request({
    url: "/dict",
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
    url: `/dict/${id}`,
    method: "delete",
  });
}
