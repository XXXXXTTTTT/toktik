package com.toktik.modules.vms.mapper;

import com.toktik.modules.vms.model.Video;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * 短视频主表 Mapper，推荐、发布、删除都通过 MyBatis-Plus 条件构造器组合业务过滤条件。
 */
public interface VideoMapper extends BaseMapper<Video> {

}
