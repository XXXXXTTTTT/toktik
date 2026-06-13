package com.toktik.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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
        // 只开放项目实际用到的方法，满足联调同时减少无关方法暴露
        config.addAllowedMethod("GET");
        config.addAllowedMethod("POST");
        config.addAllowedMethod("OPTIONS");
        config.addAllowedMethod("DELETE");
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return new CorsFilter(source);
    }
}
