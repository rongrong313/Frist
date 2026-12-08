package com.shiguang.takeout.common;

import lombok.Getter;

/**
 * 统一响应状态码枚举（全项目通用）
 */
@Getter
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    PARAM_ERROR(400, "参数错误"),
    PASSWORD_ERROR(4001, "账号或密码错误"),
    UNAUTHORIZED(401, "登录已失效，请重新登录");

    private final Integer code;
    private final String msg;

    ResultCode(Integer code, String msg) {
        this.code = code;
        this.msg = msg;
    }
}

