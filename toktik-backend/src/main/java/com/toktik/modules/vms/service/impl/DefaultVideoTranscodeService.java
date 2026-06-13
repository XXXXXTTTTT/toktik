package com.toktik.modules.vms.service.impl;

import cn.hutool.core.util.IdUtil;
import com.toktik.common.exception.ApiException;
import com.toktik.modules.vms.service.VideoTranscodeResult;
import com.toktik.modules.vms.service.VideoTranscodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import ws.schild.jave.Encoder;
import ws.schild.jave.MultimediaObject;
import ws.schild.jave.ScreenExtractor;
import ws.schild.jave.encode.AudioAttributes;
import ws.schild.jave.encode.EncodingAttributes;
import ws.schild.jave.encode.VideoAttributes;
import ws.schild.jave.filters.ScaleFilter;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 基于 JAVE2 的视频统一转码压缩实现
 */
@Service
public class DefaultVideoTranscodeService implements VideoTranscodeService {

    private static final Logger LOGGER = LoggerFactory.getLogger(DefaultVideoTranscodeService.class);

    private static final String UPLOAD_DIR = "uploads/videos/";

    private static final String VIDEO_URL_PREFIX = "/uploads/videos/";

    private static final String COVER_DIR = "uploads/covers/";

    private static final String COVER_URL_PREFIX = "/uploads/covers/";

    private static final String TEMP_FILE_PREFIX = "temp_origin_";

    private static final String OUTPUT_FILE_PREFIX = "compressed_";

    private static final String OUTPUT_FILE_SUFFIX = ".mp4";

    private static final String COVER_FILE_PREFIX = "cover_";

    private static final String COVER_FILE_SUFFIX = ".jpg";

    private static final long COVER_CAPTURE_MILLIS = 1000L;

    private final VideoEncoderRunner videoEncoderRunner;

    private final VideoCoverExtractorRunner videoCoverExtractorRunner;

    private final Path projectRoot;

    private final Path tempDir;

    public DefaultVideoTranscodeService() {
        this((source, target, attributes) ->
                        new Encoder().encode(new MultimediaObject(source), target, attributes),
                (source, target, millis) ->
                        new ScreenExtractor().renderOneImage(new MultimediaObject(source), -1, -1, millis, target, 2),
                Path.of(System.getProperty("user.dir")),
                Path.of(System.getProperty("java.io.tmpdir")));
    }

    DefaultVideoTranscodeService(VideoEncoderRunner videoEncoderRunner, Path projectRoot, Path tempDir) {
        this(videoEncoderRunner,
                (source, target, millis) ->
                        new ScreenExtractor().renderOneImage(new MultimediaObject(source), -1, -1, millis, target, 2),
                projectRoot,
                tempDir);
    }

    DefaultVideoTranscodeService(VideoEncoderRunner videoEncoderRunner,
                                 VideoCoverExtractorRunner videoCoverExtractorRunner,
                                 Path projectRoot,
                                 Path tempDir) {
        this.videoEncoderRunner = videoEncoderRunner;
        this.videoCoverExtractorRunner = videoCoverExtractorRunner;
        this.projectRoot = projectRoot;
        this.tempDir = tempDir;
    }

    @Override
    public File saveOriginalFile(MultipartFile file) {
        String fileUuid = IdUtil.simpleUUID();
        // 原始视频只进临时目录，最终播放文件必须经过统一压缩和格式规整
        Path sourceTempPath = tempDir.resolve(TEMP_FILE_PREFIX + fileUuid + ".tmp");
        try {
            Files.createDirectories(tempDir);
            file.transferTo(sourceTempPath);
            return sourceTempPath.toFile();
        } catch (IOException e) {
            deleteQuietly(sourceTempPath);
            LOGGER.error("视频文件暂存失败", e);
            throw new ApiException("视频文件上传失败", e);
        }
    }

    @Override
    public VideoTranscodeResult transcode(File sourceFile) {
        Path uploadDir = projectRoot.resolve(UPLOAD_DIR);
        Path coverDir = projectRoot.resolve(COVER_DIR);
        // 压缩视频和封面分目录保存，前端可分别用 video src 与 poster 加载
        String fileUuid = IdUtil.simpleUUID();
        String targetFileName = OUTPUT_FILE_PREFIX + fileUuid + OUTPUT_FILE_SUFFIX;
        String coverFileName = COVER_FILE_PREFIX + IdUtil.simpleUUID() + COVER_FILE_SUFFIX;
        Path targetPath = uploadDir.resolve(targetFileName);
        Path coverPath = coverDir.resolve(coverFileName);

        try {
            Files.createDirectories(uploadDir);
            Files.createDirectories(coverDir);
            // JAVE2 底层调用 FFmpeg，统一压到 720P H.264 MP4，保证浏览器播放兼容性
            videoEncoderRunner.encode(sourceFile, targetPath.toFile(), buildEncodingAttributes());
            try {
                // 抽第 1 秒而不是第 0 秒，避开黑屏片头导致封面不可识别
                videoCoverExtractorRunner.extract(targetPath.toFile(), coverPath.toFile(), COVER_CAPTURE_MILLIS);
            } catch (Exception e) {
                deleteQuietly(targetPath);
                deleteQuietly(coverPath);
                LOGGER.error("视频封面截取失败", e);
                throw new ApiException("视频封面截取失败，请更换合规视频文件", e);
            }
            return new VideoTranscodeResult(VIDEO_URL_PREFIX + targetFileName, targetPath.toFile(),
                    COVER_URL_PREFIX + coverFileName, coverPath.toFile());
        } catch (Exception e) {
            deleteQuietly(targetPath);
            deleteQuietly(coverPath);
            if (e instanceof ApiException apiException) {
                throw apiException;
            }
            LOGGER.error("视频转码压缩失败", e);
            throw new ApiException("视频编码解析错误，请更换合规视频文件", e);
        }
    }

    @Override
    public VideoTranscodeResult transcode(MultipartFile file) {
        File sourceFile = saveOriginalFile(file);
        try {
            return transcode(sourceFile);
        } finally {
            // multipart 直转场景也要清理临时原片，避免测试或 Swagger 调试留下垃圾文件
            deleteQuietly(sourceFile.toPath());
        }
    }

    EncodingAttributes buildEncodingAttributes() {
        // AAC 双声道保证手机浏览器播放兼容，码率控制在短视频场景可接受范围
        AudioAttributes audioAttributes = new AudioAttributes()
                .setCodec("aac")
                .setBitRate(64000)
                .setChannels(2);

        VideoAttributes videoAttributes = new VideoAttributes()
                .setCodec("libx264")
                .setBitRate(1200000)
                .setFrameRate(25)
                .setPixelFormat("yuv420p")
                // faststart 让 MP4 元数据前置，前端可以边下边播
                .setFaststart(true);
        // 高度锁 720P，宽度按比例自动适配，避免横竖屏视频被拉伸
        videoAttributes.addFilter(new ScaleFilter("-2:720"));

        return new EncodingAttributes()
                .setOutputFormat("mp4")
                .setAudioAttributes(audioAttributes)
                .setVideoAttributes(videoAttributes);
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            LOGGER.warn("视频临时文件清理失败: {}", path, e);
        }
    }
}
