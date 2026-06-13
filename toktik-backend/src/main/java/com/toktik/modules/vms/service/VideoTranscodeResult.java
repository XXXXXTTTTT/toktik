package com.toktik.modules.vms.service;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.io.File;

/**
 * 视频转码后的落盘结果
 */
@Getter
@AllArgsConstructor
public class VideoTranscodeResult {

    private final String videoUrl;

    private final File targetFile;

    private final String coverUrl;

    private final File coverFile;
}
