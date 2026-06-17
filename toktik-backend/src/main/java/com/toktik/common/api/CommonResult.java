package com.toktik.common.api;

/**
 * 通用返回对象
 */
public class CommonResult<T> {
    private long code;
    private Object message;

    protected CommonResult() {
    }

    protected CommonResult(long code, Object message) {
        this.code = code;
        this.message = message;
    }

    /**
     * 成功返回结果
     *
     * @param data 获取的数据
     */
    public static <T> CommonResult<T> success(T data) {
        // 对齐成熟项目响应规范：code=0 表示成功，message 直接承载业务载荷。
        return new CommonResult<T>(ResultCode.SUCCESS.getCode(), data);
    }

    /**
     * 成功返回结果
     *
     * @param data 获取的数据
     * @param  message 提示信息
     */
    public static <T> CommonResult<T> success(T data, String message) {
        return new CommonResult<T>(ResultCode.SUCCESS.getCode(), message);
    }

    /**
     * 失败返回结果
     * @param errorCode 错误码
     */
    public static <T> CommonResult<T> failed(IErrorCode errorCode) {
        return failed(errorCode, errorCode.getMessage());
    }

    /**
     * 失败返回结果
     * @param errorCode 错误码
     * @param message 错误信息
     */
    public static <T> CommonResult<T> failed(IErrorCode errorCode,String message) {
        // 失败 message 统一包含 error/msg，答辩和前端都能快速定位错误类型与原因。
        return new CommonResult<T>(errorCode.getCode(), errorPayload(errorCode.getMessage(), message));
    }

    /**
     * 失败返回结果
     * @param message 提示信息
     */
    public static <T> CommonResult<T> failed(String message) {
        return failed(ResultCode.FAILED, message);
    }

    /**
     * 失败返回结果
     */
    public static <T> CommonResult<T> failed() {
        return failed(ResultCode.FAILED);
    }

    /**
     * 参数验证失败返回结果
     */
    public static <T> CommonResult<T> validateFailed() {
        return failed(ResultCode.VALIDATE_FAILED);
    }

    /**
     * 参数验证失败返回结果
     * @param message 提示信息
     */
    public static <T> CommonResult<T> validateFailed(String message) {
        return failed(ResultCode.VALIDATE_FAILED, message);
    }

    /**
     * 未登录返回结果
     */
    public static <T> CommonResult<T> unauthorized(T data) {
        // Token 错误统一用业务码 105，HTTP 仍保持可达，前端只按 code 做鉴权态切换。
        String msg = data instanceof String ? (String) data : ResultCode.UNAUTHORIZED.getMessage();
        return failed(ResultCode.UNAUTHORIZED, msg);
    }

    /**
     * 未授权返回结果
     */
    public static <T> CommonResult<T> forbidden(T data) {
        String msg = data instanceof String ? (String) data : ResultCode.FORBIDDEN.getMessage();
        return failed(ResultCode.FORBIDDEN, msg);
    }

    public static <T> CommonResult<T> unknown() {
        return failed(ResultCode.UNKNOWN, "服务暂时不可用，请稍后重试");
    }

    private static java.util.Map<String, String> errorPayload(String error, String msg) {
        java.util.Map<String, String> payload = new java.util.LinkedHashMap<>();
        payload.put("error", error);
        payload.put("msg", msg);
        return payload;
    }

    public long getCode() {
        return code;
    }

    public void setCode(long code) {
        this.code = code;
    }

    public Object getMessage() {
        return message;
    }

    public void setMessage(Object message) {
        this.message = message;
    }
}
