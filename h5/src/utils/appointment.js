
export const appointmentStatusMap = {
  0: { text: '待确认', desc: '您可以随时取消，房东确认后将通知您前往看房', class: 'status-pending' },
  1: { text: '已确认', desc: '房东已确认，请在预约时间准时到达，或提前联系房东', class: 'status-confirmed' },
  2: { text: '已取消', desc: '该预约已取消，无需前往', class: 'status-cancelled' },
  3: { text: '已完成', desc: '看房已完成，感谢您的使用', class: 'status-completed' },
  4: { text: '已爽约', desc: '未按时到达，系统自动标记为爽约', class: 'status-noshow' }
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
