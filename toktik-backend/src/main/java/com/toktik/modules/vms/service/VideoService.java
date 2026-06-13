package com.toktik.modules.vms.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.toktik.modules.vms.dto.VideoView;
import com.toktik.modules.vms.model.Video;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 视频管理Service接口
 */
public interface VideoService extends IService<Video> {
    // 推荐接口保留实体返回，兼容后台或测试直接核对数据库字段的场景。
    List<Video> recommend(Long userId);
    // 前端刷视频只消费视图对象，统一在服务层抹平 Long 精度、URL 和点赞态这些展示细节。
    List<VideoView> recommendViews(Long userId);
    // 点赞采用“开关”语义，前端重复点击不需要自己判断当前是否已点赞。
    String toggleLike(Long userId, Long videoId);
    // 返回最新视图对象，保证点赞数和点赞状态在按钮动画后立刻和后端一致。
    VideoView toggleLikeView(Long userId, Long videoId);
    // 发布入口把文件、标题和真实登录用户绑定，阻断前端伪造作者 ID。
    Video create(MultipartFile file, String title, Long userId);
    // 发布后直接返回前端可渲染模型，减少页面再查一次详情的等待。
    VideoView createView(MultipartFile file, String title, Long userId);
    // 我的作品分页留在服务层兜底，Controller 不承担分页默认值和权限边界。
    Page<Video> listUserVideos(Long userId, Integer pageSize, Integer pageNum);
    // 前端列表使用视图分页，避免把数据库状态码和物理存储路径裸露到组件里。
    Page<VideoView> listUserVideoViews(Long userId, Integer pageSize, Integer pageNum);
    // 观看记录是推荐去重的核心信号，单独抽成接口方便播放器切换时轻量上报。
    void recordView(Long userId, Long videoId);
    // 删除必须同时带视频 ID 和当前用户 ID，服务层最终确认作品归属后才允许逻辑删除。
    void delete(Long videoId, Long userId);
    // 注销用户时批量清理作品，避免账号消失后公开视频继续残留在推荐流。
    void deleteByUserId(Long userId);
}
