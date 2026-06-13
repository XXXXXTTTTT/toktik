package com.toktik.modules.vms.mapper;

import com.toktik.modules.vms.model.VideoHistory;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * 播放历史 Mapper，Redis Set 失效后仍可从数据库恢复推荐去重依据。
 */
public interface VideoHistoryMapper extends BaseMapper<VideoHistory> {

}
