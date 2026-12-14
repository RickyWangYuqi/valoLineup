# 无畏点位库 ValoLineup

《微服务与分布式架构》课程项目。按「地图 → 进攻/防守 → 英雄 → 技能」四层检索
《无畏契约》技能点位，每条点位固定三张图：站位、准星、落点。

- 需求与设计：同级目录 `作业一 V2、作业二`、`作业三`
- 技术路线讲解：同级目录 `技术路线（小白版）.md`

---

## 一、当前进度

| 阶段 | 内容 | 状态 |
|---|---|---|
| G1 | 高保真前端（无后端，mock 数据） | 已完成并确认 |
| G2 | 工程底座：10 模块、5 库 17 表、种子数据、启动脚本、lite 部署 | **已完成** |
| G3 | 账号链路：注册登录、JWT、资料、积分签到、商城兑换 | **已完成** |
| G4 | 点位检索与详情、点位夹与收藏（含前端切真） | **已完成** |
| G5 | 投稿与审核、地图信息编辑与底图上传 | **已完成** |
| G5.5 | 素材导入：13 张地图底图、29 个英雄立绘、116 个技能图标、598 条真实点位（1766 张截图） | **已完成** |
| G6 | 版本复核接真实、运营可编辑已发布点位 | **已完成** |
| G7 | 检索增强：全文 + 拼音首字母 + 地图/英雄名 + 热门搜索 + 排序下推 | **已完成** |
| G8 | 非功能：详情缓存、网关限流、traceId 贯穿、查询索引 | **已完成** |
| G9 | 收尾：一键演示、冒烟自检、验收清单、文档对照 | **已完成** |

已实现的真实接口（走网关、读 MySQL）：

- `GET /api/v1/catalog/maps`、`GET /catalog/maps/{id}/agents`、`GET /catalog/agents/{id}/abilities` 字典
- `GET /api/v1/lineups?mapId&side&agentId&abilityId&q&sort&page&size` 四层筛选 + 检索（标题/区域/地图名/英雄名/拼音首字母），`sort=hot|recent|new`
- `GET /api/v1/lineups/hot?limit=8` 热门搜索（Redis ZSET 计数）
- `GET /api/v1/lineups/{id}` 点位详情 + 截图（1–10 张，按上传顺序）
- `POST /api/v1/auth/register|login|refresh|logout` 注册登录与令牌
- `GET|PUT /api/v1/users/me` 当前用户（含积分余额）
- `GET /api/v1/points/account`、`POST /points/checkin`、`GET /points/records` 积分
- `GET /api/v1/goods`、`POST /orders`（header `X-Request-Id` 幂等）、`GET /orders/{orderNo}` 商城兑换
- 认证：access token 2 小时、refresh token 7 天；前端收到 401 自动静默续期并重放请求
- `GET /api/v1/collections`、`GET /collections/items`、`POST /collections`、`POST /collections/{id}/items`、`DELETE /collections/items/{id}`、`GET /collections/contains` 点位夹
- `POST /api/v1/files` 截图上传（multipart，1–10 张，存 SeaweedFS）
- `POST /api/v1/submissions`、`GET /submissions/mine`、`GET /submissions/{id}` 投稿
- `GET|PUT /api/v1/admin/maps`、`POST /admin/maps` 地图信息与底图
- `GET /api/v1/admin/submissions`、`PUT /admin/submissions/{id}/review` 审核
- `GET /api/v1/admin/lineups`、`GET|PUT /admin/lineups/{id}` 已发布点位编辑与上下架
- `GET /api/v1/admin/recheck/candidates`、`POST /admin/recheck/apply` 版本复核
- 内网：`/internal/points/*`、`/internal/lineups/*`（含 `POST /internal/lineups/{id}/collect` 收藏数回写）、`/internal/catalog/*`、`/internal/submissions/*`（运营读投稿与回写审核结果）

