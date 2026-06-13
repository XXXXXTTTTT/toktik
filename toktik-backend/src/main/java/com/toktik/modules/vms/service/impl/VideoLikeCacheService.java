package com.toktik.modules.vms.service.impl;

import cn.hutool.core.util.StrUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 视频点赞 Redis 肉盾层，负责用户点赞状态 Set 和全局热点计数 Hash。
 */
@Service
public class VideoLikeCacheService {

    private static final Logger LOGGER = LoggerFactory.getLogger(VideoLikeCacheService.class);

    private static final String LIKED_KEY_PREFIX = "vms:user:liked:";

    public static final String LIKES_COUNTER_KEY = "vms:video:likes_counter";

    private final RedisTemplate<String, Object> redisTemplate;

    public VideoLikeCacheService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void recordLikeCreated(Long userId, Long videoId) {
        recordLikeCreated(userId, videoId, null);
    }

    public void recordLikeCreated(Long userId, Long videoId, Integer fallbackLikesCount) {
        if (!isValidUserVideo(userId, videoId)) {
            return;
        }
        try {
            // Set 承载单用户点赞状态，Hash 承载热点视频计数波动，主表不再被点击流实时锁住。
            redisTemplate.opsForSet().add(buildLikedKey(userId), String.valueOf(videoId));
            incrementCounterWithRepair(videoId, fallbackLikesCount, 1L);
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            // Redis 只是高并发响应层，明细表已经落库，缓存失败交给 10 秒对账任务修复。
            LOGGER.warn("写入视频点赞 Redis 缓存失败: userId={}, videoId={}", userId, videoId, e);
        }
    }

    public void recordLikedStateOnly(Long userId, Long videoId) {
        if (!isValidUserVideo(userId, videoId)) {
            return;
        }
        try {
            // 唯一索引拦截重复点赞时，只补齐用户 Set 状态，绝不重复递增热点计数。
            redisTemplate.opsForSet().add(buildLikedKey(userId), String.valueOf(videoId));
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("刷新用户点赞 Redis Set 失败: userId={}, videoId={}", userId, videoId, e);
        }
    }

    public void recordLikeRemoved(Long userId, Long videoId) {
        recordLikeRemoved(userId, videoId, null);
    }

    public void recordLikeRemoved(Long userId, Long videoId, Integer fallbackLikesCount) {
        if (!isValidUserVideo(userId, videoId)) {
            return;
        }
        try {
            // 取消点赞同样只调整缓存与明细关系，避免爆款视频主表行被反复互斥更新。
            redisTemplate.opsForSet().remove(buildLikedKey(userId), String.valueOf(videoId));
            incrementCounterWithRepair(videoId, fallbackLikesCount, -1L);
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("移除视频点赞 Redis 缓存失败: userId={}, videoId={}", userId, videoId, e);
        }
    }

    public Optional<Boolean> isLiked(Long userId, Long videoId) {
        if (!isValidUserVideo(userId, videoId)) {
            return Optional.of(false);
        }
        String key = buildLikedKey(userId);
        try {
            Boolean exists = redisTemplate.hasKey(key);
            if (!Boolean.TRUE.equals(exists)) {
                // Key 不存在说明缓存冷启动或过期，交给服务层回源 MySQL。
                return Optional.empty();
            }
            return Optional.of(Boolean.TRUE.equals(redisTemplate.opsForSet().isMember(key, String.valueOf(videoId))));
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("读取用户点赞 Redis 缓存失败: userId={}, videoId={}", userId, videoId, e);
            return Optional.empty();
        }
    }

    public Set<Long> getLikedVideoIds(Long userId, Collection<Long> videoIds) {
        if (userId == null || userId <= 0 || videoIds == null || videoIds.isEmpty()) {
            return Collections.emptySet();
        }
        String key = buildLikedKey(userId);
        try {
            Boolean exists = redisTemplate.hasKey(key);
            if (!Boolean.TRUE.equals(exists)) {
                return Collections.emptySet();
            }
            return videoIds.stream()
                    .filter(videoId -> Boolean.TRUE.equals(redisTemplate.opsForSet().isMember(key, String.valueOf(videoId))))
                    .collect(Collectors.toSet());
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("批量读取用户点赞 Redis 缓存失败: userId={}", userId, e);
            return Collections.emptySet();
        }
    }

