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
 * 视频点赞关联表实体类
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("video_like")
@ApiModel(value="VideoLike对象", description="视频点赞关联表")
public class VideoLike implements Serializable {

    private static final long serialVersionUID=1L;

    @TableId(value = "id", type = IdType.AUTO)
    // 点赞记录主键给前端时保持字符串形态，和视频、用户 ID 的精度策略一致。
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    // 点赞必须绑定真实用户，服务层从安全上下文传入 userId，前端不能代替别人点赞。
    @JsonSerialize(using = ToStringSerializer.class)
    @ApiModelProperty(value = "点赞用户ID")
    private Long userId;

    // userId + videoId 构成业务上的唯一点赞关系，用来支撑“再点一次取消”的开关语义。
    @JsonSerialize(using = ToStringSerializer.class)
    @ApiModelProperty(value = "被点赞视频ID")
    private Long videoId;

    @TableField("create_time")
    @ApiModelProperty(value = "点赞时间")
    private Date createTime;

}
