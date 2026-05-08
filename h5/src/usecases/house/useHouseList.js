import { getHouseList } from '@/api/house'
import { getDictList } from '@/api/dict'
import { normalizeHouseListMediaFields } from './houseListMedia'

const normalizeDictList = (list) => {
  if (!Array.isArray(list)) return []
  return list.map((item) => ({
    text: item.label ?? item.dictLabel ?? item.name ?? '',
    value: item.value ?? item.dictValue ?? item.code ?? ''
  }))
}

const normalizeHouseListItem = (item = {}) => {
  return normalizeHouseListMediaFields({
    id: item.id,
    title: item.title || '',
    coverUrl: item.coverUrl || '',
    address: item.address || '',
    tags: Array.isArray(item.tags) ? item.tags : [],
    rent: item.rent ?? 0,
    area: item.area ?? '',
    district: item.district ?? '',
    roomNum: item.roomNum ?? 0,
    hallNum: item.hallNum ?? 0,
    toiletNum: item.toiletNum ?? 0,
    floor: item.floor ?? null,
    totalFloor: item.totalFloor ?? null,
    distance: item.distance ?? null,
    rentType: item.rentType ?? null,
    viewCount: item.viewCount ?? 0,
    collectCount: item.collectCount ?? 0
  })
}

export const useHouseList = () => {
  const fetchHouseList = async (params) => {
    const res = await getHouseList(params)
    const list = Array.isArray(res.data?.list) ? res.data.list : []
    const hasMore = Boolean(res.data?.hasMore)
    const nextCursorTime = res.data?.nextCursorTime || null
    const nextCursorId = res.data?.nextCursorId ?? null

    return {
      list: list.map(normalizeHouseListItem),
      hasMore,
      nextCursorTime,
      nextCursorId
    }
  }

  const fetchDictOptions = async (dictCode) => {
    const res = await getDictList(dictCode)
    return normalizeDictList(res.data)
  }

  return {
    fetchHouseList,
    fetchDictOptions
  }
}
