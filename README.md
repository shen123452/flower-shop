# 花店售卖系统

一个前后端分离的花店售卖系统，拆分为：

- 后端：`Spring Boot 3 + MyBatis + Maven`
- 管理端：`Vue 3 + Vite`
- 客户端：`Vue 3 + Vite`

当前版本已经移除原来的 Thymeleaf 页面和本地 JSON 存储，改为基于关系型数据库的接口服务。

## 项目结构

```text
.
├─ src/main/java                # Spring Boot + MyBatis 后端
├─ src/main/resources
│  ├─ mapper                    # MyBatis XML
│  └─ application.yml           # 默认 MySQL 配置
├─ frontend-admin               # Vue 3 管理端
└─ frontend-client              # Vue 3 客户端
```

## 功能划分

### 管理端

- 销售看板
- 热销花卉与低库存预警
- 商品新增与库存调整
- 订单状态管理

### 客户端

- 首页精选花材展示
- 花材目录横向浏览
- 会员注册与登录
- 登录后在线下单
- 只查看当前会员自己的订单记录

## 默认技术方案

### 后端

- JDK 21
- Spring Boot 3.5.9
- MyBatis
- Maven
- 默认数据库：MySQL

### 前端

- Vue 3
- Vite 8

## 启动方式

### 1. 启动后端

项目已经不再强制本地离线 Maven 仓库，可直接联网拉取依赖：

```bash
mvn spring-boot:run
```

默认端口：

```text
http://localhost:8088
```

默认使用 MySQL。数据库表结构和初始化数据不再放在项目目录中，需要手动创建后再启动后端。

### 2. 启动管理端

```bash
cd frontend-admin
npm install
npm run dev
```

默认地址：

```text
http://localhost:5173
```

### 3. 启动客户端

```bash
cd frontend-client
npm install
npm run dev
```

默认地址：

```text
http://localhost:5174
```

两个前端都已配置 Vite 代理，开发时会自动转发 `/api` 到后端 `8088` 端口。

## 单体静态部署

两个前端的生产构建现在会直接输出到 Spring Boot 静态目录：

- 管理端输出到 `src/main/resources/static/admin`
- 客户端输出到 `src/main/resources/static/client`

构建命令：

```bash
cd frontend-admin
npm run build

cd ../frontend-client
npm run build
```

构建完成后，只需要启动后端：

```bash
mvn spring-boot:run
```

访问地址：

```text
http://localhost:8088/          -> 入口页
http://localhost:8088/client/   -> 客户端
http://localhost:8088/admin/    -> 管理端
```

## 打包方式

### 后端打包

```bash
mvn -DskipTests package
java -jar target/flower-shop-system-1.0.0.jar
```

### 管理端打包

```bash
cd frontend-admin
npm run build
```

### 客户端打包

```bash
cd frontend-client
npm run build
```

## MySQL 配置

默认就是 MySQL：

1. 先手动创建数据库、表结构和管理员账号
2. 按你的数据库连接信息设置环境变量
3. 直接启动后端

也可以通过环境变量覆盖连接信息：

```text
MYSQL_HOST
MYSQL_PORT
MYSQL_DATABASE
MYSQL_USERNAME
MYSQL_PASSWORD
```

管理员密码在数据库中按 SHA-256 摘要保存。

## 当前接口分组

### 管理端接口

- `POST /api/admin/auth/login`
- `GET /api/admin/auth/session`
- `POST /api/admin/auth/logout`
- `GET /api/admin/dashboard`
- `GET /api/admin/flowers`
- `POST /api/admin/flowers`
- `POST /api/admin/flowers/{id}/stock`
- `GET /api/admin/orders`
- `POST /api/admin/orders/{id}/status`

### 客户端接口

- `GET /api/client/home`
- `GET /api/client/flowers`
- `POST /api/client/auth/register`
- `POST /api/client/auth/login`
- `GET /api/client/auth/session`
- `POST /api/client/auth/logout`
- `POST /api/client/orders`
- `GET /api/client/orders`
- `GET /api/client/orders/{id}`

说明：

- `/api/client/orders/**` 现在已启用会员会话鉴权
- 客户端必须先注册再登录，登录后才能下单和查看自己的订单
