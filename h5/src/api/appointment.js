import request from "@/utils/request";

/**
 * Create appointment
 * POST /api/appointment/create
 */
export function createAppointment(data) {
  return request({
    url: "/appointment/create",
    method: "post",
    data,
  });
}

/**
 * Get tenant appointment list
 * GET /api/appointment/myPage
 */
export function getMyAppointmentPage(params) {
  return request({
    url: "/appointment/myPage",
    method: "get",
    params,
  });
}

/**
 * Get landlord appointment list
 * GET /api/appointment/landlordPage
 */
export function getLandlordAppointmentPage(params) {
  return request({
    url: "/appointment/landlordPage",
    method: "get",
    params,
  });
}

/**
 * Get appointment detail
 * GET /api/appointment/detail/{id}
 */
export function getAppointmentDetail(id) {
  return request({
    url: `/appointment/detail/${id}`,
    method: "get",
  });
}

/**
 * Cancel appointment (Tenant)
 * POST /api/appointment/cancel/{id}
 */
export function cancelAppointment(id, data) {
  return request({
    url: `/appointment/cancel/${id}`,
    method: "post",
    data
  });
}

/**
 * Confirm appointment (Landlord)
 * POST /api/appointment/confirm/{id}
 */
export function confirmAppointment(id) {
  return request({
    url: `/appointment/confirm/${id}`,
    method: "post",
  });
}

/**
 * Cancel appointment (Landlord)
 * POST /api/appointment/landlordCancel/{id}
 */
export function landlordCancelAppointment(id, data) {
  return request({
    url: `/appointment/landlordCancel/${id}`,
    method: "post",
    data
  });
}

/**
 * Complete appointment (Landlord)
 * POST /api/appointment/complete/{id}
 */
export function completeAppointment(id) {
  return request({
    url: `/appointment/complete/${id}`,
    method: "post",
  });
}
