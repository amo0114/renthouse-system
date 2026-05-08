import { getAppointmentDetail, cancelAppointment, confirmAppointment, landlordCancelAppointment, completeAppointment } from '@/api/appointment'
import { normalizeAppointmentMediaFields } from './appointmentMedia'

const normalizeAppointmentDetail = (data = {}) => {
  return normalizeAppointmentMediaFields({
    ...data,
    contactName: data.contactName || '',
    contactPhone: data.contactPhone || '',
    houseTitle: data.houseTitle || '',
    houseAddress: data.houseAddress || '',
    appointDate: data.appointDate || '',
    appointStart: data.appointStart || '',
    appointEnd: data.appointEnd || ''
  })
}

export const useAppointmentDetail = () => {
  const fetchAppointmentDetail = async (id) => {
    const res = await getAppointmentDetail(id)
    return normalizeAppointmentDetail(res.data)
  }

  const confirm = async (id) => {
    await confirmAppointment(id)
  }

  const cancel = async (id, payload) => {
    await cancelAppointment(id, payload)
  }

  const landlordCancel = async (id, payload) => {
    await landlordCancelAppointment(id, payload)
  }

  const complete = async (id) => {
    await completeAppointment(id)
  }

  return {
    fetchAppointmentDetail,
    confirm,
    cancel,
    landlordCancel,
    complete
  }
}