账号（密码由 `AuthSeeder` 在首次启动时写入 BCrypt 哈希）：

| 账号 | 密码 | 角色 |
|---|---|---|
| `kuro` | `valo1234` | 创作者 |
| `admin` | `valo1234` | 运营 |

至此 API 文档里的浏览、收藏、投稿审核、积分商城、地图维护、版本复核均已落地，前端不再依赖 mock。

---

## 视觉与动效（前端）

### 字体

- 两套字族：`--sans`（Inter / Segoe UI / 苹方 / 微软雅黑）与 `--mono`（JetBrains Mono / Cascadia / Consolas）
- 字号阶梯集中在 `web/src/styles/tokens.css`：`10.5 / 11.5 / 12.5 / 13.5 / 15 / 17 / 20 / 25 / 30 / 40`
- 正文基准 15px、行高 1.62；HUD 小标签最小 10.5px，全站只有这两套字族

### 动效

| 场景 | 效果 |
|---|---|
| 路由切换 | 淡入 + 上移 8px（`App.vue` 的 `page` 过渡） |
| 列表卡片 | 进入错峰渐显（每张 +34ms）、悬停抬升 3px + 封面缓放大 + 阴影 |
| 筛选变化 | 结果组重新挂载，错峰动画重放 |
| 弹层 | 遮罩淡入 + 面板回弹缩放（`--ease-spring`） |
| Toast | 自下而上滑入、上滑淡出 |
| 按钮 | 悬停光晕、按下 0.975 缩放 |
| 导航 | 下划线从左滑入（悬停 45%、选中 100%） |
| 详情画廊 | 翻页交叉淡入 |
| 数字 | 首页统计与积分余额滚动计数（`useCountUp`） |
| 骨架屏 | shimmer 流光 |

全部动画使用 `--dur-1/2/3/4` 与 `--ease/-spring` 令牌，并在 `prefers-reduced-motion` 下自动关闭。

## 非功能实现（lite 档）

| 项 | 做法 | 验证方式 |
|---|---|---|
| 详情缓存 | Redis `lineup:detail:{id}`，TTL 5 分钟；运营编辑 / 复核后主动失效 | 二次请求 181ms → 29ms，编辑后 key 消失 |
| 查询索引 | `t_lineup(status)`、`(agent_id)`、`(verified_at)`，配合既有 `(map_id,side,status)` | `SHOW INDEX` |
| 网关限流 | 按 IP 每分钟计数：GET 120 次、写 40 次，Redis INCR + 过期；Redis 故障自动放行 | 第 121 次起返回 429 / 10003 |
| 链路追踪 | 网关生成 `X-Trace-Id` 并写入响应头，各服务读进 MDC；**服务间 Feign 调用不带该头**，跨服务串联靠 SkyWalking | 响应头与各服务日志中的 id 一致；拓扑图看跨服务 |
| 日志 | 9 个服务统一 `%d %-5level [%X{traceId}] %logger - %msg` | 见 `runtime/logs/*.log` |

---

## 二、模块与端口

| 模块 | 端口 | 职责 | 归属库 |
|---|---|---|---|
| `valolineup-gateway` | 8080 | 路由、JWT 校验、traceId 注入 | — |
| `valolineup-auth` | 8081 | 注册登录、令牌 | valo_user |
| `valolineup-user` | 8082 | 资料、积分、签到、流水 | valo_user |
| `valolineup-catalog` | 8083 | 地图/英雄/技能字典 | valo_catalog |
| `valolineup-lineup` | 8084 | 四层筛选、详情、三连图 | valo_lineup |
| `valolineup-interaction` | 8085 | 点位夹、收藏 | valo_interaction |
| `valolineup-content` | 8086 | 上传、投稿、审核 | valo_lineup |
| `valolineup-mall` | 8087 | 商品、库存、兑换 | valo_trade |
| `valolineup-admin` | 8088 | 看板、版本复核、批量下架 | valo_lineup |
| `valolineup-common` | — | 统一响应、异常、JWT、traceId | — |

