package com.toktik.modules.vms.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.Date;

/**
 * 前端短视频展示视图
 */
@Data
@ApiModel(value = "VideoView对象", description = "前端短视频展示视图")
public class VideoView {

    @JsonSerialize(using = ToStringSerializer.class)
    // 64 位 ID 返回字符串，前端不会因 JS Number 精度限制丢失主键
    @ApiModelProperty(value = "视频主键ID")
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    // 作者 ID 同样转字符串，点赞和删除等前端判断不受大整数影响
    @ApiModelProperty(value = "发布该视频的用户ID")
    private Long userId;

    @ApiModelProperty(value = "视频标题/描述")
    private String title;

    @ApiModelProperty(value = "视频文件播放URL")
    private String videoUrl;

    @ApiModelProperty(value = "视频封面图URL")
    private String coverUrl;

    @ApiModelProperty(value = "点赞总数")
    private Integer likesCount;

    @ApiModelProperty(value = "视频状态: 0-转码中, 1-播放就绪, 2-转码失败")
    private Integer status;

    @ApiModelProperty(value = "发布时间")
    private Date createTime;

    @ApiModelProperty(value = "作者展示名称")
    private String username;

    @ApiModelProperty(value = "作者头像URL")
    private String avatar;

    // 前端心形按钮直接使用该状态，不需要额外查询 video_like
    @ApiModelProperty(value = "当前用户是否已点赞")
    private Boolean liked;

    // 前端据此展示删除入口，后端仍会再次做所有权校验
    @ApiModelProperty(value = "当前用户是否为视频作者")
    private Boolean ownedByMe;
}
