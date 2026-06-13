package com.toktik.modules.user.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 用户实体
 */
@Data
@TableName("user")
@ApiModel(value = "User对象", description = "TokTik用户基础信息表")
public class User implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    // 用户 ID 以字符串给前端，统一规避浏览器 Number 对 64 位主键的精度损失。
    @JsonSerialize(using = ToStringSerializer.class)
    @ApiModelProperty(value = "用户唯一主键ID")
    private Long id;

    @ApiModelProperty(value = "登录用户名")
    private String username;

    // 数据库只保存 BCrypt 密文，注销二次验密也通过 passwordEncoder.matches 做强校验。
    @ApiModelProperty(value = "密码密文")
    private String password;

    @ApiModelProperty(value = "用户昵称")
    private String nickname;

    @ApiModelProperty(value = "用户头像URL")
    private String avatar;

    @ApiModelProperty(value = "邮箱")
    private String email;

    @TableField("create_time")
    @ApiModelProperty(value = "注册时间")
    private Date createTime;

    @TableField("last_login_time")
    // 登录时间便于答辩展示账号系统具备基础审计能力。
    @ApiModelProperty(value = "最后登录时间")
    private Date lastLoginTime;

    @TableField("is_deleted")
    // 用户注销同样走逻辑删除，避免历史视频、点赞、观看记录出现孤儿数据。
    @ApiModelProperty(value = "逻辑删除标记: 0-未删除, 1-已删除")
    private Integer isDeleted;
}
