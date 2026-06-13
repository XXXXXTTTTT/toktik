package com.toktik.modules.vms.service.impl;

import ws.schild.jave.encode.EncodingAttributes;

import java.io.File;

/**
 * 视频编码器执行入口
 */
@FunctionalInterface
interface VideoEncoderRunner {

    void encode(File source, File target, EncodingAttributes attributes) throws Exception;
}
