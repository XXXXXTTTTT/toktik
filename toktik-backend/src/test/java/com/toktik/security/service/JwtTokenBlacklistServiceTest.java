package com.toktik.security.service;

import com.toktik.security.util.JwtTokenUtil;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtTokenBlacklistServiceTest {

    @Test
    void blacklistByAuthorizationHeaderStoresRawTokenWithRemainingTtl() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        ValueOperations<String, Object> valueOperations = mock(ValueOperations.class);
        JwtTokenUtil jwtTokenUtil = mock(JwtTokenUtil.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(jwtTokenUtil.getTokenRemainingSeconds("abc.def.ghi")).thenReturn(120L);
        JwtTokenBlacklistService service = new JwtTokenBlacklistService(redisTemplate, jwtTokenUtil);
        ReflectionTestUtils.setField(service, "tokenHead", "Bearer ");

        boolean stored = service.blacklistByAuthorizationHeader("Bearer abc.def.ghi");

        assertTrue(stored);
        verify(valueOperations).set("jwt:blacklist:abc.def.ghi", "logout", 120L, TimeUnit.SECONDS);
    }

    @Test
    void blacklistByAuthorizationHeaderIgnoresExpiredOrInvalidToken() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        JwtTokenUtil jwtTokenUtil = mock(JwtTokenUtil.class);
        when(jwtTokenUtil.getTokenRemainingSeconds("expired")).thenReturn(0L);
        JwtTokenBlacklistService service = new JwtTokenBlacklistService(redisTemplate, jwtTokenUtil);
        ReflectionTestUtils.setField(service, "tokenHead", "Bearer ");

        boolean stored = service.blacklistByAuthorizationHeader("Bearer expired");

        assertFalse(stored);
        verify(redisTemplate, never()).opsForValue();
    }

    @Test
    void isBlacklistedUsesExactBlacklistKey() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        JwtTokenUtil jwtTokenUtil = mock(JwtTokenUtil.class);
        when(redisTemplate.hasKey("jwt:blacklist:abc.def.ghi")).thenReturn(true);
        JwtTokenBlacklistService service = new JwtTokenBlacklistService(redisTemplate, jwtTokenUtil);

        assertTrue(service.isBlacklisted("abc.def.ghi"));
    }

    @Test
    void blacklistByAuthorizationHeaderFallsBackWhenRedisCommandFails() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        ValueOperations<String, Object> valueOperations = mock(ValueOperations.class);
        JwtTokenUtil jwtTokenUtil = mock(JwtTokenUtil.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(jwtTokenUtil.getTokenRemainingSeconds("abc.def.ghi")).thenReturn(120L);
        doThrow(new RedisSystemException("redis command failed", new RuntimeException("boom")))
                .when(valueOperations).set("jwt:blacklist:abc.def.ghi", "logout", 120L, TimeUnit.SECONDS);
        JwtTokenBlacklistService service = new JwtTokenBlacklistService(redisTemplate, jwtTokenUtil);
        ReflectionTestUtils.setField(service, "tokenHead", "Bearer ");

        assertFalse(service.blacklistByAuthorizationHeader("Bearer abc.def.ghi"));
    }

    @Test
    void isBlacklistedReturnsFalseWhenRedisCommandFails() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        JwtTokenUtil jwtTokenUtil = mock(JwtTokenUtil.class);
        when(redisTemplate.hasKey("jwt:blacklist:abc.def.ghi"))
                .thenThrow(new RedisSystemException("redis command failed", new RuntimeException("boom")));
        JwtTokenBlacklistService service = new JwtTokenBlacklistService(redisTemplate, jwtTokenUtil);

        assertFalse(service.isBlacklisted("abc.def.ghi"));
    }
}
