package com.toktik.modules.vms.service.impl;

import com.toktik.common.exception.ApiException;
import com.toktik.modules.vms.service.VideoTranscodeResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import ws.schild.jave.encode.AudioAttributes;
import ws.schild.jave.encode.EncodingAttributes;
import ws.schild.jave.encode.VideoAttributes;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DefaultVideoTranscodeServiceTest {

    @TempDir
    Path projectRoot;

    @TempDir
    Path tempDir;

    @Test
    void buildEncodingAttributesUses720pH264AacProfile() {
        DefaultVideoTranscodeService service = new DefaultVideoTranscodeService((source, target, attributes) -> {
        }, projectRoot, tempDir);

        EncodingAttributes attributes = service.buildEncodingAttributes();
        AudioAttributes audioAttributes = attributes.getAudioAttributes().orElseThrow();
        VideoAttributes videoAttributes = attributes.getVideoAttributes().orElseThrow();

        assertEquals("mp4", attributes.getOutputFormat().orElseThrow());
        assertEquals("aac", audioAttributes.getCodec().orElseThrow());
        assertEquals(64000, audioAttributes.getBitRate().orElseThrow());
        assertEquals(2, audioAttributes.getChannels().orElseThrow());
        assertEquals("libx264", videoAttributes.getCodec().orElseThrow());
        assertEquals(1200000, videoAttributes.getBitRate().orElseThrow());
        assertEquals(25, videoAttributes.getFrameRate().orElseThrow());
        assertEquals("yuv420p", videoAttributes.getPixelFormat().orElseThrow());
        assertTrue(videoAttributes.isFaststart());
        assertEquals(1, videoAttributes.getVideoFilters().size());
        assertTrue(videoAttributes.getVideoFilters().get(0).getExpression().contains("-2:720"));
    }

    @Test
    void transcodeDeletesTemporarySourceAfterSuccess() {
        MockMultipartFile file = new MockMultipartFile("file", "origin.mov", "video/quicktime", "video-data".getBytes());
        DefaultVideoTranscodeService service = new DefaultVideoTranscodeService(
                (source, target, attributes) -> {
                    assertTrue(Files.exists(source.toPath()));
                    Files.writeString(target.toPath(), "compressed-data");
                },
                (source, target, millis) -> {
                    assertTrue(Files.exists(source.toPath()));
                    assertEquals(1000L, millis);
                    Files.writeString(target.toPath(), "cover-data");
                },
                projectRoot,
                tempDir);

        VideoTranscodeResult result = service.transcode(file);

        assertTrue(result.getVideoUrl().startsWith("/uploads/videos/compressed_"));
        assertTrue(result.getVideoUrl().endsWith(".mp4"));
        assertTrue(result.getCoverUrl().startsWith("/uploads/covers/cover_"));
        assertTrue(result.getCoverUrl().endsWith(".jpg"));
        assertTrue(Files.exists(result.getTargetFile().toPath()));
        assertTrue(Files.exists(result.getCoverFile().toPath()));
        assertFalse(hasTempOriginFile());
    }

    @Test
    void transcodeDeletesTemporaryAndPartialTargetAfterEncodingFailure() {
        MockMultipartFile file = new MockMultipartFile("file", "broken.avi", "video/x-msvideo", "broken-data".getBytes());
        DefaultVideoTranscodeService service = new DefaultVideoTranscodeService(
                (source, target, attributes) -> {
                    Files.writeString(target.toPath(), "partial-data");
                    throw new IllegalArgumentException("bad video");
                },
                (source, target, millis) -> Files.writeString(target.toPath(), "unused-cover"),
                projectRoot,
                tempDir);

        ApiException exception = assertThrows(ApiException.class, () -> service.transcode(file));

        assertEquals("视频编码解析错误，请更换合规视频文件", exception.getMessage());
        assertFalse(hasTempOriginFile());
        assertEquals(0, countCompressedFiles());
    }

    @Test
    void transcodeDeletesCompressedAndCoverFilesWhenCoverExtractionFails() {
        MockMultipartFile file = new MockMultipartFile("file", "broken-cover.mp4", "video/mp4", "video-data".getBytes());
        DefaultVideoTranscodeService service = new DefaultVideoTranscodeService(
                (source, target, attributes) -> Files.writeString(target.toPath(), "compressed-data"),
                (source, target, millis) -> {
                    Files.writeString(target.toPath(), "partial-cover");
                    throw new IllegalArgumentException("cover error");
                },
                projectRoot,
                tempDir);

        ApiException exception = assertThrows(ApiException.class, () -> service.transcode(file));

        assertEquals("视频封面截取失败，请更换合规视频文件", exception.getMessage());
        assertFalse(hasTempOriginFile());
        assertEquals(0, countCompressedFiles());
        assertEquals(0, countCoverFiles());
    }

    private boolean hasTempOriginFile() {
        try (var stream = Files.list(tempDir)) {
            return stream.anyMatch(path -> path.getFileName().toString().startsWith("temp_origin_"));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private long countCompressedFiles() {
        Path videoDir = projectRoot.resolve("uploads").resolve("videos");
        if (!Files.exists(videoDir)) {
            return 0;
        }
        try (var stream = Files.list(videoDir)) {
            return stream.filter(path -> path.getFileName().toString().startsWith("compressed_")).count();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private long countCoverFiles() {
        Path coverDir = projectRoot.resolve("uploads").resolve("covers");
        if (!Files.exists(coverDir)) {
            return 0;
        }
        try (var stream = Files.list(coverDir)) {
            return stream.filter(path -> path.getFileName().toString().startsWith("cover_")).count();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
