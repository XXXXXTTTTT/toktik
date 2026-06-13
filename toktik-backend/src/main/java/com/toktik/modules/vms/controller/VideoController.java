package com.toktik.modules.vms.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.toktik.common.api.CommonPage;
import com.toktik.common.api.CommonResult;
import com.toktik.domain.UserDetailsInfo;
import com.toktik.modules.vms.dto.VideoView;
import com.toktik.modules.vms.model.Video;
import com.toktik.modules.vms.service.VideoService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.constraints.NotBlank;
import java.util.List;

/**
 * 视频管理Controller
 */
@RestController
@Api(tags = "VideoController")
@Tag(name = "VideoController", description = "视频管理")
@RequestMapping("/video")
public class VideoController {

    @Autowired
    private VideoService videoService;

    /**
     * 从 SecurityContextHolder 中获取当前登录用户ID
     * 未登录返回 0
     */
    private Long getCurrentUserId() {
        // 核心防线：UID 只能来自 JWT 上下文，不能由前端参数决定资源归属
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserDetailsInfo) {
            UserDetailsInfo userDetails = (UserDetailsInfo) authentication.getPrincipal();
            return userDetails.getUser().getId();
        }
        return 0L;
    }

    @ApiOperation("视频推荐主页Feed流")
    @GetMapping("/recommend")
    public CommonResult<List<VideoView>> recommend() {
        Long userId = getCurrentUserId();
        // 推荐流允许匿名访问；登录用户会额外带入已看去重和点赞态
        List<VideoView> videoList = videoService.recommendViews(userId);
        return CommonResult.success(videoList);
    }

    @ApiOperation("视频点赞/取消点赞")
    @PostMapping("/like/{id}")
    public CommonResult<VideoView> toggleLike(@PathVariable("id") Long videoId) {
        Long userId = getCurrentUserId();
        if (userId == 0) {
            return CommonResult.unauthorized(null);
        }
        // 点赞由后端根据当前 UID 切换状态，避免前端提交 liked 字段造成计数漂移
        VideoView result = videoService.toggleLikeView(userId, videoId);
        return CommonResult.success(result);
    }

    @ApiOperation("发布视频")
    @PostMapping(value = "/create", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CommonResult<VideoView> create(
                                      @RequestPart("file") MultipartFile file,
                                      @ApiParam(value = "视频标题", required = true)
                                      @NotBlank @RequestParam(value = "title", required = true) String title) {
        Long userId = getCurrentUserId();
        if (userId == 0) {
            return CommonResult.unauthorized(null);
        }
        // 标题走 Query、文件走 multipart body，严格对齐 Swagger 和前端 FormData 联调格式
        VideoView video = videoService.createView(file, title, userId);
        return CommonResult.success(video);
    }

    @ApiOperation("查看我的视频（分页处理）")
    @GetMapping("/list")
    public CommonResult<CommonPage<VideoView>> list(@ApiParam(value = "每页数量", required = false)
                                                    @RequestParam(value = "pageSize", required = false, defaultValue = "10") Integer pageSize,
                                                    @ApiParam(value = "页码", required = false)
                                                    @RequestParam(value = "pageNum", required = false, defaultValue = "1") Integer pageNum) {
        Long userId = getCurrentUserId();
        if (userId == 0) {
            return CommonResult.unauthorized(null);
        }
        // 分页参数允许缺省，Swagger 调试和前端首次进入页面都能自动回落到第一页
        Page<VideoView> videoPage = videoService.listUserVideoViews(userId, pageSize, pageNum);
        return CommonResult.success(CommonPage.restPage(videoPage));
    }

    @ApiOperation("记录当前登录用户已观看视频")
    @PostMapping("/view/{id}")
    public CommonResult<String> recordView(@PathVariable("id") Long videoId) {
        Long userId = getCurrentUserId();
        if (userId == 0) {
            return CommonResult.unauthorized(null);
        }
        // 观看历史在真正切到该视频时写入，避免一次拉取推荐列表就把全部视频误判为已看
        videoService.recordView(userId, videoId);
        return CommonResult.success("观看历史已记录");
    }

    @ApiOperation("删除我的视频（严格垂直权限控制）")
    @PostMapping("/delete/{id}")
    public CommonResult<String> delete(@PathVariable("id") Long videoId) {
        Long userId = getCurrentUserId();
        if (userId == 0) {
            return CommonResult.unauthorized(null);
        }
        // 删除操作在 Service 再做所有权校验，前端隐藏按钮不能替代后端防越权
        videoService.delete(videoId, userId);
        return CommonResult.success("删除成功");
    }

}
