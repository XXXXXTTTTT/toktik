package com.toktik.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 后台异步任务线程池配置
 */
@Configuration
public class ThreadPoolConfig {

    @Bean("videoTranscodeExecutor")
    public ThreadPoolTaskExecutor videoTranscodeExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // 视频转码是 CPU/IO 混合任务，独立线程池避免拖慢登录、推荐等普通接口
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        // 队列给课堂演示的连续上传留缓冲，超出后业务会标记转码失败并清理文件
        executor.setQueueCapacity(100);
        // 线程名前缀让日志中能直接识别后台转码任务
        executor.setThreadNamePrefix("video-transcode-");
        executor.initialize();
        return executor;
    }
}
