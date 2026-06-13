package com.toktik.modules.vms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.toktik.modules.vms.model.Video;
import com.toktik.modules.vms.service.VideoTranscodeResult;
import com.toktik.modules.vms.service.VideoTranscodeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class VideoAsyncPublishServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void createSavesTranscodingRecordAndSubmitsBackgroundTaskWithoutSynchronousEncoding() throws Exception {
        File sourceFile = Files.writeString(tempDir.resolve("temp_origin_upload.tmp"), "origin-data").toFile();
        MockMultipartFile uploadFile = new MockMultipartFile("file", "origin.mov", "video/quicktime", "video-data".getBytes());
        VideoTranscodeService transcodeService = new VideoTranscodeService() {
            @Override
            public File saveOriginalFile(MultipartFile file) {
                return sourceFile;
            }

            @Override
            public VideoTranscodeResult transcode(File sourceFile) {
                fail("发布接口不能同步执行视频转码");
                return null;
            }

            @Override
            public VideoTranscodeResult transcode(MultipartFile file) {
                fail("发布接口不能同步执行视频转码");
                return null;
            }
        };
        VideoTranscodeTaskService taskService = mock(VideoTranscodeTaskService.class);
        TestableVideoServiceImpl videoService = new TestableVideoServiceImpl();
        ReflectionTestUtils.setField(videoService, "videoTranscodeService", transcodeService);
        ReflectionTestUtils.setField(videoService, "videoTranscodeTaskService", taskService);

        Video video = videoService.create(uploadFile, "异步视频", 6L);

        assertEquals(100L, video.getId());
        assertEquals(6L, video.getUserId());
        assertEquals("异步视频", video.getTitle());
        assertEquals(0, video.getStatus());
        assertEquals(0, ReflectionTestUtils.getField(video, "isDeleted"));
        assertEquals("/uploads/videos/transcoding.mp4", video.getVideoUrl());
        verify(taskService).submit(eq(video), eq(sourceFile));
    }

    @Test
    void recommendAndUserListQueriesOnlyReturnReadyAndNotDeletedVideos() {
        initVideoTableInfo();
        VideoServiceImpl videoService = new VideoServiceImpl();

        QueryWrapper<Video> recommendWrapper = videoService.buildRecommendVideoWrapper(List.of(1L, 2L));
        QueryWrapper<Video> userListWrapper = videoService.buildUserVideosWrapper(6L);

        assertTrue(recommendWrapper.getSqlSegment().contains("status"));
        assertTrue(userListWrapper.getSqlSegment().contains("status"));
        assertTrue(recommendWrapper.getSqlSegment().contains("is_deleted"));
        assertTrue(userListWrapper.getSqlSegment().contains("is_deleted"));
        assertTrue(recommendWrapper.getParamNameValuePairs().containsValue(1));
        assertTrue(userListWrapper.getParamNameValuePairs().containsValue(1));
        assertTrue(recommendWrapper.getParamNameValuePairs().containsValue(0));
        assertTrue(userListWrapper.getParamNameValuePairs().containsValue(0));
    }

    private void initVideoTableInfo() {
        if (TableInfoHelper.getTableInfo(Video.class) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant builderAssistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(builderAssistant, Video.class);
    }

    private static class TestableVideoServiceImpl extends VideoServiceImpl {

        @Override
        public boolean save(Video entity) {
            entity.setId(100L);
            return true;
        }
    }
}
