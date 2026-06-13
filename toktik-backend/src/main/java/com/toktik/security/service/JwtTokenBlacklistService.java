package com.toktik.security.service;

import cn.hutool.core.util.StrUtil;
import com.toktik.security.util.JwtTokenUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * JWT Redis 黑名单服务，用于退出登录后主动失效无状态 Token
 */
@Service
public class JwtTokenBlacklistService {

    private static final Logger LOGGER = LoggerFactory.getLogger(JwtTokenBlacklistService.class);

    private static final String BLACKLIST_KEY_PREFIX = "jwt:blacklist:";

    private final RedisTemplate<String, Object> redisTemplate;

    private final JwtTokenUtil jwtTokenUtil;

    @Value("${jwt.tokenHead}")
    private String tokenHead;

    public JwtTokenBlacklistService(RedisTemplate<String, Object> redisTemplate, JwtTokenUtil jwtTokenUtil) {
        this.redisTemplate = redisTemplate;
        this.jwtTokenUtil = jwtTokenUtil;
    }

    public boolean blacklistByAuthorizationHeader(String authorizationHeader) {
        String token = extractRawToken(authorizationHeader);
        if (StrUtil.isBlank(token)) {
            // 非标准认证头不写 Redis，避免脏 Key 影响真实登录凭证判断
            return false;
        }
        long ttlSeconds = jwtTokenUtil.getTokenRemainingSeconds(token);
        if (ttlSeconds <= 0) {
            // 已过期 Token 没有黑名单价值，交给 JWT 自身过期校验处理
            return false;
        }
        try {
            // TTL 对齐 JWT 剩余寿命，既能主动吊销，又不会让 Redis 永久堆积历史 Token
            redisTemplate.opsForValue().set(buildBlacklistKey(token), "logout", ttlSeconds, TimeUnit.SECONDS);
            return true;
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            // Redis 异常不能拖垮退出接口，主链路继续由 JWT 自然过期兜底
            LOGGER.warn("JWT 黑名单写入 Redis 失败: {}", token, e);
            return false;
        }
    }

    public boolean isBlacklisted(String token) {
        if (StrUtil.isBlank(token)) {
            return false;
        }
        try {
            Boolean isBlack = redisTemplate.hasKey(buildBlacklistKey(token));
            return Boolean.TRUE.equals(isBlack);
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            // 鉴权链路避免因缓存短暂不可用放大成全站 500
            LOGGER.warn("JWT 黑名单查询 Redis 失败: {}", token, e);
            return false;
        }
    }

    private String extractRawToken(String authorizationHeader) {
        if (StrUtil.isBlank(authorizationHeader) || StrUtil.isBlank(tokenHead)) {
            return null;
        }
        if (!authorizationHeader.startsWith(tokenHead)) {
            return null;
        }
        return authorizationHeader.substring(tokenHead.length());
    }

    private String buildBlacklistKey(String token) {
        return BLACKLIST_KEY_PREFIX + token;
    }
}
