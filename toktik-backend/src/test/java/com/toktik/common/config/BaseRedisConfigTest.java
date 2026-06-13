package com.toktik.common.config;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;

class BaseRedisConfigTest {

    @Test
    void redisTemplateUsesPlainStringSerializersForKeysValuesAndHashValues() {
        RedisTemplate<String, Object> template = new BaseRedisConfig()
                .redisTemplate(mock(RedisConnectionFactory.class));

        assertInstanceOf(StringRedisSerializer.class, template.getKeySerializer());
        assertInstanceOf(StringRedisSerializer.class, template.getValueSerializer());
        assertInstanceOf(StringRedisSerializer.class, template.getHashKeySerializer());
        assertInstanceOf(StringRedisSerializer.class, template.getHashValueSerializer());
    }
}
