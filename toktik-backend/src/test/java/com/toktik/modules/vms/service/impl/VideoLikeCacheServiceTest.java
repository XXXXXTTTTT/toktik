package com.toktik.modules.vms.service.impl;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VideoLikeCacheServiceTest {

    @Test
    void recordLikeCreatedWritesUserSetAndHotCounterHash() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        SetOperations<String, Object> setOperations = mock(SetOperations.class);
        HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        VideoLikeCacheService service = new VideoLikeCacheService(redisTemplate);

        service.recordLikeCreated(8L, 20L);

        verify(setOperations).add("vms:user:liked:8", "20");
        verify(hashOperations).increment("vms:video:likes_counter", "20", 1L);
    }

    @Test
    void recordLikeRemovedRemovesUserSetMemberAndDecrementsHotCounterHash() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        SetOperations<String, Object> setOperations = mock(SetOperations.class);
        HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        VideoLikeCacheService service = new VideoLikeCacheService(redisTemplate);

        service.recordLikeRemoved(8L, 20L);

        verify(setOperations).remove("vms:user:liked:8", "20");
        verify(hashOperations).increment("vms:video:likes_counter", "20", -1L);
    }

    @Test
    void isLikedReturnsEmptyWhenUserSetMissingSoServiceCanFallbackToMysql() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        when(redisTemplate.hasKey("vms:user:liked:8")).thenReturn(false);
        VideoLikeCacheService service = new VideoLikeCacheService(redisTemplate);

        assertTrue(service.isLiked(8L, 20L).isEmpty());
    }

    @Test
    void isLikedReturnsCachedMembershipWhenUserSetExists() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        SetOperations<String, Object> setOperations = mock(SetOperations.class);
        when(redisTemplate.hasKey("vms:user:liked:8")).thenReturn(true);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(setOperations.isMember("vms:user:liked:8", "20")).thenReturn(true);
        VideoLikeCacheService service = new VideoLikeCacheService(redisTemplate);

        assertEquals(Boolean.TRUE, service.isLiked(8L, 20L).orElse(null));
        assertFalse(service.isLiked(8L, 21L).orElse(false));
    }

    @Test
    void warmUpUserLikesStoresStringMembersForStringRedisSerializer() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        SetOperations<String, Object> setOperations = mock(SetOperations.class);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        VideoLikeCacheService service = new VideoLikeCacheService(redisTemplate);

        service.warmUpUserLikes(8L, java.util.List.of(20L, 21L));

        verify(setOperations).add("vms:user:liked:8", "20", "21");
    }

    @Test
    void getLikedVideoIdsUsesStringMembersForRedisMembershipProbe() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        SetOperations<String, Object> setOperations = mock(SetOperations.class);
        when(redisTemplate.hasKey("vms:user:liked:8")).thenReturn(true);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(setOperations.isMember("vms:user:liked:8", "20")).thenReturn(true);
        VideoLikeCacheService service = new VideoLikeCacheService(redisTemplate);

        assertEquals(Set.of(20L), service.getLikedVideoIds(8L, Set.of(20L, 21L)));
    }

    @Test
    void redisCommandExecutionErrorDoesNotEscapeLikeCacheWritePath() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        SetOperations<String, Object> setOperations = mock(SetOperations.class);
        HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(hashOperations.increment("vms:video:likes_counter", "20", 1L))
                .thenThrow(new RedisSystemException("ERR hash value is not an integer", new RuntimeException("bad hash")));
        VideoLikeCacheService service = new VideoLikeCacheService(redisTemplate);

        service.recordLikeCreated(8L, 20L, 99);

        verify(hashOperations, org.mockito.Mockito.times(2))
                .putIfAbsent("vms:video:likes_counter", "20", "99");
        verify(hashOperations).delete("vms:video:likes_counter", "20");
    }

    @Test
    void pollutedHotCounterFieldIsRebuiltFromMysqlFallbackAndIncrementedAgain() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        SetOperations<String, Object> setOperations = mock(SetOperations.class);
        HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(hashOperations.increment("vms:video:likes_counter", "20", 1L))
                .thenThrow(new RedisSystemException("ERR hash value is not an integer", new RuntimeException("bad hash")))
                .thenReturn(100L);
        VideoLikeCacheService service = new VideoLikeCacheService(redisTemplate);

        service.recordLikeCreated(8L, 20L, 99);

        verify(hashOperations).delete("vms:video:likes_counter", "20");
        verify(hashOperations, org.mockito.Mockito.times(2))
                .putIfAbsent("vms:video:likes_counter", "20", "99");
        verify(hashOperations, org.mockito.Mockito.times(2))
                .increment("vms:video:likes_counter", "20", 1L);
    }

    @Test
    void resolveLikesCountClampsNegativeRedisCounterToZeroForDisplay() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(hashOperations.get("vms:video:likes_counter", "20")).thenReturn("-3");
        VideoLikeCacheService service = new VideoLikeCacheService(redisTemplate);

        assertEquals(0, service.resolveLikesCount(20L, 9));
    }

    @Test
    void isLikedReturnsEmptyWhenRedisCommandFailsSoMysqlCanRepairView() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        when(redisTemplate.hasKey("vms:user:liked:8"))
                .thenThrow(new RedisSystemException("redis command failed", new RuntimeException("boom")));
        VideoLikeCacheService service = new VideoLikeCacheService(redisTemplate);

        Optional<Boolean> liked = service.isLiked(8L, 20L);

        assertTrue(liked.isEmpty());
    }
}
