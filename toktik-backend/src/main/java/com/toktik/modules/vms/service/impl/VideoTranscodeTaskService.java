package com.toktik.modules.vms.service.impl;

import com.toktik.modules.vms.mapper.VideoMapper;
import com.toktik.modules.vms.model.Video;
import com.toktik.modules.vms.service.VideoTranscodeResult;
import com.toktik.modules.vms.service.VideoTranscodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * 视频后台转码状态机任务
 */
@Service
public class VideoTranscodeTaskService {

    private static final Logger LOGGER = LoggerFactory.getLogger(VideoTranscodeTaskService.class);

    private final VideoTranscodeService videoTranscodeService;

    private final VideoMapper videoMapper;

    private final Executor videoTranscodeExecutor;

    public VideoTranscodeTaskService(VideoTranscodeService videoTranscodeService,
                                     VideoMapper videoMapper,
                                     @Qualifier("videoTranscodeExecutor") Executor videoTranscodeExecutor) {
        this.videoTranscodeService = videoTranscodeService;
        this.videoMapper = videoMapper;
        this.videoTranscodeExecutor = videoTranscodeExecutor;
    }

    public void submit(Video video, File sourceFile) {
        try {
            // 上传接口已返回，转码放入专属线程池，避免 FFmpeg 压缩占满 Web 请求线程
            CompletableFuture.runAsync(() -> transcodeAndUpdate(video, sourceFile), videoTranscodeExecutor);
        } catch (RejectedExecutionException e) {
            // 队列满时立即标记失败并清理原文件，避免用户一直看到“转码中”
            markFailedAndDeleteSource(video, sourceFile);
            LOGGER.error("视频[{}]后台转码队列已满，任务被拒绝", video.getId(), e);
        }
    }

    private void transcodeAndUpdate(Video video, File sourceFile) {
        try {
            // 状态机主干：压缩视频、截封面、回写数据库三步必须串行完成
            VideoTranscodeResult transcodeResult = videoTranscodeService.transcode(sourceFile);
            Video currentVideo = videoMapper.selectById(video.getId());
            if (currentVideo == null || Integer.valueOf(1).equals(currentVideo.getIsDeleted())) {
                // 用户在转码期间删除视频时，后台结果不能重新把资源“复活”
                deleteTranscodedFiles(transcodeResult);
                LOGGER.info("视频[{}]已删除，丢弃后台转码结果: {}", video.getId(), transcodeResult.getVideoUrl());
                return;
            }
            Video updatedVideo = new Video();
            updatedVideo.setId(video.getId());
            updatedVideo.setVideoUrl(transcodeResult.getVideoUrl());
            updatedVideo.setCoverUrl(transcodeResult.getCoverUrl());
            updatedVideo.setStatus(1);
            if (videoMapper.updateById(updatedVideo) == 0) {
                // 回写失败时删除产物，防止数据库无引用但磁盘残留大文件
                deleteTranscodedFiles(transcodeResult);
                LOGGER.info("视频[{}]更新失败，丢弃后台转码结果: {}", video.getId(), transcodeResult.getVideoUrl());
                return;
            }
            LOGGER.info("视频[{}]后台转码完成: {}", video.getId(), transcodeResult.getVideoUrl());
        } catch (Exception e) {
            // 转码失败显式落状态，前端作品列表和推荐流都能稳定过滤失败视频
            markFailed(video);
            LOGGER.error("视频[{}]后台转码失败", video.getId(), e);
        } finally {
            // 原始上传文件只作为转码输入，任务结束后必须释放临时磁盘空间
            deleteSourceFile(sourceFile);
        }
    }

    private void markFailedAndDeleteSource(Video video, File sourceFile) {
        markFailed(video);
        deleteSourceFile(sourceFile);
    }

    private void markFailed(Video video) {
        Video failedVideo = new Video();
        failedVideo.setId(video.getId());
        failedVideo.setStatus(2);
        videoMapper.updateById(failedVideo);
    }

    private void deleteSourceFile(File sourceFile) {
        if (sourceFile != null && sourceFile.exists() && !sourceFile.delete()) {
            LOGGER.warn("视频转码临时原文件删除失败: {}", sourceFile.getAbsolutePath());
        }
    }

    private void deleteTranscodedFile(File targetFile) {
        if (targetFile != null && targetFile.exists() && !targetFile.delete()) {
            LOGGER.warn("视频转码结果文件删除失败: {}", targetFile.getAbsolutePath());
        }
    }

    private void deleteTranscodedFiles(VideoTranscodeResult transcodeResult) {
        deleteTranscodedFile(transcodeResult.getTargetFile());
        deleteTranscodedFile(transcodeResult.getCoverFile());
    }
}
