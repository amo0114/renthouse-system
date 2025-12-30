package com.snowvictor.renthousebackend.common.exception;

import com.snowvictor.renthousebackend.common.enums.ResultCode;
import lombok.Getter;

/**
 * <p>
 * 业务异常
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
public class BusinessException extends RuntimeException {

    private final Integer code;

    /**
     * 使用 ResultCode 枚举构造
     */
    public BusinessException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
    }

    /**
     * 使用 ResultCode 枚举 + 自定义消息
     */
    public BusinessException(ResultCode resultCode, String message) {
        super(message);
        this.code = resultCode.getCode();
    }

    /**
     * 使用自定义消息（默认500）
     */
    public BusinessException(String message) {
        super(message);
        this.code = ResultCode.INTERNAL_ERROR.getCode();
    }

    /**
     * 使用自定义状态码和消息
     */
    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * 使用自定义消息和原因
     */
    public BusinessException(String message, Throwable cause) {
        super(message, cause);
        this.code = ResultCode.INTERNAL_ERROR.getCode();
    }
}