---

## 三、环境

| 依赖 | 位置 | 说明 |
|---|---|---|
| JDK 17 | `D:\Software\jdk-17.0.2` | `JAVA_HOME` 已配置 |
| Maven 3.9.11 | `D:\microServiceMiddleWare\maven` | 已配华为云镜像，仓库 `D:\microServiceMiddleWare\m2repo` |
| MySQL 8.0.42 | 系统服务 `MySQL80` | root，密码从本地配置读取 |
| Redis 5.0.14.1 | `D:\microServiceMiddleWare\redis` | 6379（Windows 版 redis-server v=5.0.14.1） |
| Nacos 2.3.2 | `D:\microServiceMiddleWare\nacos` | 8848 |
| SeaweedFS 3.80 | `D:\microServiceMiddleWare\seaweedfs` | S3 8333，投稿图片用 |
| Sentinel 1.8.8 | `D:\microServiceMiddleWare\sentinel` | 控制台 8089，流控 + 熔断已接入 |
| Seata 2.0.0 | `D:\microServiceMiddleWare\seata` | 事务端口 8091 / 控制台 7091，AT 模式 |
| SkyWalking | `D:\microServiceMiddleWare\skywalking`（OAP 10.1.0）+ `skywalking-agent\distribution-9.5.0`（agent 9.5.0） | 已接入（可选启动），UI 8090 / OAP 12800 / 上报 11800 |
| RocketMQ | `D:\microServiceMiddleWare\rocketmq` | 预留，当前无异步场景 |

---

## 四、跑起来

### 0. 配置本机数据库密码和签名密钥

首次克隆后，在项目根目录（与父 `pom.xml` 同级）新建 `valolineup.local.properties`。用本机 MySQL root 密码和随机生成的密钥替换下面两项，等号两边不加空格。密钥至少使用 32 个随机字节，可用 `openssl rand -hex 32` 生成。

```properties
VALO_DB_PASSWORD=替换为本机数据库密码
VALO_JWT_SECRET=替换为随机签名密钥
```

也可以设置同名环境变量，环境变量优先。请从项目根目录或服务模块目录启动。认证服务和网关共用同一份密钥。本地配置文件已被 Git 忽略，请勿提交。演示账号仅供本机使用。

仓库包含建表与种子 SQL。答辩环境里额外导入的 564 条点位和 SeaweedFS 中的截图需要单独准备，克隆后仅执行下面两份 SQL 可得到 34 条初始点位。

### 1. 初始化数据库（只需一次）

```cmd
cd /d <本项目目录>
"D:\Esoftware\Mysql\bin\mysql.exe" -uroot -p --default-character-set=utf8mb4 < sql\01_schema.sql
"D:\Esoftware\Mysql\bin\mysql.exe" -uroot -p --default-character-set=utf8mb4 < sql\02_seed.sql
```

建 5 个库：`valo_user` `valo_catalog` `valo_lineup` `valo_interaction` `valo_trade`，
共 17 张表；种子只负责建表与基础字典，点位图片通过素材导入脚本写入（当前 13 地图 / 30 英雄 / 117 技能 / 598 点位 / 1766 张截图：种子 34 条 + 素材导入 564 条）。

### 2. 构建

```cmd
scripts\构建.cmd
```

或手动：

```cmd
"D:\microServiceMiddleWare\maven\bin\mvn.cmd" -B -DskipTests package
```

### 测试

- 运行：`scripts\运行测试.cmd` 或根目录 `mvn test`（34 个用例，不需要启动数据库与 Redis）
- 覆盖：JWT 签发与解析、登录 / 注册 / 令牌刷新、积分账户与签到幂等、兑换幂等与补偿、收藏增删、详情缓存命中
- 代码位置：各模块 `src/test/java`

### 降级（V22）

