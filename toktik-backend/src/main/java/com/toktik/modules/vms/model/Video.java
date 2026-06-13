package com.toktik.modules.vms.model;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.TableId;
import java.io.Serializable;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 短视频主表实体类
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("video")
@ApiModel(value="Video对象", description="短视频主表")
public class Video implements Serializable {

    private static final long serialVersionUID=1L;

    @TableId(value = "id", type = IdType.AUTO)
    // 后端主动把 Long 主键序列化成字符串，避免前端 JS 解析 64 位 ID 时丢精度。
    @JsonSerialize(using = ToStringSerializer.class)
    @ApiModelProperty(value = "视频主键ID")
    private Long id;

    // 作者 ID 同样按字符串输出，前端只展示和传回，不参与身份判定。
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField("user_id")
    @ApiModelProperty(value = "发布该视频的用户ID")
    private Long userId;

    @ApiModelProperty(value = "视频标题/描述")
    private String title;

    @ApiModelProperty(value = "视频文件存储或播放的URL")
    private String videoUrl;

    @ApiModelProperty(value = "视频封面图URL")
    private String coverUrl;

    // 推荐页按点赞热度排序，这个冗余计数字段避免每次刷流都聚合点赞表。
    @ApiModelProperty(value = "点赞总数，用于推荐热度排序")
    private Integer likesCount;

    // 只有 status=1 的视频进入推荐，转码中和失败视频不会把坏资源暴露给播放器。
    @ApiModelProperty(value = "视频状态: 0-转码中, 1-播放就绪, 2-转码失败")
    private Integer status;

    @TableField("create_time")
    @ApiModelProperty(value = "发布时间")
    private Date createTime;

    @TableField("is_deleted")
    // 删除采用逻辑标记，答辩可回溯操作历史，也避免误删物理文件后难以恢复。
    @ApiModelProperty(value = "逻辑删除标记: 0-未删除, 1-已删除")
    private Integer isDeleted;

}
