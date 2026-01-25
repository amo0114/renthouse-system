import dayjs from "dayjs";

/**
 * 格式化金额
 */
export function formatPrice(price, unit = "元/月") {
  if (price === null || price === undefined) return "--";
  return `¥${Number(price).toLocaleString()}${unit}`;
}

/**
 * 格式化日期
 */
export function formatDate(date, format = "YYYY-MM-DD") {
  if (!date) return "--";
  return dayjs(date).format(format);
}

/**
 * 格式化日期时间
 */
export function formatDateTime(date) {
  return formatDate(date, "YYYY-MM-DD HH:mm");
}

/**
 * 格式化面积
 */
export function formatArea(area) {
  if (!area) return "--";
  return `${area}㎡`;
}

/**
 * 格式化手机号 (隐藏中间4位)
 */
export function formatPhone(phone) {
  if (!phone || phone.length !== 11) return phone;
  return phone.replace(/(\d{3})\d{4}(\d{4})/, "$1****$2");
}
