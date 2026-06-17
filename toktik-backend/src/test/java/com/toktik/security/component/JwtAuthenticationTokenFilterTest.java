package com.toktik.security.component;

import com.toktik.security.service.JwtTokenBlacklistService;
import com.toktik.security.util.JwtTokenUtil;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

import javax.servlet.FilterChain;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtAuthenticationTokenFilterTest {

    @Test
    void blacklistedTokenStopsFilterChainBeforeJwtParsing() throws Exception {
        JwtAuthenticationTokenFilter filter = buildFilter("abc.def.ghi", true, null);
        JwtTokenUtil jwtTokenUtil = (JwtTokenUtil) ReflectionTestUtils.getField(filter, "jwtTokenUtil");
        UserDetailsService userDetailsService = (UserDetailsService) ReflectionTestUtils.getField(filter, "userDetailsService");

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer abc.def.ghi");
        request.addHeader("Origin", "http://localhost:3000");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);
        FilterChain chain = (req, res) -> chainCalled.set(true);

        filter.doFilter(request, response, chain);

        assertFalse(chainCalled.get());
        assertEquals(200, response.getStatus());
        assertEquals("http://localhost:3000", response.getHeader("Access-Control-Allow-Origin"));
        assertEquals("true", response.getHeader("Access-Control-Allow-Credentials"));
        assertTrue(response.getContentAsString().contains("\"code\":105"));
        assertTrue(response.getContentAsString().contains("凭证已失效，请重新登录"));
        verify(jwtTokenUtil, never()).getUserNameFromToken(anyString());
        verifyNoInteractions(userDetailsService);
    }

    @Test
    void staleTokenForDeletedUserReturnsUnauthorizedJsonWithCorsHeaders() throws Exception {
        JwtAuthenticationTokenFilter filter = buildFilter("old.jwt.token", false, "xt");
        JwtTokenUtil jwtTokenUtil = (JwtTokenUtil) ReflectionTestUtils.getField(filter, "jwtTokenUtil");
        UserDetailsService userDetailsService = (UserDetailsService) ReflectionTestUtils.getField(filter, "userDetailsService");
        when(userDetailsService.loadUserByUsername("xt")).thenThrow(new UsernameNotFoundException("用户名或密码错误"));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer old.jwt.token");
        request.addHeader("Origin", "http://localhost:3000");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicBoolean chainCalled = new AtomicBoolean(false);
        FilterChain chain = (req, res) -> chainCalled.set(true);

        filter.doFilter(request, response, chain);

        assertFalse(chainCalled.get());
        assertEquals(200, response.getStatus());
        assertEquals("application/json;charset=UTF-8", response.getContentType());
        assertEquals("http://localhost:3000", response.getHeader("Access-Control-Allow-Origin"));
        assertEquals("true", response.getHeader("Access-Control-Allow-Credentials"));
        assertTrue(response.getContentAsString().contains("\"code\":105"));
        assertTrue(response.getContentAsString().contains("用户凭证已失效，请重新登录"));
        verify(jwtTokenUtil, never()).validateToken(anyString(), any());
    }

    private JwtAuthenticationTokenFilter buildFilter(String token, boolean blacklisted, String username) {
        JwtAuthenticationTokenFilter filter = new JwtAuthenticationTokenFilter();
        JwtTokenBlacklistService jwtTokenBlacklistService = mock(JwtTokenBlacklistService.class);
        JwtTokenUtil jwtTokenUtil = mock(JwtTokenUtil.class);
        UserDetailsService userDetailsService = mock(UserDetailsService.class);
        ReflectionTestUtils.setField(filter, "tokenHeader", "Authorization");
        ReflectionTestUtils.setField(filter, "tokenHead", "Bearer ");
        ReflectionTestUtils.setField(filter, "jwtTokenBlacklistService", jwtTokenBlacklistService);
        ReflectionTestUtils.setField(filter, "jwtTokenUtil", jwtTokenUtil);
        ReflectionTestUtils.setField(filter, "userDetailsService", userDetailsService);
        when(jwtTokenBlacklistService.isBlacklisted(token)).thenReturn(blacklisted);
        if (username != null) {
            when(jwtTokenUtil.getUserNameFromToken(token)).thenReturn(username);
        }
        return filter;
    }
}