    public boolean hasUserLikeCache(Long userId) {
        if (userId == null || userId <= 0) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(buildLikedKey(userId)));
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("探测用户点赞 Redis 缓存失败: userId={}", userId, e);
            return false;
        }
    }

    public void warmUpUserLikes(Long userId, Collection<Long> videoIds) {
        if (userId == null || userId <= 0 || videoIds == null || videoIds.isEmpty()) {
            return;
        }
        Object[] normalizedIds = videoIds.stream()
                .filter(videoId -> videoId != null && videoId > 0)
                .map(String::valueOf)
                .distinct()
                .toArray();
        if (normalizedIds.length == 0) {
            return;
        }
        try {
            // MySQL 回源后一次性预热 Set，后续刷流判断 liked 走内存 O(1) 探测。
            redisTemplate.opsForSet().add(buildLikedKey(userId), normalizedIds);
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("回填用户点赞 Redis 缓存失败: userId={}", userId, e);
        }
    }

    public Integer resolveLikesCount(Long videoId, Integer fallbackLikesCount) {
        if (videoId == null || videoId <= 0) {
            return fallbackLikesCount == null ? 0 : fallbackLikesCount;
        }
        try {
            Object cachedLikesCount = redisTemplate.opsForHash().get(LIKES_COUNTER_KEY, String.valueOf(videoId));
            if (cachedLikesCount instanceof Number number) {
                return Math.max(number.intValue(), 0);
            }
            if (cachedLikesCount instanceof String stringValue && StrUtil.isNotBlank(stringValue)) {
                return Math.max(Integer.valueOf(stringValue), 0);
            }
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("读取视频点赞 Redis 热度失败: videoId={}", videoId, e);
        } catch (NumberFormatException e) {
            LOGGER.warn("视频点赞 Redis 热度格式异常: videoId={}", videoId, e);
        }
        return fallbackLikesCount == null ? 0 : fallbackLikesCount;
    }

    public void resetVideoCounter(Long videoId, Long trueLikesCount) {
        if (videoId == null || videoId <= 0 || trueLikesCount == null) {
            return;
        }
        try {
            redisTemplate.opsForHash().put(
                    LIKES_COUNTER_KEY,
                    String.valueOf(videoId),
                    String.valueOf(trueLikesCount)
            );
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("重置视频点赞 Redis Hash 字段失败: videoId={}", videoId, e);
        }
    }

    public void evictUserLike(Long userId, Long videoId) {
        if (!isValidUserVideo(userId, videoId)) {
            return;
        }
        try {
            redisTemplate.opsForSet().remove(buildLikedKey(userId), String.valueOf(videoId));
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("删除用户点赞 Redis 缓存失败: userId={}, videoId={}", userId, videoId, e);
        }
    }

    public void evictVideoFromUsers(Collection<Long> userIds, Long videoId) {
        if (userIds == null || userIds.isEmpty() || videoId == null || videoId <= 0) {
            return;
        }
        for (Long userId : userIds) {
            evictUserLike(userId, videoId);
        }
    }

    public void evictUserLikeCache(Long userId) {
        if (userId == null || userId <= 0) {
            return;
        }
        try {
            redisTemplate.delete(buildLikedKey(userId));
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("删除用户点赞 Redis Set 失败: userId={}", userId, e);
        }
    }

    public void evictVideoCounter(Long videoId) {
        if (videoId == null || videoId <= 0) {
            return;
        }
        try {
            redisTemplate.opsForHash().delete(LIKES_COUNTER_KEY, String.valueOf(videoId));
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("删除视频点赞计数 Redis Hash 字段失败: videoId={}", videoId, e);
        }
    }

    public void markVideoCountersForSync(Collection<Long> videoIds) {
        if (videoIds == null || videoIds.isEmpty()) {
            return;
        }
        try {
            for (Long videoId : videoIds) {
                if (videoId != null && videoId > 0) {
                    // 只要 Hash 字段存在，10 秒对账任务就会用 video_like 真值覆盖主表和 Redis。
                    redisTemplate.opsForHash().putIfAbsent(LIKES_COUNTER_KEY, String.valueOf(videoId), "0");
                }
            }
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            LOGGER.warn("标记视频点赞计数待对账失败: videoIds={}", videoIds, e);
        }
    }

    private boolean isValidUserVideo(Long userId, Long videoId) {
        return userId != null && userId > 0 && videoId != null && videoId > 0;
    }

    private void warmUpVideoCounterIfAbsent(Long videoId, Integer fallbackLikesCount) {
        int initialLikesCount = fallbackLikesCount == null ? 0 : Math.max(fallbackLikesCount, 0);
        redisTemplate.opsForHash().putIfAbsent(
                LIKES_COUNTER_KEY,
                String.valueOf(videoId),
                String.valueOf(initialLikesCount)
        );
    }

    private void incrementCounterWithRepair(Long videoId, Integer fallbackLikesCount, long delta) {
        try {
            warmUpVideoCounterIfAbsent(videoId, fallbackLikesCount);
            redisTemplate.opsForHash().increment(LIKES_COUNTER_KEY, String.valueOf(videoId), delta);
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            if (!isCounterFormatFailure(e)) {
                throw e;
            }
            // 旧版本 JSON/JDK 序列化留下的脏字段会让 HINCRBY 报非整数，删除字段后用主表兜底值重建。
            LOGGER.warn("视频点赞 Redis Hash 字段格式异常，准备重建: videoId={}", videoId, e);
            redisTemplate.opsForHash().delete(LIKES_COUNTER_KEY, String.valueOf(videoId));
            warmUpVideoCounterIfAbsent(videoId, fallbackLikesCount);
            redisTemplate.opsForHash().increment(LIKES_COUNTER_KEY, String.valueOf(videoId), delta);
        }
    }

    private boolean isCounterFormatFailure(RuntimeException e) {
        String message = e.getMessage();
        Throwable cause = e.getCause();
        while (cause != null) {
            message = message + " " + cause.getMessage();
            cause = cause.getCause();
        }
        return StrUtil.containsIgnoreCase(message, "hash value is not an integer")
                || StrUtil.containsIgnoreCase(message, "ERR hash value is not an integer");
    }

    private String buildLikedKey(Long userId) {
        return LIKED_KEY_PREFIX + userId;
    }
}
