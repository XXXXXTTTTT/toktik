package com.toktik.modules.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.toktik.common.exception.ApiException;
import com.toktik.modules.user.dto.UserRegisterParam;
import com.toktik.modules.user.model.User;
import com.toktik.modules.vms.model.VideoLike;
import com.toktik.modules.vms.service.VideoHistoryService;
import com.toktik.modules.vms.service.VideoLikeService;
import com.toktik.modules.vms.service.VideoService;
import com.toktik.modules.vms.service.impl.VideoLikeCacheService;
import com.toktik.modules.vms.service.impl.VideoWatchCacheService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserServiceImplTest {

    @Test
    void registerParamOnlyAcceptsUsernameAndPassword() {
        Set<String> fields = Arrays.stream(UserRegisterParam.class.getDeclaredFields())
                .map(java.lang.reflect.Field::getName)
                .collect(Collectors.toSet());

        assertEquals(Set.of("username", "password"), fields);
    }

    @Test
    void registerAssignsDefaultProfileAndSoftDeleteFlag() {
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode("secret")).thenReturn("encoded-secret");
        TestableUserServiceImpl userService = new TestableUserServiceImpl();
        ReflectionTestUtils.setField(userService, "passwordEncoder", passwordEncoder);
        UserRegisterParam param = new UserRegisterParam();
        param.setUsername("alice");
        param.setPassword("secret");

        User user = userService.register(param);

        assertEquals("alice", user.getUsername());
        assertEquals("encoded-secret", user.getPassword());
        assertTrue(user.getNickname().matches("TokTik_用户_\\d{4}"));
        assertEquals("/uploads/avatars/default-gray.svg", user.getAvatar());
        assertEquals(0, readIntegerProperty(user, "isDeleted"));
        assertNotNull(user.getCreateTime());
        assertEquals(user, userService.savedUser);
    }

    @Test
    void getByUsernameFiltersSoftDeletedUsers() {
        TestableUserServiceImpl userService = new TestableUserServiceImpl();
        userService.returnedUsers = List.of();

        User user = userService.getByUsername("bob");

        assertNull(user);
        assertTrue(userService.lastWrapper.getSqlSegment().contains("is_deleted"));
        assertTrue(userService.lastWrapper.getParamNameValuePairs().containsValue(0));
    }

    @Test
    void deleteCurrentUserRejectsWrongPasswordAndDoesNotDeleteAnything() throws Exception {
        User currentUser = user(7L, "encoded-password");
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.matches("wrong", "encoded-password")).thenReturn(false);
        VideoService videoService = mock(VideoService.class);
        VideoLikeService videoLikeService = mock(VideoLikeService.class);
        VideoHistoryService videoHistoryService = mock(VideoHistoryService.class);
        TestableUserServiceImpl userService = new TestableUserServiceImpl();
        userService.userById = currentUser;
        ReflectionTestUtils.setField(userService, "passwordEncoder", passwordEncoder);
        ReflectionTestUtils.setField(userService, "videoService", videoService);
        ReflectionTestUtils.setField(userService, "videoLikeService", videoLikeService);
        ReflectionTestUtils.setField(userService, "videoHistoryService", videoHistoryService);

        ApiException exception = assertThrows(ApiException.class,
                () -> invokeDeleteCurrentUser(userService, 7L, "wrong"));

        assertEquals("密码错误，身份核验失败，拒绝注销账号", exception.getMessage());
        assertNull(userService.updatedUser);
        verifyNoInteractions(videoService, videoLikeService, videoHistoryService);
    }

    @Test
    void deleteCurrentUserSoftDeletesUserAndUserVideosAfterPasswordMatches() throws Exception {
        User currentUser = user(8L, "encoded-password");
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.matches("right", "encoded-password")).thenReturn(true);
        VideoService videoService = mock(VideoService.class);
        VideoLikeService videoLikeService = mock(VideoLikeService.class);
        VideoHistoryService videoHistoryService = mock(VideoHistoryService.class);
        VideoLikeCacheService videoLikeCacheService = mock(VideoLikeCacheService.class);
        VideoWatchCacheService videoWatchCacheService = mock(VideoWatchCacheService.class);
        when(videoLikeService.list(any(Wrapper.class))).thenReturn(List.of(like(8L, 20L)));
        TestableUserServiceImpl userService = new TestableUserServiceImpl();
        userService.userById = currentUser;
        ReflectionTestUtils.setField(userService, "passwordEncoder", passwordEncoder);
        ReflectionTestUtils.setField(userService, "videoService", videoService);
        ReflectionTestUtils.setField(userService, "videoLikeService", videoLikeService);
        ReflectionTestUtils.setField(userService, "videoHistoryService", videoHistoryService);
        ReflectionTestUtils.setField(userService, "videoLikeCacheService", videoLikeCacheService);
        ReflectionTestUtils.setField(userService, "videoWatchCacheService", videoWatchCacheService);

        invokeDeleteCurrentUser(userService, 8L, "right");

        assertNotNull(userService.updatedUser);
        assertEquals(8L, userService.updatedUser.getId());
        assertEquals(1, readIntegerProperty(userService.updatedUser, "isDeleted"));
        verify(videoService).deleteByUserId(8L);
        verify(videoLikeCacheService).evictUserLikeCache(8L);
        verify(videoLikeCacheService).markVideoCountersForSync(List.of(20L));
        verify(videoWatchCacheService).evictUserWatchedCache(8L);
        assertFalse(userService.removeByIdCalled);
    }

    private static void invokeDeleteCurrentUser(UserServiceImpl userService, Long userId, String password) throws Exception {
        Method method = UserServiceImpl.class.getMethod("deleteCurrentUser", Long.class, String.class);
        try {
            method.invoke(userService, userId, password);
        } catch (java.lang.reflect.InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw e;
        }
    }

    private static User user(Long id, String password) {
        User user = new User();
        user.setId(id);
        user.setUsername("user" + id);
        user.setPassword(password);
        return user;
    }

    private static VideoLike like(Long userId, Long videoId) {
        VideoLike like = new VideoLike();
        like.setUserId(userId);
        like.setVideoId(videoId);
        return like;
    }

    private static Integer readIntegerProperty(Object target, String fieldName) {
        Object value = ReflectionTestUtils.getField(target, fieldName);
        return value instanceof Integer ? (Integer) value : null;
    }

    private static class TestableUserServiceImpl extends UserServiceImpl {
        private User savedUser;
        private User updatedUser;
        private User userById;
        private boolean removeByIdCalled;
        private List<User> returnedUsers = List.of();
        private QueryWrapper<User> lastWrapper;

        @Override
        public List<User> list(Wrapper<User> queryWrapper) {
            lastWrapper = (QueryWrapper<User>) queryWrapper;
            return returnedUsers;
        }

        @Override
        public boolean save(User entity) {
            savedUser = entity;
            return true;
        }

        @Override
        public User getById(java.io.Serializable id) {
            return userById;
        }

        @Override
        public boolean updateById(User entity) {
            updatedUser = entity;
            return true;
        }

        @Override
        public boolean removeById(java.io.Serializable id) {
            removeByIdCalled = true;
            return true;
        }
    }
}
