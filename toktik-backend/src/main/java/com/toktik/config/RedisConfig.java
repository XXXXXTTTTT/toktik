package com.toktik.config;

import com.toktik.common.config.BaseRedisConfig;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * Redis配置类，支撑 Token 黑名单和已看视频 Set 两条高频安全/推荐链路。
 */
@EnableCaching
@Configuration
public class RedisConfig extends BaseRedisConfig {

}
