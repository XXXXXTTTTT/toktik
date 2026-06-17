package com.toktik.common.exception;

import com.toktik.common.api.CommonResult;
import com.toktik.common.api.ResultCode;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    @Test
    void successUsesZeroCodeAndPutsPayloadInMessage() {
        Map<String, String> payload = Map.of("token", "abc");

        CommonResult<Map<String, String>> result = CommonResult.success(payload);

        assertEquals(0, result.getCode());
        assertEquals(payload, result.getMessage());
    }

    @Test
    void apiExceptionKeepsBusinessCodeAndStructuredMessage() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        CommonResult<?> result = handler.handle(new ApiException(ResultCode.FORBIDDEN, "您无权删除他人发布的视频"));

        assertEquals(102, result.getCode());
        assertEquals("权限不足", ((Map<?, ?>) result.getMessage()).get("error"));
        assertEquals("您无权删除他人发布的视频", ((Map<?, ?>) result.getMessage()).get("msg"));
    }

    @Test
    void usernameNotFoundExceptionBecomesLoginFailedBusinessCode() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        CommonResult<?> result = handler.handleUsernameNotFoundException(new UsernameNotFoundException("用户名或密码错误"));

        assertEquals(101, result.getCode());
        assertEquals("登录失败", ((Map<?, ?>) result.getMessage()).get("error"));
        assertEquals("用户名或密码错误", ((Map<?, ?>) result.getMessage()).get("msg"));
    }

    @Test
    void unknownExceptionDoesNotLeakStackTrace() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        CommonResult<?> result = handler.handleUnknownException(new RuntimeException("database password leaked"));

        assertEquals(97, result.getCode());
        assertEquals("系统未知异常", ((Map<?, ?>) result.getMessage()).get("error"));
        assertEquals("服务暂时不可用，请稍后重试", ((Map<?, ?>) result.getMessage()).get("msg"));
    }

    @Test
    void malformedJsonBecomesValidateFailedBusinessCode() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        CommonResult<?> result = handler.handleHttpMessageNotReadableException(
                new HttpMessageNotReadableException("JSON parse error: password leaked"));

        assertEquals(99, result.getCode());
        assertEquals("参数校验失败", ((Map<?, ?>) result.getMessage()).get("error"));
        assertEquals("请求体格式不合法，请检查 JSON 或表单内容", ((Map<?, ?>) result.getMessage()).get("msg"));
    }

    @Test
    void pathTypeMismatchBecomesValidateFailedBusinessCode() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        CommonResult<?> result = handler.handleMethodArgumentTypeMismatchException(
                new MethodArgumentTypeMismatchException("abc", Long.class, "id", null, null));

        assertEquals(99, result.getCode());
        assertEquals("参数校验失败", ((Map<?, ?>) result.getMessage()).get("error"));
        assertEquals("参数 id 类型不合法", ((Map<?, ?>) result.getMessage()).get("msg"));
    }

    @Test
    void missingQueryParameterBecomesValidateFailedBusinessCode() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        CommonResult<?> result = handler.handleMissingServletRequestParameterException(
                new MissingServletRequestParameterException("title", "String"));

        assertEquals(99, result.getCode());
        assertEquals("缺少必要参数：title", ((Map<?, ?>) result.getMessage()).get("msg"));
    }

    @Test
    void missingMultipartPartBecomesValidateFailedBusinessCode() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        CommonResult<?> result = handler.handleMissingServletRequestPartException(
                new MissingServletRequestPartException("file"));

        assertEquals(99, result.getCode());
        assertEquals("缺少必要文件字段：file", ((Map<?, ?>) result.getMessage()).get("msg"));
    }
}
