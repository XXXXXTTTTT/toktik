package com.toktik.security.config;

import com.toktik.security.component.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.builders.WebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.ExpressionUrlAuthorizationConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.channel.ChannelProcessingFilter;
import org.springframework.security.web.access.intercept.FilterSecurityInterceptor;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.CorsFilter;


/**
 * SpringSecurity 5.4.x以上新用法配置
 * 为避免循环依赖，仅用于配置HttpSecurity
 * Created by macro on 2019/11/5.
 */
@Configuration
public class SecurityConfig {

    @Autowired
    private IgnoreUrlsConfig ignoreUrlsConfig;
    @Autowired
    private RestfulAccessDeniedHandler restfulAccessDeniedHandler;
    @Autowired
    private RestAuthenticationEntryPoint restAuthenticationEntryPoint;
    @Autowired
    private JwtAuthenticationTokenFilter jwtAuthenticationTokenFilter;
    @Autowired
    private DynamicSecurityService dynamicSecurityService;
    @Autowired
    private DynamicSecurityFilter dynamicSecurityFilter;
    @Autowired
    private CorsFilter corsFilter;

    @Bean
    WebSecurityCustomizer webSecurityCustomizer() {
        return web -> {
            try {
                configure(web);
            } catch (Exception e) {
                throw new IllegalStateException("配置WebSecurity忽略路径失败", e);
            }
        };
    }

    public void configure(WebSecurity web) throws Exception {
        // 物理绕过：Swagger 和本地视频流不进入 Security Filter，避免文档调试和 Range 播放被 JWT 误伤
        web.ignoring().antMatchers(
                "/swagger-ui/**",
                "/swagger-ui.html",
                "/swagger-resources/**",
                "/v2/api-docs",
                "/v3/api-docs",
                "/webjars/**",
                "/favicon.ico",
                "/error",
                "/uploads/**"
        );
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity httpSecurity) throws Exception {
        ExpressionUrlAuthorizationConfigurer<HttpSecurity>.ExpressionInterceptUrlRegistry registry = httpSecurity
                .authorizeRequests();
        //不需要保护的资源路径允许访问
        for (String url : ignoreUrlsConfig.getUrls()) {
            // 白名单用于登录、注册、推荐流等开放入口，其余业务默认走 JWT
            registry.antMatchers(url).permitAll();
        }
        // 预检请求必须无条件放行，否则浏览器跨域联调会在真正业务请求前被拦截
        registry.antMatchers(HttpMethod.OPTIONS)
                .permitAll();
        // 默认收紧：未显式白名单的接口全部需要认证，降低遗漏接口的安全风险
        registry.and()
                .authorizeRequests()
                .anyRequest()
                .authenticated()
                // 前后端分离使用 JWT，不再依赖 Session；CSRF 对无 Cookie 会话没有收益
                .and()
                .csrf()
                .disable()
                .sessionManagement()
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                // 自定义权限拒绝处理类
                .and()
                .exceptionHandling()
                .accessDeniedHandler(restfulAccessDeniedHandler)
                .authenticationEntryPoint(restAuthenticationEntryPoint)
                // CORS 必须先于 JWT 解析执行，旧 Token 异常也要带跨域头返回给前端。
                .and()
                .addFilterBefore(corsFilter, ChannelProcessingFilter.class)
                // JWT 过滤器放在账号密码过滤器前，先把无状态 Token 还原成 SecurityContext
                .addFilterBefore(jwtAuthenticationTokenFilter, UsernamePasswordAuthenticationFilter.class);
        // 保留动态权限扩展点
        if(dynamicSecurityService!=null){
            registry.and().addFilterBefore(dynamicSecurityFilter, FilterSecurityInterceptor.class);
        }
        return httpSecurity.build();
    }
}
