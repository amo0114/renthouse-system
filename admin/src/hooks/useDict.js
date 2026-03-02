import { ref, onMounted } from 'vue'
import { getDictList } from '@/api/dict'

// 字典缓存
const dictCache = new Map()

/**
 * 字典 Hook
 * @param {string|string[]} codes - 字典编码，支持单个或多个
 * @returns {Object} { dictMap, getLabel, loading }
 */
export function useDict(codes) {
  const loading = ref(false)
  const dictMap = ref({})
  
  const codeList = Array.isArray(codes) ? codes : [codes]
  
  async function fetchDict() {
    loading.value = true
    try {
      const promises = codeList.map(async (code) => {
        // 优先使用缓存
        if (dictCache.has(code)) {
          return { code, data: dictCache.get(code) }
        }
        const res = await getDictList(code)
        const data = res.data || []
        dictCache.set(code, data)
        return { code, data }
      })
      
      const results = await Promise.all(promises)
      const map = {}
      results.forEach(({ code, data }) => {
        map[code] = data
      })
      dictMap.value = map
    } catch (error) {
      console.error('获取字典失败:', error)
    } finally {
      loading.value = false
    }
  }
  
  /**
   * 根据value获取label
   * @param {string} code - 字典编码
   * @param {any} value - 字典值
   * @returns {string}
   */
  function getLabel(code, value) {
    const list = dictMap.value[code] || []
    // 先按严格相等查找
    let item = list.find(item => item.value === value)
    if (item) return item.label
    // 再按类型转换查找
    item = list.find(item => item.value == value)
    return item ? item.label : value
  }
  
  /**
   * 获取指定字典的选项列表
   * @param {string} code - 字典编码
   * @returns {Array}
   */
  function getOptions(code) {
    return dictMap.value[code] || []
  }
  
  onMounted(() => {
    if (codeList.length > 0) {
      fetchDict()
    }
  })
  
  return {
    loading,
    dictMap,
    getLabel,
    getOptions,
    refresh: fetchDict
  }
}

/**
 * 清除字典缓存
 * @param {string} [code] - 指定编码，不传则清除全部
 */
export function clearDictCache(code) {
  if (code) {
    dictCache.delete(code)
  } else {
    dictCache.clear()
  }
}

export default useDict
