SET FOREIGN_KEY_CHECKS=0;

-- =========================================================================
-- 1. 实体名称: user (用户基础信息表)
-- 教学对标: 彻底物理清除原脚手架中拧巴的 B端管理字段(note, status, icon等)
-- =========================================================================
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '用户唯一主键ID (注: 转换为JSON传输时需在Java持久层通过@ToString变更为String格式防止前端JS精度的非预期损失)',
  `username` varchar(64) NOT NULL COMMENT '登录用户名/手机号 (全局唯一凭证)',
  `password` varchar(100) NOT NULL COMMENT '经BCrypt强哈希加密后的密码密文 (拉长安全长度防范反向控制与碰撞攻击)',
  `nickname` varchar(200) DEFAULT NULL COMMENT '用户个性化展示昵称',
  `avatar` varchar(500) DEFAULT NULL COMMENT 'C端用户头像静态托管URL',
  `email` varchar(100) DEFAULT NULL COMMENT '合规绑定邮箱',
  `create_time` datetime NOT NULL COMMENT '账号注册时间戳',
  `last_login_time` datetime DEFAULT NULL COMMENT '最后一次无状态JWT登录时间',
  `is_deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除标记: 0-未删除, 1-已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`) USING BTREE COMMENT '唯一索引: 确保用户账号在并发注册时的绝对唯一性',
  KEY `idx_user_is_deleted` (`is_deleted`) USING BTREE COMMENT '逻辑删除过滤索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='TokTik用户基础信息表';


-- =========================================================================
-- 2. 实体名称: video (短视频核心资源主表)
-- 教学对标: 面向资源架构(ROA)核心实体。去除物理外键，通过逻辑引用解耦高并发锁。
-- =========================================================================
DROP TABLE IF EXISTS `video`;
CREATE TABLE `video` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '视频唯一资源标识符(URI承载核心)',
  `user_id` bigint(20) NOT NULL COMMENT '发布该视频的用户ID (逻辑外键，关联user表id，用于垂直权限越权校验判定)',
  `title` varchar(255) NOT NULL COMMENT '视频标题/描述 (遵循规约：由URL Query参数显式清洗灌入)',
  `video_url` varchar(500) NOT NULL COMMENT '服务器物理磁盘存储目录(uploads/videos/)的静态映射播放URL',
  `cover_url` varchar(500) DEFAULT NULL COMMENT '视频第一帧封面图访问URL',
  `likes_count` int(11) NOT NULL DEFAULT '0' COMMENT '点赞计数的冗余反范式设计 (核心：消灭高频Count查表延迟，直接服务于热度最高推荐排序)',
  `status` tinyint(4) NOT NULL DEFAULT '0' COMMENT '视频状态: 0-转码中, 1-播放就绪, 2-转码失败',
  `create_time` datetime NOT NULL COMMENT '视频发布上线时间戳',
  `is_deleted` tinyint(4) NOT NULL DEFAULT '0' COMMENT '逻辑删除标记: 0-未删除, 1-已删除',
  PRIMARY KEY (`id`),
  KEY `idx_likes_time` (`likes_count` DESC, `create_time` DESC) USING BTREE COMMENT '复合索引: 完美支撑大作业“按点赞数最高推荐”的秒级排序响应SLA',
  KEY `idx_user_id` (`user_id`) USING BTREE COMMENT '单独索引: 加速创作者中心“查看我的视频”的异步服务端分页性能',
  KEY `idx_user_deleted` (`user_id`,`is_deleted`) USING BTREE COMMENT '用户作品中心逻辑删除过滤索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='TokTik短视频主表';


-- =========================================================================
-- 3. 实体名称: video_like (用户视频点赞状态关联表)
-- 教学对标: 多对多交叉关系实体。对齐第4章幂等性(Idempotence)约束，防御恶意重复点击带来的数据副作用。
-- =========================================================================
DROP TABLE IF EXISTS `video_like`;
CREATE TABLE `video_like` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '点赞流自增主键',
  `user_id` bigint(20) NOT NULL COMMENT '发起点赞互动的用户ID',
  `video_id` bigint(20) NOT NULL COMMENT '被赞视频的资源ID (级联删除锚定点)',
  `create_time` datetime NOT NULL COMMENT '点赞激活激活时间戳',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_video` (`user_id`,`video_id`) USING BTREE COMMENT '联合唯一索引: 从持久层底座强制切断并发重试、网络抖动引发的重复计数非预期副作用'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户视频点赞关联状态表';


-- =========================================================================
-- 4. 实体名称: video_history (用户视频播放/访问历史记录表)
-- 教学对标: 层级结构反模式优化。支撑核心红线指标——“访问过不再推荐”的隐式字段掩码检索。
-- =========================================================================
DROP TABLE IF EXISTS `video_history`;
CREATE TABLE `video_history` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '历史记录流水ID',
  `user_id` bigint(20) NOT NULL COMMENT '观看该视频的消费端用户ID',
  `video_id` bigint(20) NOT NULL COMMENT '已被该用户成功访问过的视频ID',
  `create_time` datetime NOT NULL COMMENT '滑动切换触发的观看事件产生时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_video_time` (`user_id`,`video_id`,`create_time` DESC) USING BTREE COMMENT '黄金索引: 服务于推荐Feed流核心 `NOT IN` 子查询，高速拉取已看黑名单以平滑Latency'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户视频观看历史记录表(用于推荐流精确去重)';
