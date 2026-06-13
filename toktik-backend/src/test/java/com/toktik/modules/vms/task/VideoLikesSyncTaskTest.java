package com.toktik.modules.vms.task;

import com.toktik.modules.vms.mapper.VideoLikeMapper;
import com.toktik.modules.vms.mapper.VideoMapper;
import com.toktik.modules.vms.model.Video;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.RedisSystemException;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.Set;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class VideoLikesSyncTaskTest {

    @Test
    void syncTaskRunsEveryTenSeconds() throws Exception {
        Class<?> taskClass = Class.forName("com.toktik.modules.vms.task.VideoLikesSyncTask");

        Method method = taskClass.getDeclaredMethod("syncLikesCount");
        Scheduled scheduled = method.getAnnotation(Scheduled.class);

        assertNotNull(scheduled);
        assertEquals("0/10 * * * * ?", scheduled.cron());
    }

    @Test
    void syncLikesCountUsesMysqlDetailCountAndRefreshesRedisHash() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
        VideoMapper videoMapper = mock(VideoMapper.class);
        VideoLikeMapper videoLikeMapper = mock(VideoLikeMapper.class);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(hashOperations.keys("vms:video:likes_counter")).thenReturn(Set.of("20"));
        Video activeVideo = new Video();
        activeVideo.setId(20L);
        activeVideo.setIsDeleted(0);
        when(videoMapper.selectById(20L)).thenReturn(activeVideo);
        when(videoLikeMapper.selectCount(any())).thenReturn(7L);
        VideoLikesSyncTask task = new VideoLikesSyncTask(redisTemplate, videoMapper, videoLikeMapper);

        task.syncLikesCount();

        ArgumentCaptor<Video> videoCaptor = ArgumentCaptor.forClass(Video.class);
        verify(videoMapper).updateById(videoCaptor.capture());
        assertEquals(20L, videoCaptor.getValue().getId());
        assertEquals(7, videoCaptor.getValue().getLikesCount());
        verify(hashOperations).put("vms:video:likes_counter", "20", "7");
    }

    @Test
    void syncLikesCountFallsBackToVisibleVideosWhenRedisHashIsEmpty() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
        VideoMapper videoMapper = mock(VideoMapper.class);
        VideoLikeMapper videoLikeMapper = mock(VideoLikeMapper.class);
        Video activeVideo = new Video();
        activeVideo.setId(21L);
        activeVideo.setIsDeleted(0);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(hashOperations.keys("vms:video:likes_counter")).thenReturn(Set.of());
        when(videoMapper.selectList(any())).thenReturn(java.util.List.of(activeVideo));
        when(videoMapper.selectById(21L)).thenReturn(activeVideo);
        when(videoLikeMapper.selectCount(any())).thenReturn(3L);
        VideoLikesSyncTask task = new VideoLikesSyncTask(redisTemplate, videoMapper, videoLikeMapper);

        task.syncLikesCount();

        verify(hashOperations).put("vms:video:likes_counter", "21", "3");
    }

    @Test
    void syncLikesCountSkipsThisRoundWhenRedisCommandFailsReadingActiveHash() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
        VideoMapper videoMapper = mock(VideoMapper.class);
        VideoLikeMapper videoLikeMapper = mock(VideoLikeMapper.class);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(hashOperations.keys("vms:video:likes_counter"))
                .thenThrow(new RedisSystemException("redis command failed", new RuntimeException("boom")));
        VideoLikesSyncTask task = new VideoLikesSyncTask(redisTemplate, videoMapper, videoLikeMapper);

        assertDoesNotThrow(task::syncLikesCount);

        verifyNoInteractions(videoMapper, videoLikeMapper);
    }

    @Test
    void syncLikesCountKeepsMysqlPatchWhenRedisHashRefreshFails() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
        VideoMapper videoMapper = mock(VideoMapper.class);
        VideoLikeMapper videoLikeMapper = mock(VideoLikeMapper.class);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(hashOperations.keys("vms:video:likes_counter")).thenReturn(Set.of("20"));
        Video activeVideo = new Video();
        activeVideo.setId(20L);
        activeVideo.setIsDeleted(0);
        when(videoMapper.selectById(20L)).thenReturn(activeVideo);
        when(videoLikeMapper.selectCount(any())).thenReturn(7L);
        doThrow(new RedisSystemException("redis command failed", new RuntimeException("boom")))
                .when(hashOperations).put("vms:video:likes_counter", "20", "7");
        VideoLikesSyncTask task = new VideoLikesSyncTask(redisTemplate, videoMapper, videoLikeMapper);

        assertDoesNotThrow(task::syncLikesCount);

        ArgumentCaptor<Video> videoCaptor = ArgumentCaptor.forClass(Video.class);
        verify(videoMapper).updateById(videoCaptor.capture());
        assertEquals(20L, videoCaptor.getValue().getId());
        assertEquals(7, videoCaptor.getValue().getLikesCount());
    }

    @Test
    void syncLikesCountKeepsTaskAliveWhenDeletedVideoRedisCleanupFails() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
        VideoMapper videoMapper = mock(VideoMapper.class);
        VideoLikeMapper videoLikeMapper = mock(VideoLikeMapper.class);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(hashOperations.keys("vms:video:likes_counter")).thenReturn(Set.of("20"));
        Video deletedVideo = new Video();
        deletedVideo.setId(20L);
        deletedVideo.setIsDeleted(1);
        when(videoMapper.selectById(20L)).thenReturn(deletedVideo);
        doThrow(new RedisSystemException("redis command failed", new RuntimeException("boom")))
                .when(hashOperations).delete("vms:video:likes_counter", "20");
        VideoLikesSyncTask task = new VideoLikesSyncTask(redisTemplate, videoMapper, videoLikeMapper);

        assertDoesNotThrow(task::syncLikesCount);

        verifyNoInteractions(videoLikeMapper);
    }
}
