import request from "@/utils/request";

/**
 * 根据字典编码获取字典列表
 * @param {string} code 字典类型编码
 */
export function getDictList(code) {
  return request({
    url: `/dict/list/${code}`,
    method: "get",
  });
}
