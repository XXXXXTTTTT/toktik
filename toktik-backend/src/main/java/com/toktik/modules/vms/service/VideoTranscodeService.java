package com.toktik.modules.vms.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.File;

/**
 * 视频转码压缩服务
 */
public interface VideoTranscodeService {

    // 先同步保存原始文件，保证 HTTP 请求结束后后台线程仍能独立读取源视频。
    File saveOriginalFile(MultipartFile file);

    // 转码主流程只接收落盘文件，方便异步任务、单元测试和失败重试复用同一条管线。
    VideoTranscodeResult transcode(File sourceFile);

    // 保留 MultipartFile 入口，给后续同步压缩或管理端工具复用，不影响当前异步发布链路。
    VideoTranscodeResult transcode(MultipartFile file);
}
