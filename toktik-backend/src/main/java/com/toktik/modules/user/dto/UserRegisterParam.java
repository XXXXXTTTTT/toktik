package com.toktik.modules.user.dto;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotEmpty;

/**
 * 用户注册参数
 */
@Data
public class UserRegisterParam {
    @NotEmpty
    // 注册只收账号名，个人资料由后端兜底，避免用户创建阶段字段过宽
    @ApiModelProperty(value = "用户名", required = true)
    private String username;

    @NotEmpty
    // 密码只在请求内短暂停留，落库前会被 BCrypt 转成密文
    @ApiModelProperty(value = "密码", required = true)
    private String password;
}
