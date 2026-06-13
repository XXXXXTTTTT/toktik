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
 * 视频播放历史表实体类（用于推荐去重）
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("video_history")
@ApiModel(value="VideoHistory对象", description="视频播放历史表（用于推荐去重）")
public class VideoHistory implements Serializable {

    private static final long serialVersionUID=1L;

    @TableId(value = "id", type = IdType.AUTO)
    // 历史表主键仍按字符串输出，保持所有对外 ID 的前端精度策略一致。
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    // 历史记录按用户隔离，推荐去重时只排除当前账号看过的视频。
    @JsonSerialize(using = ToStringSerializer.class)
    @ApiModelProperty(value = "观看用户ID")
    private Long userId;

    // 已看视频既落库也写 Redis Set，兼顾可追溯和刷流时的快速排除。
    @JsonSerialize(using = ToStringSerializer.class)
    @ApiModelProperty(value = "已看视频ID")
    private Long videoId;

    @TableField("create_time")
    @ApiModelProperty(value = "观看时间")
    private Date createTime;

}
