package com.shiguang.takeout.common;

import lombok.Getter;

/**
 * 业务异常
 *
 * service 层发现业务规则不满足时抛出，
 * 由 GlobalExceptionHandler 统一捕获并转成 Result。
 */
@Getter
public class BusinessException extends RuntimeException {

    /** 业务状态码；为 null 表示走通用业务失败码 */
    private final Integer code;

    public BusinessException(String message) {
        super(message);
        this.code = null;
    }

    public BusinessException(ResultCode resultCode) {
        super(resultCode.getMsg());
        this.code = resultCode.getCode();
    }

    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }
}
