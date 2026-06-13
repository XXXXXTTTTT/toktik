/*
 Navicat Premium Dump SQL

 Source Server         : dbstudy
 Source Server Type    : MySQL
 Source Server Version : 80041 (8.0.41)
 Source Host           : localhost:3306
 Source Schema         : toktik

 Target Server Type    : MySQL
 Target Server Version : 80041 (8.0.41)
 File Encoding         : 65001

 Date: 14/06/2026 00:59:24
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for user
-- ----------------------------
DROP TABLE IF EXISTS `user`;
CREATE TABLE `user`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '用户唯一主键ID (注: 转换为JSON传输时需在Java持久层通过@ToString变更为String格式防止前端JS精度的非预期损失)',
  `username` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '登录用户名/手机号 (全局唯一凭证)',
  `password` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '经BCrypt强哈希加密后的密码密文 (拉长安全长度防范反向控制与碰撞攻击)',
  `nickname` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '用户个性化展示昵称',
  `avatar` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT 'C端用户头像静态托管URL',
  `email` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '合规绑定邮箱',
  `create_time` datetime NOT NULL COMMENT '账号注册时间戳',
  `last_login_time` datetime NULL DEFAULT NULL COMMENT '最后一次无状态JWT登录时间',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标记: 0-未删除, 1-已删除',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_username`(`username` ASC) USING BTREE COMMENT '唯一索引: 确保用户账号在并发注册时的绝对唯一性',
  INDEX `idx_user_is_deleted`(`is_deleted` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 14 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = 'TokTik用户基础信息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of user
-- ----------------------------
INSERT INTO `user` VALUES (1, 'string', '$2a$10$9Q0WP1FdH1pUmHss1EsXjOf1j60IKnzpfMA2XzU0yKnnUrvT/UcSa', 'string', NULL, NULL, '2026-06-11 15:11:05', '2026-06-12 16:04:01', 0);
INSERT INTO `user` VALUES (2, 'perf_20260611152301407', '$2a$10$1IkE.qO.f7iPulw8ZptsAe1bNgiy5PyJ/p/1hTdWMEeliojcQSyPa', '性能测试', NULL, 'perf_20260611152301407@example.com', '2026-06-11 15:23:02', NULL, 0);
INSERT INTO `user` VALUES (3, 'codex_20260611211726', '$2a$10$mwo5AxnYiWetzvhKqF1pa.B2.ahNeej1NJvswViYJZ2bPSX0s.Lpa', 'codex_20260611211726', NULL, NULL, '2026-06-11 21:17:27', '2026-06-11 21:17:28', 0);
INSERT INTO `user` VALUES (9, 'huashen6657', '$2a$10$k52ForZSeZElcQchU3VKR.ENmGuRYIuAqJxPIyGzYsdsL232PqxKK', 'huashen6657', NULL, NULL, '2026-06-11 22:22:58', '2026-06-11 22:26:02', 0);
INSERT INTO `user` VALUES (11, 'wyq', '$2a$10$53jL8TrC4isDp9QBSvpKLu/Y7CGdSoFvWicyvRxk0DlXbp9zhopjO', 'wyq', NULL, NULL, '2026-06-11 22:28:14', '2026-06-11 22:28:14', 0);
INSERT INTO `user` VALUES (12, 'hhh', '$2a$10$O2ZTnOBwUemnxMP/OeZIduM60yAHqFN/nKWt6SWPzcX2GTX.RQYUu', 'hhh', NULL, NULL, '2026-06-11 23:36:14', '2026-06-13 00:10:44', 0);
INSERT INTO `user` VALUES (13, 'shenhua', '$2a$10$mbcShuSFyvf6gvQcdLQ9heYQQs9X0DoZoTTDPuwn0c2gLPWO2kbyq', 'TokTik_用户_1035', '/uploads/avatars/default-gray.svg', NULL, '2026-06-12 23:01:08', '2026-06-12 23:01:08', 0);

-- ----------------------------
-- Table structure for video
-- ----------------------------
DROP TABLE IF EXISTS `video`;
CREATE TABLE `video`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '视频唯一资源标识符(URI承载核心)',
  `user_id` bigint NOT NULL COMMENT '发布该视频的用户ID (逻辑外键，关联user表id，用于垂直权限越权校验判定)',
  `title` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '视频标题/描述 (遵循规约：由URL Query参数显式清洗灌入)',
  `video_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '服务器物理磁盘存储目录(uploads/videos/)的静态映射播放URL',
  `cover_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL DEFAULT NULL COMMENT '视频第一帧封面图访问URL',
  `likes_count` int NOT NULL DEFAULT 0 COMMENT '点赞计数的冗余反范式设计 (核心：消灭高频Count查表延迟，直接服务于热度最高推荐排序)',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '视频状态: 0-转码中, 1-播放就绪, 2-转码失败',
  `create_time` datetime NOT NULL COMMENT '视频发布上线时间戳',
  `is_deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除标记: 0-未删除, 1-已删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_likes_time`(`likes_count` DESC, `create_time` DESC) USING BTREE COMMENT '复合索引: 完美支撑大作业“按点赞数最高推荐”的秒级排序响应SLA',
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE COMMENT '单独索引: 加速创作者中心“查看我的视频”的异步服务端分页性能',
  INDEX `idx_user_deleted`(`user_id` ASC, `is_deleted` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 17 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = 'TokTik短视频主表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of video
-- ----------------------------
INSERT INTO `video` VALUES (2, 1, '桌子', '/uploads/videos/compressed_83b9ee4f9e0a494284c97a62789283fe.mp4', NULL, 5, 1, '2026-06-11 18:20:53', 1);
INSERT INTO `video` VALUES (6, 1, '卡片', '/uploads/videos/compressed_30351689389a4df1984f695fe23ddbf4.mp4', NULL, 2, 1, '2026-06-11 22:07:50', 1);
INSERT INTO `video` VALUES (8, 11, '6657', '/uploads/videos/compressed_e6ee27495f4c49d7850d16def56d44c6.mp4', NULL, 2, 1, '2026-06-11 22:28:48', 0);
INSERT INTO `video` VALUES (9, 12, 'hhh发部的标题', '/uploads/videos/compressed_6404598c6e814e60b9691a6bade7722c.mp4', NULL, 0, 1, '2026-06-11 23:36:35', 0);
INSERT INTO `video` VALUES (10, 12, '试试封面', '/uploads/videos/compressed_741d99f0bb614151b9762a22014bdb38.mp4', '/uploads/covers/cover_e7aade1f9f6b4e41989f9307d9d4251b.jpg', 2, 1, '2026-06-12 15:59:55', 0);
INSERT INTO `video` VALUES (11, 12, '卡片来玩', '/uploads/videos/compressed_e89aa032dd9d43779809acb050378821.mp4', '/uploads/covers/cover_1a9ba43f8b84474ca0e43dc193690f10.jpg', 1, 1, '2026-06-12 22:59:14', 0);
INSERT INTO `video` VALUES (12, 13, '神话卡片', '/uploads/videos/compressed_9c63ee03343c4794b1011ce9c1ab3ceb.mp4', '/uploads/covers/cover_c38a376f919c43bcaa29713911b05fbc.jpg', 2, 1, '2026-06-13 00:09:38', 0);
INSERT INTO `video` VALUES (13, 12, '5', '/uploads/videos/compressed_fd8e684ce1e3486ba16f4a712ad06ea9.mp4', '/uploads/covers/cover_f64a902cc527462d8b872e1784a00aa3.jpg', 0, 1, '2026-06-13 00:11:00', 0);
INSERT INTO `video` VALUES (14, 12, '6', '/uploads/videos/compressed_04aaa532deca4b44906e364019a7cce3.mp4', '/uploads/covers/cover_8f72f16057fc4f5b8909b78e31ca08c3.jpg', 0, 1, '2026-06-13 00:11:09', 0);
INSERT INTO `video` VALUES (15, 12, '7', '/uploads/videos/compressed_6eca8cf9252a416f9634ebffd229c201.mp4', '/uploads/covers/cover_acbbe406d8e749bfb1fdc8ad91d9866b.jpg', 0, 1, '2026-06-13 00:11:18', 0);
INSERT INTO `video` VALUES (16, 12, '8', '/uploads/videos/compressed_7bf5f1320edf4c7b84fe147cf92b504c.mp4', '/uploads/covers/cover_60628e1fa15f4d60aea8b68d99d33fbb.jpg', 0, 1, '2026-06-13 00:11:43', 0);

-- ----------------------------
-- Table structure for video_history
-- ----------------------------
DROP TABLE IF EXISTS `video_history`;
CREATE TABLE `video_history`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '历史记录流水ID',
  `user_id` bigint NOT NULL COMMENT '观看该视频的消费端用户ID',
  `video_id` bigint NOT NULL COMMENT '已被该用户成功访问过的视频ID',
  `create_time` datetime NOT NULL COMMENT '滑动切换触发的观看事件产生时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_video_time`(`user_id` ASC, `video_id` ASC, `create_time` DESC) USING BTREE COMMENT '黄金索引: 服务于推荐Feed流核心 `NOT IN` 子查询，高速拉取已看黑名单以平滑Latency'
) ENGINE = InnoDB AUTO_INCREMENT = 48 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '用户视频观看历史记录表(用于推荐流精确去重)' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of video_history
-- ----------------------------
INSERT INTO `video_history` VALUES (27, 1, 8, '2026-06-12 16:04:46');
INSERT INTO `video_history` VALUES (28, 1, 8, '2026-06-12 16:04:46');
INSERT INTO `video_history` VALUES (30, 1, 9, '2026-06-12 16:04:48');
INSERT INTO `video_history` VALUES (29, 1, 10, '2026-06-12 16:04:47');
INSERT INTO `video_history` VALUES (16, 11, 8, '2026-06-11 22:28:58');
INSERT INTO `video_history` VALUES (17, 11, 8, '2026-06-11 22:28:58');
INSERT INTO `video_history` VALUES (22, 12, 8, '2026-06-12 15:59:19');
INSERT INTO `video_history` VALUES (23, 12, 8, '2026-06-12 15:59:19');
INSERT INTO `video_history` VALUES (24, 12, 9, '2026-06-12 15:59:22');
INSERT INTO `video_history` VALUES (25, 12, 10, '2026-06-12 16:02:38');
INSERT INTO `video_history` VALUES (26, 12, 10, '2026-06-12 16:02:38');
INSERT INTO `video_history` VALUES (31, 12, 11, '2026-06-12 22:59:25');
INSERT INTO `video_history` VALUES (32, 12, 11, '2026-06-12 22:59:25');
INSERT INTO `video_history` VALUES (41, 12, 12, '2026-06-13 00:11:47');
INSERT INTO `video_history` VALUES (42, 12, 12, '2026-06-13 00:11:47');
INSERT INTO `video_history` VALUES (45, 12, 13, '2026-06-13 00:11:50');
INSERT INTO `video_history` VALUES (44, 12, 14, '2026-06-13 00:11:49');
INSERT INTO `video_history` VALUES (43, 12, 15, '2026-06-13 00:11:48');
INSERT INTO `video_history` VALUES (46, 12, 16, '2026-06-13 00:12:34');
INSERT INTO `video_history` VALUES (47, 12, 16, '2026-06-13 00:12:34');
INSERT INTO `video_history` VALUES (33, 13, 8, '2026-06-12 23:01:16');
INSERT INTO `video_history` VALUES (34, 13, 8, '2026-06-12 23:01:16');
INSERT INTO `video_history` VALUES (38, 13, 9, '2026-06-13 00:08:37');
INSERT INTO `video_history` VALUES (36, 13, 10, '2026-06-13 00:08:34');
INSERT INTO `video_history` VALUES (37, 13, 10, '2026-06-13 00:08:34');
INSERT INTO `video_history` VALUES (35, 13, 11, '2026-06-12 23:01:20');
INSERT INTO `video_history` VALUES (39, 13, 12, '2026-06-13 00:09:53');
INSERT INTO `video_history` VALUES (40, 13, 12, '2026-06-13 00:09:53');

-- ----------------------------
-- Table structure for video_like
-- ----------------------------
DROP TABLE IF EXISTS `video_like`;
CREATE TABLE `video_like`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '点赞流自增主键',
  `user_id` bigint NOT NULL COMMENT '发起点赞互动的用户ID',
  `video_id` bigint NOT NULL COMMENT '被赞视频的资源ID (级联删除锚定点)',
  `create_time` datetime NOT NULL COMMENT '点赞激活激活时间戳',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_video`(`user_id` ASC, `video_id` ASC) USING BTREE COMMENT '联合唯一索引: 从持久层底座强制切断并发重试、网络抖动引发的重复计数非预期副作用'
) ENGINE = InnoDB AUTO_INCREMENT = 34 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '用户视频点赞关联状态表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of video_like
-- ----------------------------
INSERT INTO `video_like` VALUES (11, 11, 8, '2026-06-11 22:28:59');
INSERT INTO `video_like` VALUES (12, 12, 8, '2026-06-12 15:59:21');
INSERT INTO `video_like` VALUES (13, 12, 10, '2026-06-12 16:02:41');
INSERT INTO `video_like` VALUES (17, 12, 11, '2026-06-12 22:59:33');
INSERT INTO `video_like` VALUES (28, 13, 10, '2026-06-13 00:08:54');
INSERT INTO `video_like` VALUES (29, 13, 12, '2026-06-13 00:09:58');
INSERT INTO `video_like` VALUES (33, 12, 12, '2026-06-13 00:12:22');

SET FOREIGN_KEY_CHECKS = 1;
