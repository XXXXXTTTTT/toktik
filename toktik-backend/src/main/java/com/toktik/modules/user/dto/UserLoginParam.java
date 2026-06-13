package com.toktik.modules.user.dto;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotEmpty;

/**
 * 用户登录参数
 */
@Data
public class UserLoginParam {
    // 登录 DTO 只保留账号和密码，避免前端把昵称、头像等注册字段混进鉴权流程。
    @NotEmpty
    @ApiModelProperty(value = "用户名", required = true)
    private String username;

    // 密码只在登录请求中短暂出现，后端立即交给 BCrypt 比对，不向日志输出明文。
    @NotEmpty
    @ApiModelProperty(value = "密码", required = true)
    private String password;
}
