package com.toktik.config;

import com.toktik.modules.user.service.UserService;
import com.toktik.security.component.DynamicSecurityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 安全配置
 */
@Configuration
public class TokTikSecurityConfig {

    @Autowired
    private UserService userService;

    @Bean
    public UserDetailsService userDetailsService() {
        // Spring Security 加载用户时只查新 user 表，彻底脱离旧 ums 管理端模型
        return username -> userService.loadUserByUsername(username);
    }

    @Bean
    public DynamicSecurityService dynamicSecurityService() {
        // 角色资源表已移除，这里返回空权限映射，让身份认证与业务所有权成为主防线
        return ConcurrentHashMap::new;
    }
}
