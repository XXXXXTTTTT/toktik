# toktik
API大作业-简易版抖音(短视频流推荐系统)


## toktik-backend(后端)

### 启动流程

#### 1. 准备依赖环境

- JDK 17+
- Maven 3.8+
- MySQL
- Redis

#### 2. 创建数据库

```sql
CREATE DATABASE IF NOT EXISTS toktik DEFAULT CHARSET utf8mb4;
```

#### 3. 导入新版本表结构

执行下面的脚本初始化数据库：

带一些测试数据
```bash
mysql -u root -p toktik < sql/toktik_data.sql
```

OR

仅结构
```bash
mysql -u root -p toktik < sql/toktik.sql
```

#### 4. 配置本地MYSQL+REDIS数据库连接(用户以及密码需对应修改)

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

如果你的 MySQL 密码不是 `123456`，请改成你本机的实际密码。(Redis服务同理)

#### 5. 编译项目

```bash
mvn clean compile -DskipTests
```

#### 6. 启动项目

推荐直接使用 Maven：

```bash
mvn org.springframework.boot:spring-boot-maven-plugin:run
```



#### 7. 后端接口调试

http://localhost:8080/swagger-ui/


## toktik-frontend(前端)

### 启动流程

#### 1. 编译项目

如没有下载pnmp工具包, 先下载
```bash
npm install -g pnpm
```

```bash
pnpm install
```



#### 2. 启动项目

```bash
npx next dev
```


#### 3. 访问前端网址

http://localhost:3000