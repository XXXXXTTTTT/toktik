package com.toktik.common.exception;

import com.toktik.common.api.CommonResult;
import com.toktik.common.api.ResultCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * 全局异常处理
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ResponseBody
    @ExceptionHandler(value = ApiException.class)
    public CommonResult handle(ApiException e) {
        if (e.getErrorCode() != null) {
            // 业务异常保留自定义状态码，删除越权等场景能准确返回 403
            return CommonResult.failed(e.getErrorCode(), e.getMessage());
        }
        return CommonResult.failed(e.getMessage());
    }

    @ResponseBody
    @ExceptionHandler(value = UsernameNotFoundException.class)
    public CommonResult handleUsernameNotFoundException(UsernameNotFoundException e) {
        // 登录失败归入 101，既不泄露账号是否存在，也方便前端精确弹登录错误。
        return CommonResult.failed(ResultCode.LOGIN_FAILED, e.getMessage());
    }

    @ResponseBody
    @ExceptionHandler(value = AuthenticationException.class)
    public CommonResult handleAuthenticationException(AuthenticationException e) {
        return CommonResult.failed(ResultCode.UNAUTHORIZED, e.getMessage());
    }

    @ResponseBody
    @ExceptionHandler(value = AccessDeniedException.class)
    public CommonResult handleAccessDeniedException(AccessDeniedException e) {
        return CommonResult.failed(ResultCode.FORBIDDEN, e.getMessage());
    }

    @ResponseBody
    @ExceptionHandler(value = MaxUploadSizeExceededException.class)
    public CommonResult handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e) {
        // 上传大小错误转成面向用户的视频提示，避免暴露 Servlet 容器原始异常
        return CommonResult.failed(ResultCode.VALIDATE_FAILED, "视频文件不能超过200MB");
    }

    @ResponseBody
    @ExceptionHandler(value = HttpMessageNotReadableException.class)
    public CommonResult handleHttpMessageNotReadableException(HttpMessageNotReadableException e) {
        // JSON 解析错误通常来自联调入参，不把底层解析堆栈或原始内容回显给浏览器
        return CommonResult.failed(ResultCode.VALIDATE_FAILED, "请求体格式不合法，请检查 JSON 或表单内容");
    }

    @ResponseBody
    @ExceptionHandler(value = MethodArgumentNotValidException.class)
    public CommonResult handleValidException(MethodArgumentNotValidException e) {
        BindingResult bindingResult = e.getBindingResult();
        String message = null;
        if (bindingResult.hasErrors()) {
            // 参数校验失败统一压成 CommonResult，前端 toast 可以直接展示 message
            FieldError fieldError = bindingResult.getFieldError();
            if (fieldError != null) {
                message = fieldError.getField()+fieldError.getDefaultMessage();
            }
        }
        return CommonResult.validateFailed(message);
    }

    @ResponseBody
    @ExceptionHandler(value = BindException.class)
    public CommonResult handleValidException(BindException e) {
        BindingResult bindingResult = e.getBindingResult();
        String message = null;
        if (bindingResult.hasErrors()) {
            // Query/Form 参数校验也走同一响应结构，避免前端为不同异常写分支
            FieldError fieldError = bindingResult.getFieldError();
            if (fieldError != null) {
                message = fieldError.getField()+fieldError.getDefaultMessage();
            }
        }
        return CommonResult.validateFailed(message);
    }

    @ResponseBody
    @ExceptionHandler(value = MethodArgumentTypeMismatchException.class)
    public CommonResult handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException e) {
        // 路径变量如 /video/delete/{id} 传入非数字时，归入参数错误而不是落到未知异常
        return CommonResult.failed(ResultCode.VALIDATE_FAILED, "参数 " + e.getName() + " 类型不合法");
    }

    @ResponseBody
    @ExceptionHandler(value = MissingServletRequestParameterException.class)
    public CommonResult handleMissingServletRequestParameterException(MissingServletRequestParameterException e) {
        return CommonResult.failed(ResultCode.VALIDATE_FAILED, "缺少必要参数：" + e.getParameterName());
    }

    @ResponseBody
    @ExceptionHandler(value = MissingServletRequestPartException.class)
    public CommonResult handleMissingServletRequestPartException(MissingServletRequestPartException e) {
        return CommonResult.failed(ResultCode.VALIDATE_FAILED, "缺少必要文件字段：" + e.getRequestPartName());
    }

    @ResponseBody
    @ExceptionHandler(value = HttpRequestMethodNotSupportedException.class)
    public CommonResult handleHttpRequestMethodNotSupportedException(HttpRequestMethodNotSupportedException e) {
        // 请求方法错误属于 HTTP 协议层问题，但仍通过业务码 98 给前端统一展示。
        return CommonResult.failed(ResultCode.HTTP_ERROR, "请求方法不支持");
    }

    @ResponseBody
    @ExceptionHandler(value = Exception.class)
    public CommonResult handleUnknownException(Exception e) {
        // 未知异常只进服务端日志，不把堆栈、SQL、文件路径等内部细节暴露给浏览器。
        LOGGER.error("未处理异常已被全局处理器兜底", e);
        return CommonResult.unknown();
    }
}
