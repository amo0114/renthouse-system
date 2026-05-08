import { getHouseDetail } from '@/api/house'
import { getFavoriteStatus, addFavorite, removeFavorite } from '@/api/favorite'
import { createAppointment } from '@/api/appointment'
import { startSession } from '@/api/chat'
import { normalizeFileUrl, normalizeFileUrls } from '@/utils/fileUrl'

const normalizeFavoriteStatus = (data) => {
  if (typeof data === 'boolean') return data
  if (data && typeof data.isFavorite === 'boolean') return data.isFavorite
  return false
}

const normalizeHouseDetail = (data = {}) => {
  return {
    ...data,
    images: normalizeFileUrls(data.images || []),
    coverUrl: normalizeFileUrl(data.coverUrl),
    tags: Array.isArray(data.tags) ? data.tags : [],
    facilities: Array.isArray(data.facilities) ? data.facilities : [],
    landlord: data.landlord || {},
    rent: data.rent ?? 0
  }
}

export const useHouseDetail = () => {
  const fetchHouseDetail = async (id) => {
    const res = await getHouseDetail(id)
    return normalizeHouseDetail(res.data)
  }

  const fetchFavoriteStatus = async (id) => {
    const res = await getFavoriteStatus(id)
    return normalizeFavoriteStatus(res.data)
  }

  const addToFavorite = async (id) => {
    await addFavorite(id)
  }

  const removeFromFavorite = async (id) => {
    await removeFavorite(id)
  }

  const submitAppointment = async (payload) => {
    await createAppointment(payload)
  }

  const createChatSession = async (payload) => {
    const res = await startSession(payload)
    return res.data
  }

  return {
    fetchHouseDetail,
    fetchFavoriteStatus,
    addToFavorite,
    removeFromFavorite,
    submitAppointment,
    createChatSession
  }
}
