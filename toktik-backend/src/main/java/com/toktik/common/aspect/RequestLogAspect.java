package com.toktik.common.aspect;

import cn.hutool.json.JSONUtil;
import com.toktik.domain.UserDetailsInfo;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;

/**
 * 统一请求监控切面：记录请求URL、用户、参数、响应结果、接口耗时
 */
@Aspect
@Component
@Order(1)
public class RequestLogAspect {

    private static final Logger LOGGER = LoggerFactory.getLogger(RequestLogAspect.class);

    /** 拦截所有 com.toktik.modules.*.controller.* 下的方法 */
    @Pointcut("execution(public * com.toktik.modules.*.controller.*.*(..))")
    public void controllerLog() {
    }

    @Around("controllerLog()")
    public Object doAround(ProceedingJoinPoint joinPoint) throws Throwable {
        // 耗时从进入 Controller 即开始计算，覆盖参数解析后的真实业务执行成本
        long startTime = System.currentTimeMillis();

        // 请求上下文只读不改，避免日志切面影响业务入参
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        String requestUrl = "";
        String httpMethod = "";
        String queryString = "";
        Long currentUserId = 0L;
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            requestUrl = request.getRequestURL().toString();
            httpMethod = request.getMethod();
            queryString = request.getQueryString();
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserDetailsInfo) {
            // user_id 写进日志，答辩时可以追溯“哪个用户调用了哪个接口”
            UserDetailsInfo userDetailsInfo = (UserDetailsInfo) authentication.getPrincipal();
            currentUserId = userDetailsInfo.getUser().getId();
        }

        // 输入参数落日志，满足验收中“记录每个用户请求具体信息”的可追溯要求
        Object[] args = joinPoint.getArgs();
        String params = "";
        try {
            params = JSONUtil.toJsonStr(args);
        } catch (Exception e) {
            params = args != null ? args.toString() : "";
        }

        LOGGER.info("[请求开始] URL: {} | method: {} | user_id: {} | Params: {} | Body: {}",
                requestUrl, httpMethod, currentUserId, queryString, params);

        Object result;
        try {
            // 切面不吞业务异常，日志记录后仍交给全局异常处理器统一返回 CommonResult
            result = joinPoint.proceed();
        } catch (Throwable throwable) {
            long costTime = System.currentTimeMillis() - startTime;
            LOGGER.info("[请求结束] URL: {} | user_id: {} | 异常: {} | [接口耗时]: {} ms",
                    requestUrl, currentUserId, throwable.getMessage(), costTime);
            throw throwable;
        }

        long costTime = System.currentTimeMillis() - startTime;

        // 出参落日志，前后端联调时能直接对照 CommonResult 的 code/message 统一响应
        String responseStr = "";
        try {
            responseStr = JSONUtil.toJsonStr(result);
        } catch (Exception e) {
            responseStr = result != null ? result.toString() : "null";
        }

        LOGGER.info("[请求结束] URL: {} | user_id: {} | 出参: {} | [接口耗时]: {} ms",
                requestUrl, currentUserId, responseStr, costTime);

        return result;
    }

}
