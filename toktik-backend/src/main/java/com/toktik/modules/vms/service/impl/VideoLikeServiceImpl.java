package com.toktik.modules.vms.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.toktik.modules.vms.mapper.VideoLikeMapper;
import com.toktik.modules.vms.model.VideoLike;
import com.toktik.modules.vms.service.VideoLikeService;
import org.springframework.stereotype.Service;

/**
 * 视频点赞Service实现类
 */
@Service
public class VideoLikeServiceImpl extends ServiceImpl<VideoLikeMapper, VideoLike> implements VideoLikeService {

}
