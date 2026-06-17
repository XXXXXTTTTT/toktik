# toktik

## 简介

TokTik 是一个面向 C 端短视频消费场景的后端服务，基于 `Spring Boot + MyBatis-Plus + Spring Security + JWT` 构建。当前版本已经按 `sql/toktik_new.sql` 重构为精简的短视频推荐系统，只保留两类核心业务：

- `user`：注册、登录、JWT 身份校验
- `video`：推荐流、发布、点赞、作品列表、删除

## 技术选型

| 技术 | 版本 | 说明 |
|------|------|------|
| Spring Boot | 2.7.5 | 容器与 Web 框架 |
| Spring Security | 5.7.1 | 无状态鉴权 |
| MyBatis-Plus | 3.5.1 | ORM 与分页 |
| Swagger UI | 3.0.0 | API 文档 |
| Redis | 5.0+ | 通用缓存基础设施 |
| MySQL | 5.7+ / 8.x | 主业务数据库 |
| JWT | 0.9.1 | Token 签发与校验 |
| Lombok | 1.18.24 | 简化实体与 DTO |
| JAVE2 | 3.3.1 | 内置 FFmpeg 的视频转码压缩桥接 |

## 当前数据库模型

项目当前只对接 `sql/toktik_new.sql` 中定义的 4 张核心表：

- `user`：用户基础信息表
- `video`：短视频主表
- `video_like`：点赞状态关系表
- `video_history`：观看历史去重表

## 项目结构

```text
src
├── main
│   ├── java/com/toktik
│   │   ├── common          # 通用返回、异常、切面、配置基类
│   │   ├── config          # Swagger、MyBatis、WebMvc、安全接线配置
│   │   ├── domain          # Security 用户上下文对象
│   │   ├── modules
│   │   │   ├── user        # 注册/登录模块
│   │   │   └── vms         # 视频业务模块
│   │   └── security        # JWT 过滤器与安全组件
│   └── resources
│       ├── mapper/user     # user 模块 XML
│       └── mapper/vms      # video 模块 XML
└── test
```

## 启动流程

### 1. 准备依赖环境

- JDK 17+
- Maven 3.8+
- MySQL
- Redis

### 2. 创建数据库

```sql
CREATE DATABASE IF NOT EXISTS toktik DEFAULT CHARSET utf8mb4;
```

### 3. 导入新版本表结构

执行下面的脚本初始化数据库：

```bash
mysql -u root -p toktik < sql/toktik.sql
```

### 4. 配置本地数据库连接

编辑 `src/main/resources/application-dev.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/toktik?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai&useSSL=false
    username: root
    password: 123456
  redis:
    host: 127.0.0.1
    port: 6379
```

如果你的 MySQL 密码不是 `123456`，请改成你本机的实际密码。

### 5. 编译项目

```bash
mvn clean compile -DskipTests
```

### 6. 启动项目

推荐直接使用 Maven：

```bash
mvn org.springframework.boot:spring-boot-maven-plugin:run
```

也可以在 IDE 中运行启动类 `com.toktik.TokTikApplication`。

### 7. 静态视频目录

发布视频时，服务会自动在项目根目录创建：

```text
uploads/videos/
```

视频文件会保存到这里，并通过 `/uploads/**` 对外映射访问。

### 8. 视频上传与转码机制

- `/video/create` 使用 `multipart/form-data` 上传，单个视频与单次请求上限均为 `200MB`。
- 后端先把原始文件快速暂存到系统临时目录，文件名前缀为 `temp_origin_`，然后立即插入 `status=0` 的半成品视频记录并返回。
- JAVE2 会在后台专属线程池中调用内置 FFmpeg，把上传视频统一压制为 `uploads/videos/compressed_<uuid>.mp4`，不再阻塞 HTTP 请求线程。
- 输出视频统一使用 `MP4 + H.264(libx264) + AAC`，视频码率 `1200000`，音频码率 `64000`，帧率 `25fps`。
- 画面使用 `-2:720` 自适应比例缩放，输出高度锁定为 `720P`，并开启 `faststart` 支持浏览器边播边下。
- 转码成功后，后台任务把 `video.video_url` 更新为 `/uploads/videos/compressed_<uuid>.mp4`，并把 `status` 改为 `1`。
- 转码失败时，后台任务把 `status` 改为 `2`，并清理临时原始文件，避免磁盘残留。

