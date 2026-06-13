package com.toktik.common.aspect;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class RequestLogAspectTest {

    @Test
    void logbackConfigWritesAccessLogsToRollingLocalFile() throws Exception {
        Path logback = Path.of("src/main/resources/logback-spring.xml");

        assertTrue(Files.exists(logback));
        String xml = Files.readString(logback);
        assertTrue(xml.contains("logs/toktik-access.log"));
        assertTrue(xml.contains("SizeAndTimeBasedRollingPolicy"));
        assertTrue(xml.contains("10MB"));
        assertTrue(xml.contains("<maxHistory>7</maxHistory>"));
        assertTrue(xml.contains("com.toktik.common.aspect.RequestLogAspect"));
    }
}
