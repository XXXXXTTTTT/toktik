package com.toktik.security.component;

import cn.hutool.json.JSONUtil;
import com.toktik.common.api.CommonResult;
import com.toktik.common.api.ResultCode;
import com.toktik.security.service.JwtTokenBlacklistService;
import com.toktik.security.util.JwtTokenUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * JWT登录授权过滤器
 * Created by macro on 2018/4/26.
 */
public class JwtAuthenticationTokenFilter extends OncePerRequestFilter {
    private static final Logger LOGGER = LoggerFactory.getLogger(JwtAuthenticationTokenFilter.class);
    @Autowired
    private UserDetailsService userDetailsService;
    @Autowired
    private JwtTokenUtil jwtTokenUtil;
    @Autowired
    private JwtTokenBlacklistService jwtTokenBlacklistService;
    @Value("${jwt.tokenHeader}")
    private String tokenHeader;
    @Value("${jwt.tokenHead}")
    private String tokenHead;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String authHeader = request.getHeader(this.tokenHeader);
        if (authHeader != null && authHeader.startsWith(this.tokenHead)) {
            // 安全防线：只信任标准 Bearer Token，避免非约定头部绕进鉴权解析链路
            String authToken = authHeader.substring(this.tokenHead.length());
            // Redis 黑名单前置探测：退出/注销后的旧 Token 先被拦下，不再进入用户名解析
            if (jwtTokenBlacklistService.isBlacklisted(authToken)) {
                writeUnauthorizedTokenResponse(request, response, "凭证已失效，请重新登录");
                return;
            }

            try {
                // 通过签名解析用户名，后续再与数据库用户信息做二次一致性校验
                String username = jwtTokenUtil.getUserNameFromToken(authToken);
                LOGGER.info("checking username:{}", username);
                if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                    UserDetails userDetails = this.userDetailsService.loadUserByUsername(username);
                    if (jwtTokenUtil.validateToken(authToken, userDetails)) {
                        // 核心上下文：后续 Controller 统一从这里取真实 UID，杜绝前端伪造 userId
                        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        LOGGER.info("authenticated user:{}", username);
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                }
            } catch (UsernameNotFoundException ex) {
                // 旧 Token 中的用户已不存在时，必须在过滤器层熔断；ControllerAdvice 接不到这里的异常。
                LOGGER.warn("JWT 对应用户不存在，已拦截旧凭证: {}", ex.getMessage());
                SecurityContextHolder.clearContext();
                writeUnauthorizedTokenResponse(request, response, "用户凭证已失效，请重新登录");
                return;
            } catch (AuthenticationException ex) {
                // 认证异常统一转成业务码，避免 Spring Security 前置链路把错误抛成浏览器跨域黑洞。
                LOGGER.warn("JWT 认证失败，已拦截请求: {}", ex.getMessage());
                SecurityContextHolder.clearContext();
                writeUnauthorizedTokenResponse(request, response, "用户凭证已失效，请重新登录");
                return;
            } catch (RuntimeException ex) {
                // Token 解析/校验链路出现非预期运行时错误时，也按登录态失效处理，保护接口可观测输出。
                LOGGER.warn("JWT 过滤器处理异常，已返回统一鉴权错误", ex);
                SecurityContextHolder.clearContext();
                writeUnauthorizedTokenResponse(request, response, "用户凭证已失效，请重新登录");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private void writeUnauthorizedTokenResponse(HttpServletRequest request,
                                                HttpServletResponse response,
                                                String message) throws IOException {
        // 跨域补偿防线：即使异常发生在 Security 过滤链前段，浏览器也能拿到真实业务错误码。
        writeCorsHeaders(request, response);
        response.setHeader("Cache-Control", "no-cache");
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().println(JSONUtil.toJsonStr(CommonResult.failed(ResultCode.UNAUTHORIZED, message)));
        response.getWriter().flush();
    }

    private void writeCorsHeaders(HttpServletRequest request, HttpServletResponse response) {
        String origin = request.getHeader("Origin");
        // 带凭证跨域不能稳定依赖 *，这里回显真实 Origin，前端才能看到结构化鉴权失败原因。
        response.setHeader("Access-Control-Allow-Origin", origin == null ? "*" : origin);
        response.setHeader("Vary", "Origin");
        response.setHeader("Access-Control-Allow-Credentials", "true");
        response.setHeader("Access-Control-Allow-Headers", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET,POST,OPTIONS,DELETE,PUT,PATCH");
    }
}
