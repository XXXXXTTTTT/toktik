package com.toktik.security.component;

import cn.hutool.json.JSONUtil;
import com.toktik.common.api.CommonResult;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 未登录或登录过期的统一 JSON 出口，前端可稳定识别并跳回账号页。
 */
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException) throws IOException, ServletException {
        // 鉴权失败也补 CORS 头，避免浏览器把真实的 401 信息吞成跨域错误。
        writeCorsHeaders(request, response);
        response.setHeader("Cache-Control","no-cache");
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setStatus(HttpServletResponse.SC_OK);
        // 所有安全失败沿用 CommonResult 结构，前端 api 层只需要处理一种返回格式。
        response.getWriter().println(JSONUtil.toJsonStr(CommonResult.unauthorized(authException.getMessage())));
        response.getWriter().flush();
    }

    private void writeCorsHeaders(HttpServletRequest request, HttpServletResponse response) {
        String origin = request.getHeader("Origin");
        // 带凭证跨域必须回显真实 Origin，不能再用 * 把浏览器推入 failed to fetch。
        response.setHeader("Access-Control-Allow-Origin", origin == null ? "*" : origin);
        response.setHeader("Vary", "Origin");
        response.setHeader("Access-Control-Allow-Credentials", "true");
        response.setHeader("Access-Control-Allow-Headers", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET,POST,OPTIONS,DELETE,PUT,PATCH");
    }
}
