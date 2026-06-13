package com.toktik.modules.vms.task;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.toktik.modules.vms.mapper.VideoLikeMapper;
import com.toktik.modules.vms.mapper.VideoMapper;
import com.toktik.modules.vms.model.Video;
import com.toktik.modules.vms.model.VideoLike;
import com.toktik.modules.vms.service.impl.VideoLikeCacheService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * 点赞计数自愈对账任务：Redis 承接高频点击，MySQL 明细表每 10 秒校准主表热度。
 */
@Component
@EnableScheduling
public class VideoLikesSyncTask {

    private static final Logger LOGGER = LoggerFactory.getLogger(VideoLikesSyncTask.class);

    private static final int DELETED = 1;

    private static final int NOT_DELETED = 0;

    private static final int VIDEO_STATUS_READY = 1;

    private final RedisTemplate<String, Object> redisTemplate;

    private final VideoMapper videoMapper;

    private final VideoLikeMapper videoLikeMapper;

    public VideoLikesSyncTask(RedisTemplate<String, Object> redisTemplate,
                              VideoMapper videoMapper,
                              VideoLikeMapper videoLikeMapper) {
        this.redisTemplate = redisTemplate;
        this.videoMapper = videoMapper;
        this.videoLikeMapper = videoLikeMapper;
    }

    @Scheduled(cron = "0/10 * * * * ?")
    @Transactional(rollbackFor = Exception.class)
    public void syncLikesCount() {
        Set<Object> activeVideoIds;
        try {
            // 只扫描最近发生过点赞波动的 Hash 字段，避免全量视频表被定时任务反复打穿。
            activeVideoIds = redisTemplate.opsForHash().keys(VideoLikeCacheService.LIKES_COUNTER_KEY);
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            // Redis 命令级异常和连接异常都只影响本轮缓存对账，不能把定时任务线程打死。
            LOGGER.warn("读取视频点赞 Redis 活跃集合失败，本轮跳过", e);
            return;
        }
        if (activeVideoIds == null || activeVideoIds.isEmpty()) {
            // Redis 重启或 Hash 被清空时，从 MySQL 可见视频回源一轮，把内存热度重新拉起来。
            rebuildCounterFromVisibleVideos();
            return;
        }
        for (Object rawVideoId : activeVideoIds) {
            Long videoId = toLong(rawVideoId);
            if (videoId == null || videoId <= 0) {
                continue;
            }
            syncOneVideo(videoId);
        }
    }

    private void rebuildCounterFromVisibleVideos() {
        LambdaQueryWrapper<Video> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Video::getStatus, VIDEO_STATUS_READY)
                .eq(Video::getIsDeleted, NOT_DELETED);
        for (Video video : videoMapper.selectList(wrapper)) {
            syncOneVideo(video.getId());
        }
    }

    private void syncOneVideo(Long videoId) {
        Video currentVideo = videoMapper.selectById(videoId);
        if (currentVideo == null || Integer.valueOf(DELETED).equals(currentVideo.getIsDeleted())) {
            // 软删视频不再需要热度缓存，删除 Hash 字段防止推荐流读到脏热度。
            deleteRedisCounterField(videoId);
            return;
        }
        Long trueLikesCount = videoLikeMapper.selectCount(
                new QueryWrapper<VideoLike>().eq("video_id", videoId)
        );
        Video patchedVideo = new Video();
        patchedVideo.setId(videoId);
        patchedVideo.setLikesCount(trueLikesCount.intValue());
        // 主表只在对账任务中被覆盖，点击热路径不再争抢同一行锁。
        videoMapper.updateById(patchedVideo);
        // 反向刷新 Redis Hash，让前端展示值与 MySQL 明细真值在一个周期内收敛。
        refreshRedisCounterField(videoId, trueLikesCount);
    }

    private void deleteRedisCounterField(Long videoId) {
        try {
            redisTemplate.opsForHash().delete(VideoLikeCacheService.LIKES_COUNTER_KEY, String.valueOf(videoId));
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            // MySQL 已经判定视频不可见，缓存清理失败留给下一轮或人工 DEL，不影响主数据正确性。
            LOGGER.warn("清理软删视频点赞 Redis Hash 字段失败: videoId={}", videoId, e);
        }
    }

    private void refreshRedisCounterField(Long videoId, Long trueLikesCount) {
        try {
            redisTemplate.opsForHash().put(
                    VideoLikeCacheService.LIKES_COUNTER_KEY,
                    String.valueOf(videoId),
                    String.valueOf(trueLikesCount)
            );
        } catch (DataAccessException | io.lettuce.core.RedisException e) {
            // 主表已按明细真值修正，Redis 回写失败只会短暂影响展示热度，由后续点击自愈或下轮任务修复。
            LOGGER.warn("刷新视频点赞 Redis Hash 字段失败: videoId={}", videoId, e);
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
                LOGGER.warn("点赞计数 Hash 中出现异常 videoId: {}", stringValue);
            }
        }
        return null;
    }
}
