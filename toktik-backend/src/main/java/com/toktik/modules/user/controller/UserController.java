package com.toktik.modules.user.controller;

import com.toktik.common.api.CommonResult;
import com.toktik.domain.UserDetailsInfo;
import com.toktik.modules.user.dto.UserDeleteParam;
import com.toktik.modules.user.dto.UserLoginParam;
import com.toktik.modules.user.dto.UserRegisterParam;
import com.toktik.modules.user.model.User;
import com.toktik.modules.user.service.UserService;
import com.toktik.security.service.JwtTokenBlacklistService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;

/**
 * 用户认证控制器
 */
@RestController
@Api(tags = "UserController")
@Tag(name = "UserController", description = "用户认证管理")
@RequestMapping("/user")
public class UserController {
    @Value("${jwt.tokenHead}")
    private String tokenHead;

    @Autowired
    private UserService userService;

    @Autowired
    private JwtTokenBlacklistService jwtTokenBlacklistService;

    private Long getCurrentUserId() {
        // 账号相关敏感操作只信任 JWT 解析出的 UID，不允许前端在 Body 中传用户 ID
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserDetailsInfo) {
            UserDetailsInfo userDetails = (UserDetailsInfo) authentication.getPrincipal();
            return userDetails.getUser().getId();
        }
        return 0L;
    }

    @ApiOperation(value = "用户注册")
    @PostMapping("/register")
    public CommonResult<User> register(@Validated @RequestBody UserRegisterParam registerParam) {
        // 注册 DTO 只保留登录凭证，昵称头像由后端兜底，减少前端伪造资料字段的入口
        User user = userService.register(registerParam);
        if (user == null) {
            return CommonResult.failed("用户名已存在");
        }
        return CommonResult.success(user);
    }

    @ApiOperation(value = "登录以后返回token")
    @PostMapping("/login")
    public CommonResult<Map<String, String>> login(@Validated @RequestBody UserLoginParam loginParam) {
        String token = userService.login(loginParam.getUsername(), loginParam.getPassword());
        Map<String, String> tokenMap = new HashMap<>();
        // tokenHead 一并返回，前端不硬编码 Bearer 规则，便于后端统一调整认证前缀
        tokenMap.put("token", token);
        tokenMap.put("tokenHead", tokenHead);
        return CommonResult.success(tokenMap);
    }

    @ApiOperation(value = "退出登录")
    @PostMapping("/logout")
    public CommonResult<Object> logout(HttpServletRequest request) {
        // 无状态 JWT 默认不能主动销毁，退出时写 Redis 黑名单补上服务端失效能力
        jwtTokenBlacklistService.blacklistByAuthorizationHeader(request.getHeader("Authorization"));
        userService.logout();
        return CommonResult.success(null, "退出成功");
    }

    @ApiOperation(value = "注销账号")
    @PostMapping("/delete")
    public CommonResult<Object> delete(@Validated @RequestBody UserDeleteParam deleteParam, HttpServletRequest request) {
        Long userId = getCurrentUserId();
        if (userId == 0L) {
            return CommonResult.unauthorized(null);
        }
        // 注销属于高危操作，必须用当前密码重新验明本人，防止 Token 泄露后被直接销户
        userService.deleteCurrentUser(userId, deleteParam.getPassword());
        // 销户成功后立刻禁飞当前 Token，避免软删除用户仍持旧凭证继续访问
        jwtTokenBlacklistService.blacklistByAuthorizationHeader(request.getHeader("Authorization"));
        return CommonResult.success(null, "账号销户成功");
    }
}
