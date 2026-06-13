package com.toktik.modules.vms.controller;

import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RequestParam;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

class VideoControllerTest {

    @Test
    void listEndpointUsesOptionalDefaultPagingParams() throws Exception {
        Method method = VideoController.class.getMethod("list", Integer.class, Integer.class);
        RequestParam pageSize = method.getParameters()[0].getAnnotation(RequestParam.class);
        RequestParam pageNum = method.getParameters()[1].getAnnotation(RequestParam.class);

        assertFalse(pageSize.required());
        assertEquals("10", pageSize.defaultValue());
        assertFalse(pageNum.required());
        assertEquals("1", pageNum.defaultValue());
    }
}
