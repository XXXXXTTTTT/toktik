package com.toktik.common.api;

/**
 * 枚举了一些常用API操作码
 */
public enum ResultCode implements IErrorCode {
    SUCCESS(0, "操作成功"),
    UNKNOWN(97, "系统未知异常"),
    HTTP_ERROR(98, "HTTP请求异常"),
    VALIDATE_FAILED(99, "参数校验失败"),
    LOGIN_FAILED(101, "登录失败"),
    FORBIDDEN(102, "权限不足"),
    UNAUTHORIZED(105, "Token无效或已失效"),
    FAILED(301, "业务处理失败");
    private long code;
    private String message;

    private ResultCode(long code, String message) {
        this.code = code;
        this.message = message;
    }

    public long getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
