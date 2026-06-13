package com.toktik.common.config;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ThreadPoolConfigTest {

    @Test
    void videoTranscodeExecutorUsesDedicatedCapacityLimits() {
        ThreadPoolTaskExecutor executor = new ThreadPoolConfig().videoTranscodeExecutor();

        assertEquals(4, executor.getCorePoolSize());
        assertEquals(8, executor.getMaxPoolSize());
        assertEquals(100, executor.getThreadPoolExecutor().getQueue().remainingCapacity());
        assertEquals("video-transcode-", executor.getThreadNamePrefix());

        executor.shutdown();
    }
}