- 网关 `DownstreamFallbackFilter`：下游不可用返回 `503 / 50301`，不再是 500 错误页
- 详情页把「详情」与「收藏状态」拆开加载：互动服务挂了只禁用收藏按钮并提示，截图照常看
- 验证：停掉 interaction（8085）→ 打开任一点位详情 → 按钮变「收藏暂不可用」+ 黄色提示；恢复后刷新即恢复

### 可观测性（演示可选）

- 启动 SkyWalking：`scripts\启动链路追踪.cmd`（OAP 12800 / UI http://localhost:8090）
- 带链路启动：`powershell -ExecutionPolicy Bypass -File scripts\启动后端.ps1 -SkyWalking`
- 网关用 `gateway-agent`（含 gateway 插件），其余服务用标准 agent
- 已验证拓扑：`User → gateway → lineup → catalog`、`admin → lineup → catalog`
### 服务治理（Nacos 配置 / Sentinel / Seata）

**Nacos 配置中心**

- gateway、lineup 通过 `spring.config.import=optional:nacos:<服务名>.yml` 读取外部配置
- DataId：`valolineup-gateway.yml`（`app.rate-limit.*`）、`valolineup-lineup.yml`（`app.tunable.*`）
- 热更新验证：把 `app.tunable.detail-cache-seconds` 从 300 改成 30，再请求一次详情，Redis 里
  `TTL lineup:detail:<id>` 立即变成 30，服务不用重启

**Sentinel 流控与熔断**

- 控制台 <http://localhost:8089>（sentinel / sentinel），应用名 `valolineup-lineup`
- 规则：`lineupDetail` QPS=2 快速失败（返回统一响应 `code=10003`）；`catalogLookup` 异常比例 50% 熔断 10s
- 触发证据：控制台「流控规则」「簇点链路」实时监控；字典服务停掉时熔断打开，详情从 ~1s 超时降为 ~3ms 返回

**Seata AT 分布式事务**

- Server 8091（控制台 7091，file 模式）；mall 是 TM，mall / user 是 RM
- `valo_trade`、`valo_user` 各有一张 `undo_log`；`MallService.redeem` 标注 `@GlobalTransactional`
- XID 通过 Feign 请求头 `TX_XID` 透传，user 侧过滤器绑定，扣积分写库成为全局事务分支
- 演示：正常兑换 → 提交；带 `X-Demo-Fail: after-deduct` 请求 → 扣分后抛异常 → 全局回滚，余额不变、无订单
- 故障注入由 `app.demo.allow-fault-injection` 控制，仅用于验收演示

**Feign 超时**

- lineup / interaction / mall / admin 四个调用方均配置 `connect-timeout: 2000`、`read-timeout: 3000`
- 积分服务不可用时，mall 返回 `50301 积分服务暂时不可用`，不产生订单

### 文档

> 交付物口径同步（2026-11）：`作业3\交付物` 的 8 份材料全部按当前代码重新生成过一次，与实现对齐，
> 包括 1–10 张截图、手动版本复核、Seata AT + 补偿、A01–A63 编号（含 A39–A63 补充端点）、
> ER 图补全字段与 undo_log、地图维护归属改到 C04、投稿表由 C07 独占写。
> 若代码再改，请回到 `作业3\.build` 重跑对应的 `fig*.py` / `mk_*` 脚本，不要手改交付物。

- `docs\验收清单.md`：功能 / 接口 / 非功能逐项验收
- `docs\演示动线.md`：8 分钟演示步骤
- `docs\账号与角色说明.md`：账号、权限、加账号的方法

### 3. 启动 / 停止 / 状态

**启动**

```cmd
scripts\启动全部.cmd     :: 后端 9 个服务 + 前端，一步到位
scripts\一键演示.cmd          :: 同上，另外打开浏览器并打印演示动线
```

分开启动：

