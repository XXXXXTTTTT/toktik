package com.toktik.modules.vms.service.impl;

import cn.hutool.core.util.StrUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 用户已看视频 Redis Set 缓存，降低推荐流对 video_history 的高频读取压力
 */
@Service
public class VideoWatchCacheService {

    private static final Logger LOGGER = LoggerFactory.getLogger(VideoWatchCacheService.class);

    private static final String WATCHED_KEY_PREFIX = "vms:user:watched:";

    private static final long WATCHED_CACHE_TTL_DAYS = 7L;

    private final RedisTemplate<String, Object> redisTemplate;

    public VideoWatchCacheService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public List<Long> getWatchedVideoIds(Long userId) {
        if (userId == null || userId <= 0) {
            // 匿名推荐不做用户级去重，直接走热度排序即可
            return Collections.emptyList();
        }
        String key = buildWatchedKey(userId);
        try {
            // Redis Set 天然去重，适合存同一用户已看过的视频 ID 黑名单
            Set<Object> members = redisTemplate.opsForSet().members(key);
            if (members == null || members.isEmpty()) {
                return Collections.emptyList();
            }
            return members.stream()
                    .map(this::toLong)
                    .filter(id -> id != null && id > 0)
                    .distinct()
                    .collect(Collectors.toList());
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            // Redis 读失败时交给 MySQL 历史表兜底，不牺牲推荐接口可用性
            LOGGER.warn("读取用户已看视频 Redis 缓存失败: userId={}", userId, e);
            return Collections.emptyList();
        }
    }

    public void recordWatchedVideo(Long userId, Long videoId) {
        if (userId == null || userId <= 0 || videoId == null || videoId <= 0) {
            return;
        }
        String key = buildWatchedKey(userId);
        try {
            // 观看历史写入缓存后，下一次推荐可以直接用 notIn 排除该视频
            redisTemplate.opsForSet().add(key, String.valueOf(videoId));
            // 7 天窗口覆盖课程演示和常规短视频消费周期，避免 Redis 无限增长
            redisTemplate.expire(key, WATCHED_CACHE_TTL_DAYS, TimeUnit.DAYS);
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("写入用户已看视频 Redis 缓存失败: userId={}, videoId={}", userId, videoId, e);
        }
    }

    public void warmUpWatchedVideoIds(Long userId, Collection<Long> videoIds) {
        if (userId == null || userId <= 0 || videoIds == null || videoIds.isEmpty()) {
            return;
        }
        List<Long> normalizedIds = videoIds.stream()
                .filter(id -> id != null && id > 0)
                .distinct()
                .collect(Collectors.toList());
        if (normalizedIds.isEmpty()) {
            return;
        }
        Object[] normalizedIdValues = normalizedIds.stream()
                .map(String::valueOf)
                .toArray();
        String key = buildWatchedKey(userId);
        try {
            // 冷启动回源 MySQL 后批量预热缓存，避免下一次推荐重复打数据库
            redisTemplate.opsForSet().add(key, normalizedIdValues);
            redisTemplate.expire(key, WATCHED_CACHE_TTL_DAYS, TimeUnit.DAYS);
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("回填用户已看视频 Redis 缓存失败: userId={}", userId, e);
        }
    }

    public void evictUserWatchedCache(Long userId) {
        if (userId == null || userId <= 0) {
            return;
        }
        try {
            // 注销账号后清理个人已看黑名单，避免新账号复用数据时出现推荐误排除。
            redisTemplate.delete(buildWatchedKey(userId));
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("删除用户已看视频 Redis 缓存失败: userId={}", userId, e);
        }
    }

    public void evictVideoFromUsers(Collection<Long> userIds, Long videoId) {
        if (userIds == null || userIds.isEmpty() || videoId == null || videoId <= 0) {
            return;
        }
        for (Long userId : userIds) {
            evictUserWatchedVideo(userId, videoId);
        }
    }

    private void evictUserWatchedVideo(Long userId, Long videoId) {
        if (userId == null || userId <= 0) {
            return;
        }
        try {
            // 视频被软删后，从所有看过它的用户黑名单里剔除，避免缓存继续引用不可见视频。
            redisTemplate.opsForSet().remove(buildWatchedKey(userId), String.valueOf(videoId));
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("删除用户已看视频 Redis 成员失败: userId={}, videoId={}", userId, videoId, e);
        }
    }

    private Long toLong(Object value) {
        if (value instanceof Long longValue) {
            return longValue;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String stringValue && StrUtil.isNotBlank(stringValue)) {
            try {
                return Long.valueOf(stringValue);
            } catch (NumberFormatException e) {
                // 缓存中出现脏数据时跳过该成员，推荐链路继续返回可用结果
                LOGGER.warn("Redis 已看视频 ID 格式异常: {}", stringValue);
            }
        }
        return null;
    }

    private String buildWatchedKey(Long userId) {
        return WATCHED_KEY_PREFIX + userId;
    }
}
