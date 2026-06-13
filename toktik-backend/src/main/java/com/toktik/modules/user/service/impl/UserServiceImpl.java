package com.toktik.modules.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.toktik.common.exception.ApiException;
import com.toktik.common.exception.Asserts;
import com.toktik.domain.UserDetailsInfo;
import com.toktik.modules.user.dto.UserRegisterParam;
import com.toktik.modules.user.mapper.UserMapper;
import com.toktik.modules.user.model.User;
import com.toktik.modules.user.service.UserService;
import com.toktik.modules.vms.model.VideoHistory;
import com.toktik.modules.vms.model.VideoLike;
import com.toktik.modules.vms.service.VideoHistoryService;
import com.toktik.modules.vms.service.VideoLikeService;
import com.toktik.modules.vms.service.VideoService;
import com.toktik.modules.vms.service.impl.VideoLikeCacheService;
import com.toktik.modules.vms.service.impl.VideoWatchCacheService;
import com.toktik.security.util.JwtTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * 用户服务实现类
 */
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenUtil jwtTokenUtil;

    @Autowired
    private VideoLikeService videoLikeService;

    @Autowired
    private VideoHistoryService videoHistoryService;

    @Autowired
    private VideoService videoService;

    @Autowired
    private VideoLikeCacheService videoLikeCacheService;

    @Autowired
    private VideoWatchCacheService videoWatchCacheService;

    private static final int NOT_DELETED = 0;

    private static final int DELETED = 1;

    private static final String DEFAULT_AVATAR = "/uploads/avatars/default-gray.svg";

    @Override
    public User getByUsername(String username) {
        QueryWrapper<User> wrapper = new QueryWrapper<>();
        // 登录态查询排除已注销账号，软删除用户不能再通过同名账号继续拿到 Token
        wrapper.eq("username", username)
                .eq("is_deleted", NOT_DELETED);
        List<User> userList = list(wrapper);
        return userList.isEmpty() ? null : userList.get(0);
    }

    @Override
    public User register(UserRegisterParam registerParam) {
        User existingUser = getByUsername(registerParam.getUsername());
        if (existingUser != null) {
            return null;
        }
        User user = new User();
        user.setUsername(registerParam.getUsername());
        // 默认昵称由后端生成，答辩时可说明注册接口只暴露最小凭证面
        user.setNickname(generateDefaultNickname());
        // 灰白头像托管在 /uploads 下，保证新账号注册后前端头像始终可渲染
        user.setAvatar(DEFAULT_AVATAR);
        user.setCreateTime(new Date());
        user.setIsDeleted(NOT_DELETED);
        // 密码只存 BCrypt 密文，数据库泄露时也不暴露用户明文口令
        user.setPassword(passwordEncoder.encode(registerParam.getPassword()));
        save(user);
        return user;
    }

    @Override
    public String login(String username, String password) {
        UserDetails userDetails = loadUserByUsername(username);
        if (!passwordEncoder.matches(password, userDetails.getPassword())) {
            // 登录失败统一提示，避免暴露“用户名存在但密码错”的账号枚举线索
            Asserts.fail("用户名或密码错误");
        }
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        User user = getByUsername(username);
        if (user != null) {
            // last_login_time 作为轻量审计字段，答辩时能展示账号生命周期记录
            user.setLastLoginTime(new Date());
            updateById(user);
        }
        return jwtTokenUtil.generateToken(userDetails);
    }

    @Override
    public void logout() {
        SecurityContextHolder.clearContext();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCurrentUser(Long userId, String password) {
        User currentUser = getById(userId);
        if (currentUser == null || Integer.valueOf(DELETED).equals(currentUser.getIsDeleted())) {
            throw new ApiException("用户不存在");
        }
        // Re-Auth 防线：JWT 只能证明“曾经登录”，当前密码才能证明“正在本人操作”
        if (!passwordEncoder.matches(password, currentUser.getPassword())) {
            throw new ApiException("密码错误，身份核验失败，拒绝注销账号");
        }
        // 注销账号时清理本人点赞状态，避免已删除用户继续影响互动关系表
        LambdaQueryWrapper<VideoLike> likeWrapper = new LambdaQueryWrapper<>();
        likeWrapper.eq(VideoLike::getUserId, userId);
        List<Long> likedVideoIds = videoLikeService.list(likeWrapper).stream()
                .map(VideoLike::getVideoId)
                .collect(Collectors.toList());
        videoLikeService.remove(likeWrapper);
        videoLikeCacheService.evictUserLikeCache(userId);
        videoLikeCacheService.markVideoCountersForSync(likedVideoIds);

        // 观看历史属于消费痕迹，账号注销后同步移除，减少推荐去重脏数据
        LambdaQueryWrapper<VideoHistory> historyWrapper = new LambdaQueryWrapper<>();
        historyWrapper.eq(VideoHistory::getUserId, userId);
        videoHistoryService.remove(historyWrapper);
        videoWatchCacheService.evictUserWatchedCache(userId);

        // 用户发布的视频统一走视频服务删除，保证数据库软删和物理文件清理逻辑复用
        videoService.deleteByUserId(userId);
        User deletedUser = new User();
        deletedUser.setId(userId);
        deletedUser.setIsDeleted(DELETED);
        updateById(deletedUser);
        // 当前线程安全上下文立即清空，避免同请求后续逻辑误认仍处于登录状态
        SecurityContextHolder.clearContext();
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        User user = getByUsername(username);
        if (user == null) {
            throw new UsernameNotFoundException("用户名或密码错误");
        }
        return new UserDetailsInfo(user);
    }

    private String generateDefaultNickname() {
        int randomCode = ThreadLocalRandom.current().nextInt(0, 10000);
        return String.format("TokTik_用户_%04d", randomCode);
    }
}
