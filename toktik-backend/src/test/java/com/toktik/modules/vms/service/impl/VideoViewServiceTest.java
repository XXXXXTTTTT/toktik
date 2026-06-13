package com.toktik.modules.vms.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.toktik.modules.user.mapper.UserMapper;
import com.toktik.modules.user.model.User;
import com.toktik.common.exception.ApiException;
import com.toktik.modules.vms.dto.VideoView;
import com.toktik.modules.vms.model.Video;
import com.toktik.modules.vms.model.VideoHistory;
import com.toktik.modules.vms.model.VideoLike;
import com.toktik.modules.vms.service.VideoHistoryService;
import com.toktik.modules.vms.service.VideoLikeService;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class VideoViewServiceTest {

    @Test
    void buildVideoViewsIncludesAuthorLikedAndOwnershipFields() {
        Video video = readyVideo(10L, 6L, "真实联调视频", "/uploads/videos/real.mp4", 12);
        User owner = user(6L, "owner_name", "创作者", "/avatars/avatar-1.png");
        UserMapper userMapper = mock(UserMapper.class);
        VideoLikeService videoLikeService = mock(VideoLikeService.class);
        when(userMapper.selectBatchIds(any(Collection.class))).thenReturn(List.of(owner));
        when(videoLikeService.list(any(Wrapper.class))).thenReturn(List.of(like(8L, 10L)));
        TestableVideoServiceImpl videoService = new TestableVideoServiceImpl();
        ReflectionTestUtils.setField(videoService, "userMapper", userMapper);
        ReflectionTestUtils.setField(videoService, "videoLikeService", videoLikeService);

        List<VideoView> views = videoService.buildVideoViews(List.of(video), 8L);

        assertEquals(1, views.size());
        VideoView view = views.get(0);
        assertEquals(10L, view.getId());
        assertEquals(6L, view.getUserId());
        assertEquals("真实联调视频", view.getTitle());
        assertEquals("/uploads/videos/real.mp4", view.getVideoUrl());
        assertEquals(12, view.getLikesCount());
        assertEquals("创作者", view.getUsername());
        assertEquals("/avatars/avatar-1.png", view.getAvatar());
        assertTrue(view.getLiked());
        assertFalse(view.getOwnedByMe());
    }

    @Test
    void buildVideoViewsMarksOwnerWhenViewerPublishedVideo() {
        Video video = readyVideo(11L, 8L, "我的视频", "/uploads/videos/mine.mp4", 1);
        User owner = user(8L, "me", null, null);
        UserMapper userMapper = mock(UserMapper.class);
        VideoLikeService videoLikeService = mock(VideoLikeService.class);
        when(userMapper.selectBatchIds(any(Collection.class))).thenReturn(List.of(owner));
        when(videoLikeService.list(any(Wrapper.class))).thenReturn(List.of());
        TestableVideoServiceImpl videoService = new TestableVideoServiceImpl();
        ReflectionTestUtils.setField(videoService, "userMapper", userMapper);
        ReflectionTestUtils.setField(videoService, "videoLikeService", videoLikeService);

        VideoView view = videoService.buildVideoViews(List.of(video), 8L).get(0);

        assertEquals("me", view.getUsername());
        assertFalse(view.getLiked());
        assertTrue(view.getOwnedByMe());
    }

    @Test
    void buildVideoViewsHidesVideosOwnedBySoftDeletedUsers() {
        Video video = readyVideo(13L, 9L, "软删用户的视频", "/uploads/videos/deleted-user.mp4", 1);
        User owner = user(9L, "deleted_user", "已注销用户", "/avatars/avatar-1.png");
        owner.setIsDeleted(1);
        UserMapper userMapper = mock(UserMapper.class);
        VideoLikeService videoLikeService = mock(VideoLikeService.class);
        when(userMapper.selectBatchIds(any(Collection.class))).thenReturn(List.of(owner));
        TestableVideoServiceImpl videoService = new TestableVideoServiceImpl();
        ReflectionTestUtils.setField(videoService, "userMapper", userMapper);
        ReflectionTestUtils.setField(videoService, "videoLikeService", videoLikeService);

        List<VideoView> views = videoService.buildVideoViews(List.of(video), 8L);

        assertTrue(views.isEmpty());
    }


    @Test
    void recommendFetchDoesNotRecordAllReturnedVideosAsWatched() {
        VideoHistoryService videoHistoryService = mock(VideoHistoryService.class);
        VideoWatchCacheService videoWatchCacheService = mock(VideoWatchCacheService.class);
        when(videoWatchCacheService.getWatchedVideoIds(8L)).thenReturn(List.of());
        when(videoHistoryService.list(any(Wrapper.class))).thenReturn(List.of(history(8L, 1L)));
        TestableVideoServiceImpl videoService = new TestableVideoServiceImpl();
        videoService.returnedVideos = List.of(readyVideo(2L, 6L, "未看视频", "/uploads/videos/2.mp4", 3));
        ReflectionTestUtils.setField(videoService, "videoHistoryService", videoHistoryService);
        ReflectionTestUtils.setField(videoService, "videoWatchCacheService", videoWatchCacheService);

        List<Video> videos = videoService.recommend(8L);

        assertEquals(1, videos.size());
        assertEquals(2L, videos.get(0).getId());
        verify(videoHistoryService, never()).save(any(VideoHistory.class));
        verify(videoWatchCacheService).warmUpWatchedVideoIds(8L, List.of(1L));
    }

    @Test
    void recommendUsesRedisWatchedSetBeforeQueryingDatabaseHistory() {
        VideoHistoryService videoHistoryService = mock(VideoHistoryService.class);
        VideoWatchCacheService videoWatchCacheService = mock(VideoWatchCacheService.class);
        when(videoWatchCacheService.getWatchedVideoIds(8L)).thenReturn(List.of(1L, 2L));
        TestableVideoServiceImpl videoService = new TestableVideoServiceImpl();
        videoService.returnedVideos = List.of(readyVideo(3L, 6L, "Redis去重后的视频", "/uploads/videos/3.mp4", 3));
        ReflectionTestUtils.setField(videoService, "videoHistoryService", videoHistoryService);
        ReflectionTestUtils.setField(videoService, "videoWatchCacheService", videoWatchCacheService);

        List<Video> videos = videoService.recommend(8L);

        assertEquals(1, videos.size());
        assertEquals(Set.of(1L, 2L), Set.copyOf(videoService.lastWatchedVideoIds));
        verify(videoHistoryService, never()).list(any(Wrapper.class));
    }

    @Test
    void recordViewCreatesHistoryForLoggedInUserAndExistingVideo() {
        VideoHistoryService videoHistoryService = mock(VideoHistoryService.class);
        VideoWatchCacheService videoWatchCacheService = mock(VideoWatchCacheService.class);
        TestableVideoServiceImpl videoService = new TestableVideoServiceImpl();
        videoService.videoById = readyVideo(2L, 6L, "存在的视频", "/uploads/videos/2.mp4", 3);
        ReflectionTestUtils.setField(videoService, "videoHistoryService", videoHistoryService);
        ReflectionTestUtils.setField(videoService, "videoWatchCacheService", videoWatchCacheService);

        videoService.recordView(8L, 2L);

        verify(videoHistoryService).save(argThat(history ->
                history.getUserId().equals(8L)
                        && history.getVideoId().equals(2L)
                        && history.getCreateTime() != null));
        verify(videoWatchCacheService).recordWatchedVideo(8L, 2L);
    }

    @Test
    void createViewReturnsFrontendReadyUploadRecord() {
        Video video = readyVideo(100L, 8L, "上传中的视频", "/uploads/videos/transcoding.mp4", 0);
        UserMapper userMapper = mock(UserMapper.class);
        VideoLikeService videoLikeService = mock(VideoLikeService.class);
        when(userMapper.selectBatchIds(any(Collection.class))).thenReturn(List.of(user(8L, "me", "我", "/avatars/avatar-me.png")));
        when(videoLikeService.list(any(Wrapper.class))).thenReturn(List.of());
        TestableVideoServiceImpl videoService = new TestableVideoServiceImpl();
        videoService.createdVideo = video;
        ReflectionTestUtils.setField(videoService, "userMapper", userMapper);
        ReflectionTestUtils.setField(videoService, "videoLikeService", videoLikeService);

        VideoView view = videoService.createView(null, "上传中的视频", 8L);

        assertEquals(100L, view.getId());
        assertEquals("我", view.getUsername());
        assertEquals("/uploads/videos/transcoding.mp4", view.getVideoUrl());
        assertTrue(view.getOwnedByMe());
        assertFalse(view.getLiked());
    }

    @Test
    void softDeletedVideoCannotBeLikedOrDeletedAgain() {
        Video deletedVideo = readyVideo(12L, 8L, "已删除视频", "/uploads/videos/deleted.mp4", 0);
        deletedVideo.setIsDeleted(1);
        VideoLikeService videoLikeService = mock(VideoLikeService.class);
        VideoHistoryService videoHistoryService = mock(VideoHistoryService.class);
        TestableVideoServiceImpl videoService = new TestableVideoServiceImpl();
        videoService.videoById = deletedVideo;
        ReflectionTestUtils.setField(videoService, "videoLikeService", videoLikeService);
        ReflectionTestUtils.setField(videoService, "videoHistoryService", videoHistoryService);

        assertThrows(ApiException.class, () -> videoService.toggleLike(8L, 12L));
        assertThrows(ApiException.class, () -> videoService.delete(12L, 8L));

        verify(videoLikeService, never()).save(any(VideoLike.class));
        verify(videoHistoryService, never()).remove(any(Wrapper.class));
    }

    @Test
    void toggleLikeDoesNotUpdateVideoMainCounterSynchronously() {
        Video video = readyVideo(20L, 6L, "爆款视频", "/uploads/videos/hot.mp4", 99);
        VideoLikeService videoLikeService = mock(VideoLikeService.class);
        VideoLikeCacheService videoLikeCacheService = mock(VideoLikeCacheService.class);
        TestableVideoServiceImpl videoService = new TestableVideoServiceImpl();
        videoService.videoById = video;
        ReflectionTestUtils.setField(videoService, "videoLikeService", videoLikeService);
        ReflectionTestUtils.setField(videoService, "videoLikeCacheService", videoLikeCacheService);

        String message = videoService.toggleLike(8L, 20L);

        assertEquals("点赞成功", message);
        verify(videoLikeService).save(any(VideoLike.class));
        verify(videoLikeCacheService).recordLikeCreated(8L, 20L, 99);
        assertFalse(videoService.updateByIdCalled);
        assertEquals(99, video.getLikesCount());
    }

    @Test
    void duplicateLikeOnlyRefreshesUserSetAndDoesNotIncrementHotCounter() {
        Video video = readyVideo(21L, 6L, "重复点赞视频", "/uploads/videos/hot-2.mp4", 99);
        VideoLikeService videoLikeService = mock(VideoLikeService.class);
        VideoLikeCacheService videoLikeCacheService = mock(VideoLikeCacheService.class);
        doThrow(new DuplicateKeyException("uk_user_video"))
                .when(videoLikeService).save(any(VideoLike.class));
        TestableVideoServiceImpl videoService = new TestableVideoServiceImpl();
        videoService.videoById = video;
        ReflectionTestUtils.setField(videoService, "videoLikeService", videoLikeService);
        ReflectionTestUtils.setField(videoService, "videoLikeCacheService", videoLikeCacheService);

        String message = videoService.toggleLike(8L, 21L);

        assertEquals("点赞成功", message);
        verify(videoLikeCacheService).recordLikedStateOnly(8L, 21L);
        verify(videoLikeCacheService, never()).recordLikeCreated(any(), any(), any());
        assertFalse(videoService.updateByIdCalled);
    }

    @Test
    void toggleLikeViewReturnsInstantRedisCounterInsteadOfStaleMysqlCounter() {
        Video video = readyVideo(20L, 6L, "即时计数视频", "/uploads/videos/hot.mp4", 99);
        User owner = user(6L, "owner_name", "创作者", "/avatars/avatar-1.png");
        UserMapper userMapper = mock(UserMapper.class);
        VideoLikeService videoLikeService = mock(VideoLikeService.class);
        VideoLikeCacheService videoLikeCacheService = mock(VideoLikeCacheService.class);
        when(userMapper.selectBatchIds(any(Collection.class))).thenReturn(List.of(owner));
        when(videoLikeCacheService.hasUserLikeCache(8L)).thenReturn(true);
        when(videoLikeCacheService.getLikedVideoIds(eq(8L), any(Collection.class))).thenReturn(Set.of(20L));
        when(videoLikeCacheService.resolveLikesCount(20L, 99)).thenReturn(100);
        TestableVideoServiceImpl videoService = new TestableVideoServiceImpl();
        videoService.videoById = video;
        ReflectionTestUtils.setField(videoService, "userMapper", userMapper);
        ReflectionTestUtils.setField(videoService, "videoLikeService", videoLikeService);
        ReflectionTestUtils.setField(videoService, "videoLikeCacheService", videoLikeCacheService);

        VideoView view = videoService.toggleLikeView(8L, 20L);

        assertEquals(100, view.getLikesCount());
        assertTrue(view.getLiked());
        verify(videoLikeCacheService).recordLikeCreated(8L, 20L, 99);
    }

    private static Video readyVideo(Long id, Long userId, String title, String videoUrl, Integer likesCount) {
        Video video = new Video();
        video.setId(id);
        video.setUserId(userId);
        video.setTitle(title);
        video.setVideoUrl(videoUrl);
        video.setCoverUrl(null);
        video.setLikesCount(likesCount);
        video.setStatus(1);
        video.setCreateTime(new Date());
        video.setIsDeleted(0);
        return video;
    }

    private static User user(Long id, String username, String nickname, String avatar) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setNickname(nickname);
        user.setAvatar(avatar);
        return user;
    }

    private static VideoLike like(Long userId, Long videoId) {
        VideoLike like = new VideoLike();
        like.setUserId(userId);
        like.setVideoId(videoId);
        return like;
    }

    private static VideoHistory history(Long userId, Long videoId) {
        VideoHistory history = new VideoHistory();
        history.setUserId(userId);
        history.setVideoId(videoId);
        history.setCreateTime(new Date());
        return history;
    }

    private static class TestableVideoServiceImpl extends VideoServiceImpl {
        private List<Video> returnedVideos = List.of();
        private Video videoById;
        private Video createdVideo;
        private List<Long> lastWatchedVideoIds = List.of();
        private boolean updateByIdCalled;

        @Override
        public Video create(org.springframework.web.multipart.MultipartFile file, String title, Long userId) {
            return createdVideo;
        }

        @Override
        public List<Video> list(Wrapper<Video> queryWrapper) {
            return returnedVideos;
        }

        @Override
        QueryWrapper<Video> buildRecommendVideoWrapper(List<Long> watchedVideoIds) {
            lastWatchedVideoIds = watchedVideoIds;
            return super.buildRecommendVideoWrapper(watchedVideoIds);
        }

        @Override
        public Video getById(java.io.Serializable id) {
            return videoById;
        }

        @Override
        public boolean save(Video entity) {
            entity.setId(100L);
            return true;
        }

        @Override
        public boolean updateById(Video entity) {
            updateByIdCalled = true;
            return true;
        }
    }
}