```cmd
scripts\启动中间件.cmd             :: 只起中间件（MySQL/Redis/Nacos/SeaweedFS/Sentinel/Seata/SkyWalking），不碰 8080-8088
scripts\启动中间件.cmd -NoSkyWalking :: 同上但跳过 SkyWalking（省内存）
scripts\启动后端.cmd           :: Redis + Nacos + SeaweedFS + Sentinel + Seata + 9 个服务（已启动的自动跳过）
scripts\启动前端.cmd            :: 前端 dev server（5173）
scripts\启动链路追踪.cmd  :: SkyWalking OAP/UI（可选）
```

> **在 IDEA 里起服务**：仓库已预置 9 个运行配置（`.idea/runConfigurations/`，按启动顺序编号 `01`–`09`，名称形如「02 点位 valolineup-lineup 8084」）。
> 导入 Maven 工程后直接出现在 Run 下拉里，选中点 ▶ 即可；每个服务一个控制台标签，可以单独 Stop。
> 配置已带编码、时区与 SkyWalking agent 参数，无需手填 VM options。若下拉里没出现，`File → Close Project` 重开一次项目即可。

**停止**

| 想停什么 | 命令 | 说明 |
|---|---|---|
| **停止本项目启动的全部** | `scripts\停止全部.cmd` | 9 个业务服务 + 前端 + SkyWalking + Redis / Nacos / SeaweedFS；MySQL 与磁盘文件不动 |
| 只停业务服务，保留中间件 | `powershell -ExecutionPolicy Bypass -File scripts\停止全部.ps1 -KeepMiddleware` | 前端与中间件不动 |
| 只停 9 个业务服务 | `scripts\停止后端.cmd` | 前端与中间件不动 |
| 只停前端 | 关闭 `npm run dev` 窗口，或结束 vite 的 node 进程 | |

停止后确认：

```cmd
scripts\查看状态.cmd
```

`8080–8088` 应全部显示 DOWN。`scripts\停止全部.cmd` 跑完也会自动打印每个端口的释放情况。

**停不掉时**（端口仍被占用）：

```cmd
netstat -ano | findstr :8080
taskkill /PID <pid> /F
```

或者一次清理本项目的 java 进程：

```powershell
Get-CimInstance Win32_Process -Filter "Name='java.exe'" |
  Where-Object { $_.CommandLine -match 'valolineup-' } |
  ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
```

**状态与日志**

```cmd
scripts\查看状态.cmd    :: 端口与网关连通性
scripts\造演示流量.cmd    :: 打一遍 9 个服务 + 2 笔 Seata 事务（填拓扑与 Trace、7091 能看到事务）
runtime\logs\<服务>.log     :: 各服务日志（gateway / lineup / ...）
```

前端地址（`vite.config.js` 里 `host: true`，以下都可访问）：

- <http://localhost:5173>
- <http://127.0.0.1:5173>
- `http://<本机局域网IP>:5173`（启动脚本会把可用地址打印出来）

> 早期的 `4173` 静态预览已停用：它是打包产物，没有 `/api` 代理，登录与积分会失败。

启动脚本会按顺序等每个服务端口就绪，全部就绪约 3–5 分钟。

### 接口文档（Swagger，springdoc）

服务起来后直接开：

- **网关聚合**：<http://127.0.0.1:8080/swagger/index.html>（右上角下拉切换 8 个服务）
- **单服务**：`http://127.0.0.1:808x/swagger-ui/index.html`（8081 auth / 8082 user / 8083 catalog / 8084 lineup / 8085 interaction / 8086 content / 8087 mall / 8088 admin）
- **原始 JSON**：各服务 `/v3/api-docs`；网关聚合配置 `/v3/api-docs/swagger-config`

> 网关的 JWT 过滤器与限流器已放行 `/swagger*`、`/v3/api-docs`、`/api-docs`、`/webjars`，所以文档页不需要登录；`/api-docs/<服务名>` 是网关转发到各服务 `/v3/api-docs` 的路由（聚合页用的就是它）。

