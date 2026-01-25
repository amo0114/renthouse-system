// 系统消息相关接口
import request from '@/utils/request'

// 模拟数据
// type: 1-系统通知 2-预约提醒 3-账单提醒 4-合同提醒 5-报修通知
const mockMessages = [
  {
    id: 1,
    title: '系统维护通知',
    content: '尊敬的用户，系统将于今晚24:00进行升级维护，预计耗时2小时，期间可能无法访问，请您谅解。',
    type: 1,
    bizType: null,
    bizId: null,
    isRead: 0,
    createTime: '2023-10-25 10:00:00'
  },
  {
    id: 2,
    title: '预约看房提醒',
    content: '您预约的【阳光花园 3-201】看房时间为明日上午10点，请准时前往。',
    type: 2,
    bizType: 'appointment',
    bizId: 101,
    isRead: 0,
    createTime: '2023-10-24 14:30:00'
  },
  {
    id: 3,
    title: '待支付账单提醒',
    content: '您本月的房租账单已生成，金额 3500 元，请于 10 月 30 日前完成支付。',
    type: 3,
    bizType: 'bill',
    bizId: 202,
    isRead: 1,
    createTime: '2023-10-20 09:00:00'
  },
  {
    id: 4,
    title: '合同签署成功',
    content: '您与房东签订的租赁合同已生效，合同编号：HT20231015001。',
    type: 4,
    bizType: 'contract',
    bizId: 303,
    isRead: 1,
    createTime: '2023-10-15 11:20:00'
  },
  {
    id: 5,
    title: '报修受理通知',
    content: '您提交的水管漏水报修申请已受理，维修师傅将于24小时内联系您。',
    type: 5,
    bizType: 'repair',
    bizId: 404,
    isRead: 1,
    createTime: '2023-10-10 16:45:00'
  }
]

// 获取消息列表
export function getSysMessageList(params) {
  return new Promise((resolve) => {
    setTimeout(() => {
      // 简单模拟分页
      resolve({
        code: 200,
        message: 'success',
        data: {
          records: mockMessages,
          total: 5,
          current: 1,
          size: 10
        }
      })
    }, 500)
  })
}

// 标记消息为已读
export function readSysMessage(id) {
  return new Promise((resolve) => {
    setTimeout(() => {
      const msg = mockMessages.find(item => item.id === id)
      if (msg) msg.isRead = 1
      resolve({
        code: 200,
        message: 'success'
      })
    }, 200)
  })
}

// 全部已读
export function readAllSysMessage() {
  return new Promise((resolve) => {
    setTimeout(() => {
      mockMessages.forEach(item => item.isRead = 1)
      resolve({
        code: 200,
        message: 'success'
      })
    }, 300)
  })
}

// 删除消息
export function deleteSysMessage(id) {
  return new Promise((resolve) => {
    setTimeout(() => {
      const index = mockMessages.findIndex(item => item.id === id)
      if (index !== -1) mockMessages.splice(index, 1)
      resolve({
        code: 200,
        message: 'success'
      })
    }, 300)
  })
}
