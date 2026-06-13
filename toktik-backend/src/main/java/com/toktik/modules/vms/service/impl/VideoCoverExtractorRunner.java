package com.toktik.modules.vms.service.impl;

import java.io.File;

/**
 * 视频封面截取执行入口
 */
@FunctionalInterface
interface VideoCoverExtractorRunner {

    void extract(File source, File target, long millis) throws Exception;
}