### 9. 视频状态机与线程池

`video.status` 字段含义如下：

| 状态值 | 含义 | 前台展示 |
|--------|------|----------|
| `0` | 转码中 | 不进入推荐流；作品列表显示“转码中” |
| `1` | 播放就绪 | 可进入推荐流；作品列表显示可播放成品 |
| `2` | 转码失败 | 不进入推荐流；作品列表显示“上传失败” |

异步转码使用 `videoTranscodeExecutor` 专属线程池：

- 核心线程数：`4`
- 最大线程数：`8`
- 队列容量：`100`
- 线程名前缀：`video-transcode-`


## 接口说明

### 认证接口

| 方法 | 路径 | 说明 | 是否需要 Token |
|------|------|------|----------------|
| POST | `/user/register` | 用户注册 | 否 |
| POST | `/user/login` | 用户登录并返回 JWT | 否 |
| POST | `/user/logout` | 退出登录 | 是 |
| POST | `/user/delete` | 注销当前账号 | 是 |

### 视频接口

| 方法 | 路径 | 说明 | 是否需要 Token |
|------|------|------|----------------|
| GET | `/video/recommend` | 推荐视频 Feed 流 | 否 |
| POST | `/video/create` | 发布视频 | 是 |
| GET | `/video/list` | 查看当前登录用户的作品列表 | 是 |
| POST | `/video/like/{id}` | 点赞/取消点赞 | 是 |
| POST | `/video/delete/{id}` | 删除自己的视频 | 是 |

## 调试方式

### Swagger UI

启动后访问：

```text
http://localhost:8080/swagger-ui/
```

### Token 使用方式

1. 调用 `POST /user/login`
2. 从返回结果中取出 `token`
3. 在 Swagger 右上角点击 `Authorize`
4. 输入：

```text
你的纯 JWT token
```

Swagger 当前使用 HTTP Bearer 认证方案，会自动补全 `Bearer ` 前缀。

## 当前实现说明

- 安全体系采用无状态 JWT，不依赖 Session
- `UserDetailsService` 已按新 `user` 表重写
- 动态角色/菜单/资源联查已移除，权限集合为空，专注身份校验
- 已支持标准退出接口与销户接口
- 销户时会联动清理用户点赞、观看历史、发布视频和本地视频文件
- 发布视频时会快速返回 `status=0` 的转码中记录，后台线程池异步完成 720P H.264 MP4 压缩
- 推荐流只返回 `status=1` 的播放就绪视频；作品列表保留 `status=0/2`，方便用户感知上传结果
- 推荐流会基于 `video_history` 做已看去重
- 删除视频时会级联清理对应点赞与观看历史
- 所有主键/外键 `Long` 字段已统一加 `ToStringSerializer`，避免前端精度丢失

## 常见问题

| 问题 | 解决方案 |
|------|----------|
| MySQL 连接失败 | 检查 `application-dev.yml` 中账号密码和数据库名 |
| Redis 连接失败 | 确认 Redis 已启动，默认连接 `127.0.0.1:6379` |
| 登录后接口仍返回 401 | 检查请求头是否为 `Authorization: Bearer xxx` |
| 上传视频后无法访问 | 检查项目根目录下是否成功创建 `uploads/videos/` |
| 上传文件超过限制 | 单个视频不能超过 `200MB`，后端返回 `视频文件不能超过200MB` |
| 损坏视频转码失败 | 后端返回 `视频编码解析错误，请更换合规视频文件` |
| 上传后列表提示转码中 | `/video/create` 先返回 `status=0`，作品列表会展示转码中，后台完成后变为 `status=1` 并提示上传成功 |
| Swagger 页面接口不对 | 重新编译启动，确认数据库与代码均使用新版本结构 |