### 4. 验证

```cmd
curl http://127.0.0.1:8080/api/v1/catalog/maps
curl "http://127.0.0.1:8080/api/v1/lineups?size=3"
curl http://127.0.0.1:8080/api/v1/lineups/1
```

预期：`code=0`，地图 8 张，点位总数 34，详情带 1–10 张截图记录。
`/api/v1/users/**` 未带令牌应返回 401。

### 5. 前端

```cmd
cd web
npm install
npm run dev
```

前端已按模块切换真实接口：

| 模块 | 数据来源 |
|---|---|
| 登录 / 注册 / 退出、积分、商城、点位、收藏、投稿、运营台 | **全部真实后端**（`src/api/live.js`） |
| `src/api/index.js` | 早期 mock 数据，仅作历史备份，页面已不再引用 |

开发时后端与前端要同时起：`scripts/启动后端.cmd` + `cd web && npm run dev`，
Vite 已把 `/api` 代理到网关 8080。前端打包产物如需独立部署，要在 nginx 里补同样的代理。

---

## 五、目录

```
valolineup/
├── pom.xml                 父工程（Spring Boot 3.2.9 / Spring Cloud 2023.0.3 / SCA 2023.0.3.3）
├── sql/                    01_schema.sql 建库建表，02_seed.sql 种子
├── scripts/                构建 / 启动全部 / 启动后端 / 启动前端 / 启动中间件 / 启动链路追踪 / 停止全部 / 停止后端 / 查看状态 / 冒烟自检 / 运行测试 / 一键演示
├── runtime/                运行日志与 pid（不入库）
├── valolineup-common/      统一响应、异常、JWT、traceId
├── valolineup-gateway/     网关与 JWT 过滤器
├── valolineup-catalog/     字典服务（已实现读接口）
├── valolineup-lineup/      点位服务（已实现筛选与详情）
├── valolineup-auth|user|interaction|content|mall|admin/  骨架
└── web/                    Vue 3 前端（响应式 + /admin）
```

---

## 六、约定

- 统一响应 `{code,message,data,traceId}`，`code=0` 成功
- 路径统一 `/api/v1`，资源复数
- 分页 `page` 从 1 开始，`size` 上限 50
- 跨服务只走 Feign，不跨库查询；`/internal/**` 不对外暴露
- 表统一带 `id / create_time / update_time / deleted`，逻辑删除
- 已接入：Nacos（注册 + 配置中心）、Sentinel（流控 + 熔断）、Seata AT、SkyWalking（可选）；RocketMQ 预留
- 一键启动包含 Sentinel（8089）与 Seata（8091），`停止全部.cmd` 会一并停止

---

## 七、已知问题

1. **路径含中文**：项目目录有中文，`Start-Process` 传绝对路径给 java 会乱码，
   启动脚本已改为在项目根目录用**相对 jar 路径**，不要手动改成绝对路径。
2. **端口占用**：起之前用 `scripts\查看状态.cmd` 看，8080–8088 被占用时先停旧进程。
3. **内存**：lite 全起约 2 GB；机器紧张时只起 catalog/lineup/interaction/gateway 四个即可验证浏览与收藏。
4. **SeaweedFS 卷数**：默认 -volume.max=8，一个桶就会把卷用满导致后续上传 500；
   启动脚本已加 -volume.max=100，手工启动时不要漏。
5. **图片直链**：lite 档图片地址是 http://127.0.0.1:8333/valolineup/<objectKey>（匿名可读）；
   前端可用 VITE_STORAGE_BASE 覆盖，full 档换成 MinIO + 签名 URL。
6. **收藏明细用物理删除**：`t_collection_item` 有唯一键 (collection_id, lineup_id)，
   若配合逻辑删除会导致"取消后再收藏"撞唯一键，因此该表删除走 hardDelete，不带 deleted=1 的历史行。
