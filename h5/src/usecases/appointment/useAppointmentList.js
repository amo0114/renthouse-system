import { getMyAppointmentPage, getLandlordAppointmentPage } from '@/api/appointment'
import { normalizeAppointmentMediaFields } from './appointmentMedia'

const normalizeAppointmentListItem = (item = {}) => {
  return normalizeAppointmentMediaFields({
    id: item.id,
    status: item.status ?? 0,
    houseImage: item.houseImage || '',
    houseTitle: item.houseTitle || '',
    houseAddress: item.houseAddress || '',
    contactName: item.contactName || '',
    contactPhone: item.contactPhone || '',
    appointDate: item.appointDate || '',
    appointStart: item.appointStart || '',
    appointEnd: item.appointEnd || ''
  })
}

export const useAppointmentList = () => {
  const fetchMyAppointmentPage = async (params) => {
    const res = await getMyAppointmentPage(params)
    const records = Array.isArray(res.data?.records) ? res.data.records : []

    return records.map(normalizeAppointmentListItem)
  }

  const fetchLandlordAppointmentPage = async (params) => {
    const res = await getLandlordAppointmentPage(params)
    const records = Array.isArray(res.data?.records) ? res.data.records : []

    return records.map(normalizeAppointmentListItem)
  }

  return {
    fetchMyAppointmentPage,
    fetchLandlordAppointmentPage
  }
}
