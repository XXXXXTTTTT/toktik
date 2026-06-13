package com.toktik.security.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 白名单资源路径配置，Swagger、登录注册和静态视频流需要在安全过滤链前被明确放行。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "secure.ignored")
public class IgnoreUrlsConfig {

    // 从配置文件读取，避免把开发文档路径和静态资源路径写死在 SecurityConfig。
    private List<String> urls = new ArrayList<>();

}
