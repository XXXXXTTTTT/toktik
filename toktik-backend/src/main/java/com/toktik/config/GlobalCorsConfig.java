package com.toktik.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * 全局跨域配置
 */
@Configuration
public class GlobalCorsConfig {

    /**
     * 允许跨域调用的过滤器
     */
    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();
        // 大作业联调常在不同端口启动前后端，开放来源避免浏览器预检阶段卡死
        config.addAllowedOriginPattern("*");
        // 保留凭证能力，后续若从 JWT 扩展到 Cookie 会话不用重写跨域层
        config.setAllowCredentials(true);
        // Authorization 必须放行，否则前端无法携带 Bearer Token
        config.addAllowedHeader("*");
        // 让 CORS 层不参与业务方法判断，真正的权限收口交给 Security 和 Controller。
        config.addAllowedMethod("*");
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsFilter(source);
    }

    @Bean
    public FilterRegistrationBean<CorsFilter> corsFilterRegistration(CorsFilter corsFilter) {
        FilterRegistrationBean<CorsFilter> registration = new FilterRegistrationBean<>(corsFilter);
        // 最高优先级保证跨域头先于 Security 鉴权解析写入，旧 Token 崩溃也不再变成 failed to fetch。
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
