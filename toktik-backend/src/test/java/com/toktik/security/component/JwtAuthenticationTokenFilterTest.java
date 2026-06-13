package com.toktik.security.component;

import com.toktik.security.service.JwtTokenBlacklistService;
import com.toktik.security.util.JwtTokenUtil;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.util.ReflectionTestUtils;

import javax.servlet.FilterChain;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtAuthenticationTokenFilterTest {

    @Test
    void blacklistedTokenStopsFilterChainBeforeJwtParsing() throws Exception {
        JwtAuthenticationTokenFilter filter = new JwtAuthenticationTokenFilter();
        JwtTokenBlacklistService jwtTokenBlacklistService = mock(JwtTokenBlacklistService.class);
        JwtTokenUtil jwtTokenUtil = mock(JwtTokenUtil.class);
        UserDetailsService userDetailsService = mock(UserDetailsService.class);
        ReflectionTestUtils.setField(filter, "tokenHeader", "Authorization");
        ReflectionTestUtils.setField(filter, "tokenHead", "Bearer ");
        ReflectionTestUtils.setField(filter, "jwtTokenBlacklistService", jwtTokenBlacklistService);
        ReflectionTestUtils.setField(filter, "jwtTokenUtil", jwtTokenUtil);
        ReflectionTestUtils.setField(filter, "userDetailsService", userDetailsService);
        when(jwtTokenBlacklistService.isBlacklisted("abc.def.ghi")).thenReturn(true);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer abc.def.ghi");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);
        FilterChain chain = (req, res) -> chainCalled.set(true);

        filter.doFilter(request, response, chain);

        assertFalse(chainCalled.get());
        assertTrue(response.getContentAsString().contains("\"code\":401"));
        assertTrue(response.getContentAsString().contains("凭证已失效，请重新登录"));
        verify(jwtTokenUtil, never()).getUserNameFromToken(anyString());
        verifyNoInteractions(userDetailsService);
    }
}
