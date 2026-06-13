package com.toktik.modules.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.toktik.modules.user.dto.UserRegisterParam;
import com.toktik.modules.user.model.User;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * 用户服务
 */
public interface UserService extends IService<User> {
    // 用户名是登录态的稳定锚点，鉴权层统一通过它回查数据库中的最新账号状态。
    User getByUsername(String username);

    // 注册只接收精简 DTO，其余昵称、头像、删除标记由后端兜底生成，减少前端误传面。
    User register(UserRegisterParam registerParam);

    // 登录返回 JWT 字符串，前端只保存令牌，不直接接触密码密文或用户权限细节。
    String login(String username, String password);

    // 退出登录不改数据库密码，而是把当前 Token 放入 Redis 黑名单做到提前吊销。
    void logout();

    // 注销账号需要再次校验明文密码，防止仅窃取 Token 就能删除账号和作品。
    void deleteCurrentUser(Long userId, String password);

    // Spring Security 的统一用户加载口，JWT 过滤器和登录流程都复用同一套账号校验。
    UserDetails loadUserByUsername(String username);
}
