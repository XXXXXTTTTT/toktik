package com.toktik.common.service.impl;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisServiceImplTest {

    @Test
    void valueWritesNormalizeObjectsToPlainStringsForStringRedisSerializer() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        ValueOperations<String, Object> valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        RedisServiceImpl service = new RedisServiceImpl();
        ReflectionTestUtils.setField(service, "redisTemplate", redisTemplate);

        service.set("plain:number", 123L, 60L);

        verify(valueOperations).set("plain:number", "123", 60L, TimeUnit.SECONDS);
    }

    @Test
    void hashAndSetWritesNormalizeObjectsToPlainStringsForStringRedisSerializer() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
        SetOperations<String, Object> setOperations = mock(SetOperations.class);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        RedisServiceImpl service = new RedisServiceImpl();
        ReflectionTestUtils.setField(service, "redisTemplate", redisTemplate);

        service.hSet("hash:key", "field", 9L);
        service.sAdd("set:key", new Object[]{1L, "2"});

        verify(hashOperations).put("hash:key", "field", "9");
        verify(setOperations).add("set:key", "1", "2");
    }

    @Test
    void mapAndListWritesNormalizeObjectsToPlainStringsForStringRedisSerializer() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
        ListOperations<String, Object> listOperations = mock(ListOperations.class);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(redisTemplate.opsForList()).thenReturn(listOperations);
        RedisServiceImpl service = new RedisServiceImpl();
        ReflectionTestUtils.setField(service, "redisTemplate", redisTemplate);

        service.hSetAll("hash:key", Map.of("field", 9L));
        service.lPushAll("list:key", new Object[]{1L, "2"});

        verify(hashOperations).putAll("hash:key", Map.of("field", "9"));
        verify(listOperations).rightPushAll("list:key", "1", "2");
    }
}
