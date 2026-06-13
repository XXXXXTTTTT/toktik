package com.toktik.modules.user.controller;

import com.toktik.domain.UserDetailsInfo;
import com.toktik.modules.user.dto.UserDeleteParam;
import com.toktik.modules.user.model.User;
import com.toktik.modules.user.service.UserService;
import com.toktik.security.service.JwtTokenBlacklistService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.RequestBody;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserControllerTest {

    @Test
    void deleteEndpointRequiresPasswordRequestBody() throws Exception {
        Class<?> deleteParamClass = Class.forName("com.toktik.modules.user.dto.UserDeleteParam");
        assertNotNull(deleteParamClass.getDeclaredField("password"));

        Method deleteMethod = UserController.class.getMethod("delete", deleteParamClass, javax.servlet.http.HttpServletRequest.class);
        Parameter parameter = deleteMethod.getParameters()[0];

        assertTrue(parameter.isAnnotationPresent(RequestBody.class));
    }

    @Test
    void logoutAddsCurrentAuthorizationHeaderToJwtBlacklist() {
        UserService userService = mock(UserService.class);
        JwtTokenBlacklistService jwtTokenBlacklistService = mock(JwtTokenBlacklistService.class);
        UserController controller = new UserController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "jwtTokenBlacklistService", jwtTokenBlacklistService);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer abc.def.ghi");

        controller.logout(request);

        verify(jwtTokenBlacklistService).blacklistByAuthorizationHeader("Bearer abc.def.ghi");
        verify(userService).logout();
    }

    @Test
    void deleteAddsCurrentAuthorizationHeaderToJwtBlacklistAfterPasswordVerification() {
        UserService userService = mock(UserService.class);
        JwtTokenBlacklistService jwtTokenBlacklistService = mock(JwtTokenBlacklistService.class);
        UserController controller = new UserController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "jwtTokenBlacklistService", jwtTokenBlacklistService);
        User user = new User();
        user.setId(8L);
        user.setUsername("alice");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new UserDetailsInfo(user), null, java.util.List.of()));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer abc.def.ghi");
        UserDeleteParam deleteParam = new UserDeleteParam();
        deleteParam.setPassword("secret");

        try {
            controller.delete(deleteParam, request);
        } finally {
            SecurityContextHolder.clearContext();
        }

        verify(userService).deleteCurrentUser(8L, "secret");
        verify(jwtTokenBlacklistService).blacklistByAuthorizationHeader("Bearer abc.def.ghi");
    }
}
