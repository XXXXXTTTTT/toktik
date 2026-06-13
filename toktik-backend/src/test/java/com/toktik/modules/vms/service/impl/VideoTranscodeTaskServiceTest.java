package com.toktik.modules.vms.service.impl;

import com.toktik.common.exception.ApiException;
import com.toktik.modules.vms.mapper.VideoMapper;
import com.toktik.modules.vms.model.Video;
import com.toktik.modules.vms.service.VideoTranscodeResult;
import com.toktik.modules.vms.service.VideoTranscodeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VideoTranscodeTaskServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void submitUpdatesVideoToReadyAfterAsyncTranscodeSuccess() throws Exception {
        File sourceFile = Files.writeString(tempDir.resolve("temp_origin_success.tmp"), "origin-data").toFile();
        File targetFile = Files.writeString(tempDir.resolve("compressed_success.mp4"), "compressed-data").toFile();
        File coverFile = Files.writeString(tempDir.resolve("cover_success.jpg"), "cover-data").toFile();
        VideoMapper videoMapper = mock(VideoMapper.class);
        VideoTranscodeService transcodeService = new FakeVideoTranscodeService(new VideoTranscodeResult("/uploads/videos/compressed_success.mp4", targetFile, "/uploads/covers/cover_success.jpg", coverFile), null);
        Executor directExecutor = Runnable::run;
        VideoTranscodeTaskService taskService = new VideoTranscodeTaskService(transcodeService, videoMapper, directExecutor);
        Video video = new Video();
        video.setId(9L);
        video.setIsDeleted(0);
        when(videoMapper.selectById(9L)).thenReturn(video);
        when(videoMapper.updateById(any(Video.class))).thenReturn(1);

        taskService.submit(video, sourceFile);

        ArgumentCaptor<Video> videoCaptor = ArgumentCaptor.forClass(Video.class);
        verify(videoMapper).updateById(videoCaptor.capture());
        Video updatedVideo = videoCaptor.getValue();
        assertEquals(9L, updatedVideo.getId());
        assertEquals("/uploads/videos/compressed_success.mp4", updatedVideo.getVideoUrl());
        assertEquals("/uploads/covers/cover_success.jpg", updatedVideo.getCoverUrl());
        assertEquals(1, updatedVideo.getStatus());
        assertTrue(targetFile.exists());
        assertTrue(coverFile.exists());
    }

    @Test
    void submitDeletesTranscodedFileWhenVideoWasDeletedBeforeAsyncResultUpdatesDatabase() throws Exception {
        File sourceFile = Files.writeString(tempDir.resolve("temp_origin_deleted.tmp"), "origin-data").toFile();
        File targetFile = Files.writeString(tempDir.resolve("compressed_deleted.mp4"), "compressed-data").toFile();
        VideoMapper videoMapper = mock(VideoMapper.class);
        File coverFile = Files.writeString(tempDir.resolve("cover_deleted.jpg"), "cover-data").toFile();
        VideoTranscodeService transcodeService = new FakeVideoTranscodeService(new VideoTranscodeResult("/uploads/videos/compressed_deleted.mp4", targetFile, "/uploads/covers/cover_deleted.jpg", coverFile), null);
        Executor directExecutor = Runnable::run;
        VideoTranscodeTaskService taskService = new VideoTranscodeTaskService(transcodeService, videoMapper, directExecutor);
        Video video = new Video();
        video.setId(12L);
        when(videoMapper.selectById(12L)).thenReturn(null);

        taskService.submit(video, sourceFile);

        assertFalse(targetFile.exists());
        assertFalse(coverFile.exists());
        assertFalse(sourceFile.exists());
        verify(videoMapper, never()).updateById(any(Video.class));
    }

    @Test
    void submitDeletesTranscodedFilesWhenVideoWasSoftDeletedBeforeAsyncResultUpdatesDatabase() throws Exception {
        File sourceFile = Files.writeString(tempDir.resolve("temp_origin_soft_deleted.tmp"), "origin-data").toFile();
        File targetFile = Files.writeString(tempDir.resolve("compressed_soft_deleted.mp4"), "compressed-data").toFile();
        File coverFile = Files.writeString(tempDir.resolve("cover_soft_deleted.jpg"), "cover-data").toFile();
        VideoMapper videoMapper = mock(VideoMapper.class);
        VideoTranscodeService transcodeService = new FakeVideoTranscodeService(new VideoTranscodeResult("/uploads/videos/compressed_soft_deleted.mp4", targetFile, "/uploads/covers/cover_soft_deleted.jpg", coverFile), null);
        Executor directExecutor = Runnable::run;
        VideoTranscodeTaskService taskService = new VideoTranscodeTaskService(transcodeService, videoMapper, directExecutor);
        Video video = new Video();
        video.setId(13L);
        Video deletedVideo = new Video();
        deletedVideo.setId(13L);
        deletedVideo.setIsDeleted(1);
        when(videoMapper.selectById(13L)).thenReturn(deletedVideo);

        taskService.submit(video, sourceFile);

        assertFalse(targetFile.exists());
        assertFalse(coverFile.exists());
        assertFalse(sourceFile.exists());
        verify(videoMapper, never()).updateById(any(Video.class));
    }

    @Test
    void submitMarksVideoFailedAndDeletesSourceAfterAsyncTranscodeFailure() throws Exception {
        File sourceFile = Files.writeString(tempDir.resolve("temp_origin_failure.tmp"), "origin-data").toFile();
        VideoMapper videoMapper = mock(VideoMapper.class);
        VideoTranscodeService transcodeService = new FakeVideoTranscodeService(null, new ApiException("视频编码解析错误，请更换合规视频文件"));
        Executor directExecutor = Runnable::run;
        VideoTranscodeTaskService taskService = new VideoTranscodeTaskService(transcodeService, videoMapper, directExecutor);
        Video video = new Video();
        video.setId(10L);

        taskService.submit(video, sourceFile);

        ArgumentCaptor<Video> videoCaptor = ArgumentCaptor.forClass(Video.class);
        verify(videoMapper).updateById(videoCaptor.capture());
        Video updatedVideo = videoCaptor.getValue();
        assertEquals(10L, updatedVideo.getId());
        assertEquals(2, updatedVideo.getStatus());
        assertFalse(sourceFile.exists());
    }

    @Test
    void submitMarksVideoFailedAndDeletesSourceWhenExecutorRejectsTask() throws Exception {
        File sourceFile = Files.writeString(tempDir.resolve("temp_origin_rejected.tmp"), "origin-data").toFile();
        VideoMapper videoMapper = mock(VideoMapper.class);
        VideoTranscodeService transcodeService = mock(VideoTranscodeService.class);
        Executor rejectedExecutor = command -> {
            throw new RejectedExecutionException("video transcode queue full");
        };
        VideoTranscodeTaskService taskService = new VideoTranscodeTaskService(transcodeService, videoMapper, rejectedExecutor);
        Video video = new Video();
        video.setId(11L);

        taskService.submit(video, sourceFile);

        ArgumentCaptor<Video> videoCaptor = ArgumentCaptor.forClass(Video.class);
        verify(videoMapper).updateById(videoCaptor.capture());
        Video updatedVideo = videoCaptor.getValue();
        assertEquals(11L, updatedVideo.getId());
        assertEquals(2, updatedVideo.getStatus());
        assertFalse(sourceFile.exists());
        verifyNoInteractions(transcodeService);
    }

    private static class FakeVideoTranscodeService implements VideoTranscodeService {

        private final VideoTranscodeResult result;

        private final RuntimeException exception;

        private FakeVideoTranscodeService(VideoTranscodeResult result, RuntimeException exception) {
            this.result = result;
            this.exception = exception;
        }

        @Override
        public File saveOriginalFile(MultipartFile file) {
            throw new UnsupportedOperationException();
        }

        @Override
        public VideoTranscodeResult transcode(File sourceFile) {
            if (exception != null) {
                throw exception;
            }
            return result;
        }

        @Override
        public VideoTranscodeResult transcode(MultipartFile file) {
            throw new UnsupportedOperationException();
        }
    }
}
