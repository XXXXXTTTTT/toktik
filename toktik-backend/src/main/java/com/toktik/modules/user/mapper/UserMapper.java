package com.toktik.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.toktik.modules.user.model.User;

/**
 * 用户 Mapper，账号登录、注册查重和注销软删除都通过同一张用户表收口。
 */
public interface UserMapper extends BaseMapper<User> {
}
