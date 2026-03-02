
/**
 * 预约状态映射（基础信息）
 */
export const appointmentStatusMap = {
  0: { text: '待确认', class: 'status-pending' },
  1: { text: '已确认', class: 'status-confirmed' },
  2: { text: '已取消', class: 'status-cancelled' },
  3: { text: '已完成', class: 'status-completed' },
  4: { text: '已爽约', class: 'status-noshow' }
};

/**
 * 状态描述（区分租客/房东视角）
 * @param {number} status 状态码
 * @param {boolean} isTenant 是否租客视角
 */
export const getStatusDesc = (status, isTenant) => {
  const descMap = {
    0: {
      tenant: '等待房东确认，您可以随时取消',
      landlord: '租客发起预约，请确认或拒绝'
    },
    1: {
      tenant: '房东已确认，请在预约时间准时到达',
      landlord: '预约已确认，请等待租客到访，完成后请点击确认'
    },
    2: {
      tenant: '该预约已取消',
      landlord: '该预约已取消'
    },
    3: {
      tenant: '看房已完成，感谢您的使用',
      landlord: '看房已完成'
    },
    4: {
      tenant: '未按时到场，已标记为爽约',
      landlord: '租客未按时到场，已标记为爽约'
    }
  };
  return descMap[status]?.[isTenant ? 'tenant' : 'landlord'] || '';
};

export const appointmentStatusIconMap = {
    0: 'clock', // Pending
    1: 'checked', // Confirmed
    2: 'clear', // Cancelled
    3: 'passed', // Completed
    4: 'warning' // No Show
};

export const appointmentStatusTagTypeMap = {
    0: 'warning',
    1: 'success',
    2: 'default',
    3: 'primary',
    4: 'danger'
};

export const getStatusIconName = (status) => {
    return appointmentStatusIconMap[status] || 'info';
};

export const getStatusTagType = (status) => {
    return appointmentStatusTagTypeMap[status] || 'default';
};
