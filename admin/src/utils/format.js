import dayjs from "dayjs";

/**
 * 格式化日期
 * @param {string|Date} date 日期
 * @param {string} format 格式
 */
export function formatDate(date, format = "YYYY-MM-DD") {
  if (!date) return "-";
  return dayjs(date).format(format);
}

/**
 * 格式化日期时间
 * @param {string|Date} date 日期
 */
export function formatDateTime(date) {
  return formatDate(date, "YYYY-MM-DD HH:mm:ss");
}

/**
 * 格式化金额
 * @param {number} amount 金额
 * @param {number} decimals 小数位数
 */
export function formatMoney(amount, decimals = 2) {
  if (amount === null || amount === undefined) return "¥0.00";
  return (
    "¥" +
    Number(amount)
      .toFixed(decimals)
      .replace(/\B(?=(\d{3})+(?!\d))/g, ",")
  );
}

/**
 * 格式化面积
 * @param {number} area 面积
 */
export function formatArea(area) {
  if (!area) return "-";
  return `${area}㎡`;
}

/**
 * 格式化手机号（脱敏）
 * @param {string} phone 手机号
 */
export function formatPhone(phone) {
  if (!phone) return "-";
  return phone.replace(/(\d{3})\d{4}(\d{4})/, "$1****$2");
}

/**
 * 格式化身份证号（脱敏）
 * @param {string} idCard 身份证号
 */
export function formatIdCard(idCard) {
  if (!idCard) return "-";
  return idCard.replace(/^(.{6})(.*)(.{4})$/, (match, p1, p2, p3) => {
    return p1 + "*".repeat(p2.length) + p3;
  });
}

/**
 * 用户角色映射
 */
export const roleMap = {
  1: { text: "管理员", type: "danger" },
  2: { text: "房东", type: "warning" },
  3: { text: "租客", type: "success" },
};

/**
 * 用户状态映射
 */
export const userStatusMap = {
  0: { text: "禁用", type: "danger" },
  1: { text: "正常", type: "success" },
};

/**
 * 房源状态映射
 */
export const houseStatusMap = {
  0: { text: "审核中", type: "warning" },
  1: { text: "已发布", type: "success" },
  2: { text: "已租出", type: "primary" },
  3: { text: "已下架", type: "info" },
};

/**
 * 合同状态映射
 */
export const agreementStatusMap = {
  0: { text: "待签署", type: "info" },
  1: { text: "待房东签", type: "warning" },
  2: { text: "待租客签", type: "warning" },
  3: { text: "已生效", type: "success" },
  4: { text: "已到期", type: "info" },
  5: { text: "已解约", type: "danger" },
  6: { text: "已作废", type: "info" },
};

/**
 * 账单状态映射
 */
export const billStatusMap = {
  0: { text: "待支付", type: "warning" },
  1: { text: "已支付", type: "success" },
  2: { text: "已逾期", type: "danger" },
  3: { text: "已作废", type: "info" },
};

/**
 * 报修状态映射
 */
export const repairStatusMap = {
  0: { text: "待处理", type: "warning" },
  1: { text: "处理中", type: "primary" },
  2: { text: "已完成", type: "success" },
  3: { text: "已取消", type: "info" },
  4: { text: "已拒绝", type: "danger" },
  待处理: { text: "待处理", type: "warning" },
  处理中: { text: "处理中", type: "primary" },
  已完成: { text: "已完成", type: "success" },
  已取消: { text: "已取消", type: "info" },
  已拒绝: { text: "已拒绝", type: "danger" },
};

/**
 * 报修类型映射
 */
export const repairTypeMap = {
  1: "水电问题",
  2: "家电故障",
  3: "家具损坏",
  4: "门窗问题",
  5: "其他问题",
};

/**
 * 预约状态映射
 */
export const appointmentStatusMap = {
  0: { text: "待确认", type: "warning" },
  1: { text: "已确认", type: "primary" },
  2: { text: "已取消", type: "info" },
  3: { text: "已完成", type: "success" },
  4: { text: "已爽约", type: "danger" },
};

/**
 * 获取状态信息
 * @param {Object} map 状态映射对象
 * @param {number|string} status 状态值
 */
export function getStatusInfo(map, status) {
  return map[status] || { text: "未知", type: "info" };
}
