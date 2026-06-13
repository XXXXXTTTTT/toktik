package com.toktik.modules.user.dto;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotEmpty;

/**
 * 用户注销二次验密参数
 */
@Data
public class UserDeleteParam {

    // 注销必须二次输入当前密码，避免已登录设备或被窃取 Token 直接删号。
    @NotEmpty
    @ApiModelProperty(value = "当前账号密码", required = true)
    private String password;
}
