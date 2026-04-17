package com.snowvictor.renthousebackend.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 响应状态码枚举
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@AllArgsConstructor
public enum ResultCode {

    // ==================== 通用错误码 (200-599) ====================

    SUCCESS(200, "操作成功"),
    BAD_REQUEST(400, "参数错误"),
    UNAUTHORIZED(401, "未登录"),
    FORBIDDEN(403, "无权限"),
    NO_PERMISSION(403,"无权限"),
    NOT_FOUND(404, "资源不存在"),
    TOO_MANY_REQUESTS(429, "请求过于频繁"),
    INTERNAL_ERROR(500, "服务器内部错误"),
    PARAM_ERROR(500,"参数错误"),

    // ==================== 用户模块错误码 (1000-1999) ====================

    USER_NAME_EXIST(1001, "用户名已存在"),
    USER_PASSWORD_ERROR(1002, "用户名或密码错误"),
    USER_DISABLED(1003, "账号已被禁用"),
    USER_OLD_PASSWORD_ERROR(1004, "原密码错误"),
    USER_MOBILE_EXIST(1005, "手机号已被注册"),
    USER_CAPTCHA_ERROR(1006, "验证码错误"),
    USER_CAPTCHA_EXPIRED(1007, "验证码已过期"),
    USER_NOT_FOUND(1008, "用户不存在"),
    USER_PASSWORD_NOT_MATCH(1009, "两次密码不一致"),
    USER_LOGIN_LIMIT(1010, "登录失败次数过多"),
    USER_ALREADY_EXISTS(1011, "用户已存在"),

    // ==================== 房源模块错误码 (2000-2999) ====================

    HOUSE_NOT_FOUND(2001, "房源不存在"),
    HOUSE_OFF_SHELF(2002, "房源已下架"),
    HOUSE_RENTED(2003, "房源已租出"),
    HOUSE_NO_PERMISSION(2004, "无权操作此房源"),
    HOUSE_AUDITING(2005, "房源审核中"),
    HOUSE_IMAGE_LIMIT(2006, "房源图片超过限制"),
    HOUSE_INFO_INCOMPLETE(2007, "房源信息不完整"),
    HOUSE_AUDIT_REJECTED(2008, "房源审核不通过"),
    HOUSE_STATUS_ERROR(2009,"房源非发布状态，不可申请"),

    // ==================== 预约模块错误码 (3000-3999) ====================

    APPOINTMENT_NOT_FOUND(3001, "预约不存在"),
    APPOINTMENT_SELF_HOUSE(3002, "不能预约自己的房源"),
    APPOINTMENT_TIME_CONFLICT(3003, "该时段已被预约"),
    APPOINTMENT_TIME_TOO_EARLY(3004, "预约时间不能早于24小时后"),
    APPOINTMENT_PENDING_EXIST(3005, "该房源有待确认预约"),
    APPOINTMENT_CANNOT_CANCEL(3006, "当前状态不可取消"),
    APPOINTMENT_NO_PERMISSION(3007, "无权操作此预约"),
    APPOINTMENT_CANCEL_LIMIT(3008, "看房前2小时内不可取消"),
    APPOINTMENT_STATUS_NOT_ALLOWED(3009, "当前状态不可操作"),

    // ==================== 合同模块错误码 (4000-4999) ====================

    AGREEMENT_NOT_FOUND(4001, "合同不存在"),
    AGREEMENT_ALREADY_SIGNED(4002, "合同已签署"),
    AGREEMENT_NO_PERMISSION(4003, "无权签署此合同"),
    AGREEMENT_LEASE_TOO_SHORT(4004, "租期不能少于最短租期"),
    AGREEMENT_DATE_INVALID(4005, "起租日期不能早于今天"),
    AGREEMENT_HOUSE_RENTED(4006, "该房源已有生效合同"),
    AGREEMENT_DEPOSIT_UNPAID(4007, "押金账单未支付"),
    AGREEMENT_TERMINATED(4008, "合同已解约"),
    AGREEMENT_INVALID(4009, "合同已作废"),
    AGREEMENT_STATUS_ERROR(4010, "当前状态不可操作"),

    // ==================== 账单模块错误码 (5000-5999) ====================

    BILL_NOT_FOUND(5001, "账单不存在"),
    BILL_ALREADY_PAID(5002, "账单已支付"),
    BILL_INVALID(5003, "账单已作废"),
    BILL_AMOUNT_ERROR(5004, "支付金额不正确"),
    BILL_NO_PERMISSION(5005, "无权支付此账单"),
    BILL_PAY_FAILED(5006, "支付失败"),
    BILL_ALREADY_REFUNDED(5007, "押金已退还"),
    BILL_STATUS_ERROR(5008, "账单状态错误"),

    // ========== 通用操作类 ==========
    DB_UPDATE_FAILED(410, "更新失败"),
    DB_INSERT_FAILED(411, "创建失败"),
    DB_DELETE_FAILED(412, "删除失败"),
    PARAM_MISSING(420, "缺少必要参数"),
    PARAM_FORMAT_ERROR(421, "参数格式错误"),
    PARAM_RANGE_ERROR(422, "参数取值超出范围"),

    // ========== 用户扩展 ==========
    USER_STATUS_INVALID(1012, "用户状态非法"),
    USER_STATUS_NO_CHANGE(1013, "用户状态未改变"),
    USER_CANNOT_DISABLE_ADMIN(1014, "禁止禁用管理员账号"),

    // ========== 系统服务类 ==========
    SERVICE_UNAVAILABLE(503, "服务暂不可用"),
    REMOTE_SERVICE_ERROR(504, "外部服务调用失败"),
    SYSTEM_BUSY(505,"系统繁忙"),
    SYSTEM_ERROR(506,"系统错误"),


    // ==================== 报修模块错误码 (6000-6999) ====================

    REPAIR_NOT_FOUND(6001, "报修单不存在"),
    REPAIR_NO_PERMISSION(6002, "无权提交报修"),
    REPAIR_STATUS_ERROR(6003, "当前状态不可操作"),
    REPAIR_IMAGE_LIMIT(6004, "报修图片超过限制"),


    // ==================== AI 模块错误码 (7000-7999) ====================

    AI_QUOTA_EXCEEDED(7001, "今日 AI 额度已用完，请明日再来"),
    AI_RATE_LIMITED(7002, "AI 调用过于频繁，请稍后再试"),
    AI_CONTENT_BLOCKED(7003, "内容不合规，已被拦截");



    /**
     * 状态码
     */
    private final Integer code;

    /**
     * 消息
     */
    private final String message;

    /**
     * 根据code获取枚举
     */
    public static ResultCode getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (ResultCode resultCode : values()) {
            if (resultCode.getCode().equals(code)) {
                return resultCode;
            }
        }
        return null;
    }
}
