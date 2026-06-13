package com.toktik.modules.vms.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.toktik.common.api.ResultCode;
import com.toktik.common.exception.ApiException;
import com.toktik.modules.user.mapper.UserMapper;
import com.toktik.modules.user.model.User;
import com.toktik.modules.vms.dto.VideoView;
import com.toktik.modules.vms.mapper.VideoMapper;
import com.toktik.modules.vms.model.Video;
import com.toktik.modules.vms.model.VideoHistory;
import com.toktik.modules.vms.model.VideoLike;
import com.toktik.modules.vms.service.VideoHistoryService;
import com.toktik.modules.vms.service.VideoLikeService;
import com.toktik.modules.vms.service.VideoService;
import com.toktik.modules.vms.service.VideoTranscodeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * 视频管理Service实现类
 */
@Service
public class VideoServiceImpl extends ServiceImpl<VideoMapper, Video> implements VideoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(VideoServiceImpl.class);

    private static final int VIDEO_STATUS_TRANSCODING = 0;

    private static final int VIDEO_STATUS_READY = 1;

    private static final int NOT_DELETED = 0;

    private static final int DELETED = 1;

    private static final String TRANSCODING_VIDEO_URL = "/uploads/videos/transcoding.mp4";

    @Autowired
    private VideoLikeService videoLikeService;

    @Autowired
    private VideoHistoryService videoHistoryService;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private VideoTranscodeService videoTranscodeService;

    @Autowired
    private VideoTranscodeTaskService videoTranscodeTaskService;

    @Autowired
    private VideoWatchCacheService videoWatchCacheService;

    @Autowired
    private VideoLikeCacheService videoLikeCacheService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Video> recommend(Long userId) {
        List<Long> watchedVideoIds = new ArrayList<>();
        if (userId != null && userId > 0) {
            // 性能优先：推荐流高频读取已看黑名单，先走 Redis Set 减轻 MySQL 历史表压力
            watchedVideoIds = videoWatchCacheService.getWatchedVideoIds(userId);
            if (watchedVideoIds.isEmpty()) {
                // 可靠兜底：Redis 冷启动或过期时回源 MySQL，保证“看过不再推”的业务语义不丢
                LambdaQueryWrapper<VideoHistory> historyWrapper = new LambdaQueryWrapper<>();
                historyWrapper.eq(VideoHistory::getUserId, userId);
                List<VideoHistory> historyList = videoHistoryService.list(historyWrapper);
                watchedVideoIds = historyList.stream()
                        .map(VideoHistory::getVideoId)
                        .collect(Collectors.toList());
                // 回填缓存让下一次推荐命中 Redis，形成持久化与高性能缓存的闭环
                videoWatchCacheService.warmUpWatchedVideoIds(userId, watchedVideoIds);
            }
        }

        // 推荐查询只关心已通过转码、未软删、未看过的视频，排序交给数据库索引完成
        QueryWrapper<Video> videoWrapper = buildRecommendVideoWrapper(watchedVideoIds);
        return list(videoWrapper);
    }

    @Override
    public List<VideoView> recommendViews(Long userId) {
        return buildVideoViews(recommend(userId), userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String toggleLike(Long userId, Long videoId) {
        LambdaQueryWrapper<VideoLike> wrapper = new LambdaQueryWrapper<>();
        // 点赞关系以 userId + videoId 定位，保证同一用户对同一视频只有一个状态位
        wrapper.eq(VideoLike::getUserId, userId)
                .eq(VideoLike::getVideoId, videoId);
        VideoLike existingLike = videoLikeService.getOne(wrapper);
        Video video = getById(videoId);
        if (video == null || Integer.valueOf(DELETED).equals(video.getIsDeleted())) {
            // 已软删视频不允许继续互动，避免推荐外的旧链接继续污染点赞计数
            throw new ApiException("视频不存在");
        }

        if (existingLike == null) {
            // 新点赞只写明细表和 Redis，主表 likes_count 交给定时对账，避免爆款视频行锁互斥。
            VideoLike videoLike = new VideoLike();
            videoLike.setUserId(userId);
            videoLike.setVideoId(videoId);
            videoLike.setCreateTime(new Date());
            try {
                videoLikeService.save(videoLike);
            } catch (DuplicateKeyException e) {
                // uk_user_video 是最终幂等底座，并发重复点赞到这里视为已经成功。
                LOGGER.warn("重复点赞被唯一索引拦截: userId={}, videoId={}", userId, videoId);
                videoLikeCacheService.recordLikedStateOnly(userId, videoId);
                return "点赞成功";
            }
            videoLikeCacheService.recordLikeCreated(userId, videoId, video.getLikesCount());
            return "点赞成功";
        }
        // 再点一次即取消点赞，状态机语义与短视频 App 的心形按钮保持一致
        videoLikeService.removeById(existingLike.getId());
        videoLikeCacheService.recordLikeRemoved(userId, videoId, video.getLikesCount());
        return "取消点赞";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public VideoView toggleLikeView(Long userId, Long videoId) {
        toggleLike(userId, videoId);
        Video video = getById(videoId);
        // 直接返回聚合视图，前端无需再二次拉取点赞数和 liked 状态
        return buildVideoViews(List.of(video), userId).get(0);
    }

    @Override
    public Video create(MultipartFile file, String title, Long userId) {
        // 原文件先暂存到系统临时目录，HTTP 线程只承担接收和落库，不等待重编码完成
        File sourceFile = videoTranscodeService.saveOriginalFile(file);
        Video video = new Video();
        video.setUserId(userId);
        video.setTitle(title);
        // 转码中占位 URL 让前端能立即拿到资源记录，同时不进入推荐流
        video.setVideoUrl(TRANSCODING_VIDEO_URL);
        video.setCoverUrl(null);
        video.setLikesCount(0);
        video.setStatus(VIDEO_STATUS_TRANSCODING);
        video.setCreateTime(new Date());
        video.setIsDeleted(NOT_DELETED);
        save(video);
        // 后台线程池负责 720P 压缩、H.264 重编码和第 1 秒封面抽取，避免阻塞上传请求
        videoTranscodeTaskService.submit(video, sourceFile);

        return video;
    }

    @Override
    public VideoView createView(MultipartFile file, String title, Long userId) {
        Video video = create(file, title, userId);
        return buildVideoViews(List.of(video), userId).get(0);
    }

    @Override
    public Page<Video> listUserVideos(Long userId, Integer pageSize, Integer pageNum) {
        // 我的作品走服务端分页，避免前端一次性拉全量视频导致移动端首屏变慢
        Page<Video> page = new Page<>(pageNum, pageSize);
        QueryWrapper<Video> wrapper = buildUserVideosWrapper(userId);
        return page(page, wrapper);
    }

    @Override
    public Page<VideoView> listUserVideoViews(Long userId, Integer pageSize, Integer pageNum) {
        Page<Video> videoPage = listUserVideos(userId, pageSize, pageNum);
        Page<VideoView> viewPage = new Page<>(videoPage.getCurrent(), videoPage.getSize(), videoPage.getTotal());
        viewPage.setRecords(buildVideoViews(videoPage.getRecords(), userId));
        return viewPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recordView(Long userId, Long videoId) {
        if (userId == null || userId == 0) {
            throw new ApiException(ResultCode.UNAUTHORIZED);
        }
        Video video = getById(videoId);
        if (video == null || Integer.valueOf(DELETED).equals(video.getIsDeleted())) {
            throw new ApiException("视频不存在");
        }
        LambdaQueryWrapper<VideoHistory> wrapper = new LambdaQueryWrapper<>();
        // 历史表先查重，避免连续切回同一视频时重复写入膨胀
        wrapper.eq(VideoHistory::getUserId, userId)
                .eq(VideoHistory::getVideoId, videoId);
        if (videoHistoryService.count(wrapper) > 0) {
            return;
        }
        VideoHistory history = new VideoHistory();
        history.setUserId(userId);
        history.setVideoId(videoId);
        history.setCreateTime(new Date());
        videoHistoryService.save(history);
        // Redis Set 同步追加已看 ID，让下一次推荐在缓存层就能完成去重
        videoWatchCacheService.recordWatchedVideo(userId, videoId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long videoId, Long userId) {
        Video video = getById(videoId);
        if (video == null || Integer.valueOf(DELETED).equals(video.getIsDeleted())) {
            throw new ApiException("视频不存在");
        }
        if (!video.getUserId().equals(userId)) {
            // 垂直越权防线：视频归属必须与 JWT UID 一致，不能靠前端隐藏删除按钮
            throw new ApiException(ResultCode.FORBIDDEN, "您无权删除他人发布的视频");
        }
        // 删除作品时先清理互动关系，避免软删视频继续占用点赞和历史表空间
        LambdaQueryWrapper<VideoLike> likeWrapper = new LambdaQueryWrapper<>();
        likeWrapper.eq(VideoLike::getVideoId, videoId);
        List<Long> likedUserIds = videoLikeService.list(likeWrapper).stream()
                .map(VideoLike::getUserId)
                .collect(Collectors.toList());
        videoLikeService.remove(likeWrapper);
        videoLikeCacheService.evictVideoFromUsers(likedUserIds, videoId);
        videoLikeCacheService.evictVideoCounter(videoId);
        LambdaQueryWrapper<VideoHistory> historyWrapper = new LambdaQueryWrapper<>();
        historyWrapper.eq(VideoHistory::getVideoId, videoId);
        List<Long> watchedUserIds = videoHistoryService.list(historyWrapper).stream()
                .map(VideoHistory::getUserId)
                .collect(Collectors.toList());
        videoHistoryService.remove(historyWrapper);
        videoWatchCacheService.evictVideoFromUsers(watchedUserIds, videoId);
        Video deletedVideo = new Video();
        deletedVideo.setId(videoId);
        deletedVideo.setIsDeleted(DELETED);
        updateById(deletedVideo);
        // 数据库保留审计痕迹，物理大文件异步删除，兼顾可追溯和磁盘整洁
        deleteMediaFilesAsync(video.getVideoUrl(), video.getCoverUrl());
        LOGGER.info("用户[{}]删除了视频[{}]", userId, videoId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteByUserId(Long userId) {
        LambdaQueryWrapper<Video> wrapper = new LambdaQueryWrapper<>();
        // 注销账号时只处理仍可见作品，避免重复扫描已软删视频
        wrapper.eq(Video::getUserId, userId)
                .eq(Video::getIsDeleted, NOT_DELETED);
        List<Video> videoList = list(wrapper);
        for (Video video : videoList) {
            // 用户级删除复用同样的级联清理策略，防止注销后推荐流残留孤儿视频
            LambdaQueryWrapper<VideoLike> likeWrapper = new LambdaQueryWrapper<>();
            likeWrapper.eq(VideoLike::getVideoId, video.getId());
            List<Long> likedUserIds = videoLikeService.list(likeWrapper).stream()
                    .map(VideoLike::getUserId)
                    .collect(Collectors.toList());
            videoLikeService.remove(likeWrapper);
            videoLikeCacheService.evictVideoFromUsers(likedUserIds, video.getId());
            videoLikeCacheService.evictVideoCounter(video.getId());

            LambdaQueryWrapper<VideoHistory> historyWrapper = new LambdaQueryWrapper<>();
            historyWrapper.eq(VideoHistory::getVideoId, video.getId());
            List<Long> watchedUserIds = videoHistoryService.list(historyWrapper).stream()
                    .map(VideoHistory::getUserId)
                    .collect(Collectors.toList());
            videoHistoryService.remove(historyWrapper);
            videoWatchCacheService.evictVideoFromUsers(watchedUserIds, video.getId());

            deleteMediaFilesAsync(video.getVideoUrl(), video.getCoverUrl());
        }
        Video deletedVideo = new Video();
        deletedVideo.setIsDeleted(DELETED);
        update(deletedVideo, wrapper);
    }

    private void deleteMediaFilesAsync(String videoUrl, String coverUrl) {
        // 文件删除放到异步任务，避免删除大文件拖慢用户删除/注销接口响应
        CompletableFuture.runAsync(() -> {
            deleteMediaFileQuietly(videoUrl);
            deleteMediaFileQuietly(coverUrl);
        });
    }

    private void deleteMediaFileQuietly(String mediaUrl) {
        if (StrUtil.isBlank(mediaUrl)) {
            return;
        }
        // 数据库存相对 URL，删除时映射回项目根目录下的 uploads 物理路径
        String relativePath = mediaUrl.startsWith("/") ? mediaUrl.substring(1) : mediaUrl;
        Path filePath = Path.of(System.getProperty("user.dir"), relativePath);
        try {
            Files.deleteIfExists(filePath);
        } catch (IOException e) {
            LOGGER.warn("本地多媒体文件删除失败: {}", filePath, e);
        }
    }

    QueryWrapper<Video> buildRecommendVideoWrapper(List<Long> watchedVideoIds) {
        QueryWrapper<Video> videoWrapper = new QueryWrapper<>();
        videoWrapper.lambda()
                // 双重初筛：只把转码完成且未逻辑删除的视频交给前端播放器
                .eq(Video::getStatus, VIDEO_STATUS_READY)
                .eq(Video::getIsDeleted, NOT_DELETED);
        if (!watchedVideoIds.isEmpty()) {
            // 已看黑名单由 Redis/MySQL 提供，数据库 notIn 保证同一用户滑动后不重复推荐
            videoWrapper.notIn("id", watchedVideoIds);
        }
        // 先按点赞热度满足评分要求，再按发布时间保证同热度下新内容靠前
        videoWrapper.orderByDesc("likes_count")
                .orderByDesc("create_time");
        // 推荐流单次截断 20 条，控制移动端首屏和数据库排序成本
        videoWrapper.last("LIMIT 20");
        return videoWrapper;
    }

    QueryWrapper<Video> buildUserVideosWrapper(Long userId) {
        QueryWrapper<Video> wrapper = new QueryWrapper<>();
        wrapper.lambda()
                // 作品中心只看自己的成品视频，转码中/失败/软删视频都不出现在管理页
                .eq(Video::getUserId, userId)
                .eq(Video::getStatus, VIDEO_STATUS_READY)
                .eq(Video::getIsDeleted, NOT_DELETED);
        wrapper.orderByDesc("create_time");
        return wrapper;
    }

    List<VideoView> buildVideoViews(List<Video> videoList, Long currentUserId) {
        if (videoList == null || videoList.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> userIds = videoList.stream()
                .map(Video::getUserId)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, User> userMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (User user : userMapper.selectBatchIds(userIds)) {
                // 作者已注销时隐藏其作品，避免前端展示不可追溯的用户资料
                if (!Integer.valueOf(DELETED).equals(user.getIsDeleted())) {
                    userMap.put(user.getId(), user);
                }
            }
        }

        Set<Long> likedVideoIds = new HashSet<>();
        if (currentUserId != null && currentUserId > 0) {
            // 一次性批量查点赞态，避免前端列表每个视频都单独问后端
            List<Long> videoIds = videoList.stream()
                    .map(Video::getId)
                    .collect(Collectors.toList());
            if (videoLikeCacheService != null && videoLikeCacheService.hasUserLikeCache(currentUserId)) {
                // 用户点赞 Set 存在时直接 O(1) 探测，推荐流不再为每个视频回查 video_like。
                likedVideoIds = videoLikeCacheService.getLikedVideoIds(currentUserId, videoIds);
            } else {
                // 缓存冷启动时回源 MySQL 真理表，并把真实点赞集合回填 Redis。
                LambdaQueryWrapper<VideoLike> likeWrapper = new LambdaQueryWrapper<>();
                likeWrapper.eq(VideoLike::getUserId, currentUserId)
                        .in(VideoLike::getVideoId, videoIds);
                likedVideoIds = videoLikeService.list(likeWrapper).stream()
                        .map(VideoLike::getVideoId)
                        .collect(Collectors.toSet());
                if (videoLikeCacheService != null) {
                    videoLikeCacheService.warmUpUserLikes(currentUserId, likedVideoIds);
                }
            }
        }

        Set<Long> finalLikedVideoIds = likedVideoIds;
        return videoList.stream()
                // 用户软删过滤在聚合层兜底，防止旧视频记录绕过作者状态检查
                .filter(video -> userMap.containsKey(video.getUserId()))
                .map(video -> buildVideoView(video, userMap.get(video.getUserId()), currentUserId, finalLikedVideoIds))
                .collect(Collectors.toList());
    }

    private VideoView buildVideoView(Video video, User user, Long currentUserId, Set<Long> likedVideoIds) {
        VideoView view = new VideoView();
        view.setId(video.getId());
        view.setUserId(video.getUserId());
        view.setTitle(video.getTitle());
        view.setVideoUrl(video.getVideoUrl());
        view.setCoverUrl(video.getCoverUrl());
        // 前端展示优先使用 Redis 热点计数，Hash 缺失时才退回 MySQL 主表冗余值。
        Integer likesCount = videoLikeCacheService == null
                ? video.getLikesCount()
                : videoLikeCacheService.resolveLikesCount(video.getId(), video.getLikesCount());
        view.setLikesCount(likesCount);
        view.setStatus(video.getStatus());
        view.setCreateTime(video.getCreateTime());
        if (user != null) {
            view.setUsername(StrUtil.blankToDefault(user.getNickname(), user.getUsername()));
            view.setAvatar(user.getAvatar());
        }
        view.setLiked(likedVideoIds.contains(video.getId()));
        view.setOwnedByMe(currentUserId != null && currentUserId > 0 && currentUserId.equals(video.getUserId()));
        return view;
    }
}
