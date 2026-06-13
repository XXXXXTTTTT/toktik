package com.toktik.modules.vms.mapper;

import com.toktik.modules.vms.model.VideoLike;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * 点赞关联 Mapper，服务层用它判断 userId + videoId 是否已有记录来实现点赞开关。
 */
public interface VideoLikeMapper extends BaseMapper<VideoLike> {

}
