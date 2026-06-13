package com.toktik.modules.vms.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.toktik.modules.vms.mapper.VideoHistoryMapper;
import com.toktik.modules.vms.model.VideoHistory;
import com.toktik.modules.vms.service.VideoHistoryService;
import org.springframework.stereotype.Service;

/**
 * 视频播放历史Service实现类
 */
@Service
public class VideoHistoryServiceImpl extends ServiceImpl<VideoHistoryMapper, VideoHistory> implements VideoHistoryService {

}
