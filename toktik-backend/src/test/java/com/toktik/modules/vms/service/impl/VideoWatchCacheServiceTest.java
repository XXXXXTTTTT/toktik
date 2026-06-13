package com.toktik.modules.vms.service.impl;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;

import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VideoWatchCacheServiceTest {

    @Test
    void recordWatchedVideoStoresVideoIdInUserSetWithSevenDayTtl() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        SetOperations<String, Object> setOperations = mock(SetOperations.class);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        VideoWatchCacheService service = new VideoWatchCacheService(redisTemplate);

        service.recordWatchedVideo(8L, 2L);

        verify(setOperations).add("vms:user:watched:8", "2");
        verify(redisTemplate).expire("vms:user:watched:8", 7L, TimeUnit.DAYS);
    }

    @Test
    void getWatchedVideoIdsConvertsRedisSetMembersToLongIds() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        SetOperations<String, Object> setOperations = mock(SetOperations.class);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(setOperations.members("vms:user:watched:8")).thenReturn(Set.of(1L, "2", 3));
        VideoWatchCacheService service = new VideoWatchCacheService(redisTemplate);

        List<Long> ids = service.getWatchedVideoIds(8L);

        assertEquals(Set.of(1L, 2L, 3L), Set.copyOf(ids));
    }

    @Test
    void warmUpWatchedVideoIdsStoresStringMembersForStringRedisSerializer() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        SetOperations<String, Object> setOperations = mock(SetOperations.class);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        VideoWatchCacheService service = new VideoWatchCacheService(redisTemplate);

        service.warmUpWatchedVideoIds(8L, List.of(2L, 3L));

        verify(setOperations).add("vms:user:watched:8", "2", "3");
        verify(redisTemplate).expire("vms:user:watched:8", 7L, TimeUnit.DAYS);
    }

    @Test
    void evictVideoFromUsersRemovesStringMemberForStringRedisSerializer() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        SetOperations<String, Object> setOperations = mock(SetOperations.class);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        VideoWatchCacheService service = new VideoWatchCacheService(redisTemplate);

        service.evictVideoFromUsers(List.of(8L), 2L);

        verify(setOperations).remove("vms:user:watched:8", "2");
    }
}
