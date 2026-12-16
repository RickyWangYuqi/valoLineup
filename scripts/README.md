# ValoLineup 开发脚本

以下命令从仓库根目录运行。Windows 用户可以直接双击中文 `.cmd` 文件。带参数时在 PowerShell 中使用 `.\scripts\启动后端.cmd -Service interaction` 这样的写法。各双击入口共用 [Run.cmd](lib/Run.cmd) 处理启动、暂停和退出码。构建和测试直接调用 Maven，其余入口调用同名 `.ps1`。

## 答辩当天

1. 提前按[项目说明](../README.md#四跑起来)准备本机配置、数据库、图片和前端依赖。后端代码变更后，先停止旧服务再运行 `scripts\构建.cmd`。脚本不会自动重建或导入数据。
2. 运行 `scripts\一键演示.cmd`。需要链路演示时从第一次启动就加 `-SkyWalking`。脚本会启动服务和前端，确认健康状态、网关、上架数量、首条详情和第一张图可读，再打开网站和已有的 `最终答辩\答辩终稿\现场答辩.md`。默认优先使用本机 Typora，找不到时使用系统关联程序。可用 `VALO_MD_EDITOR` 指定 Markdown 编辑器。按住 Ctrl 点击本地链接打开 Word 或文件夹。`-NoBrowser` 只启动并检查，`-Guide "本地 Markdown 路径"` 指定其他导航页。
3. 运行 `scripts\冒烟自检.cmd`，按提示输入普通用户和管理员凭据，核对 15 项通过。只需要公开浏览检查时加 `-PublicOnly`，共 7 项。若提示不支持跳过统计，重新构建并启动点位服务。
4. 演示单个服务中断时，运行 `scripts\停止后端.cmd -Service interaction`。此时 `scripts\查看状态.cmd` 应报告 8085 未监听。演示完运行 `scripts\启动后端.cmd -Service interaction`，追踪模式追加 `-SkyWalking`，再检查状态。
5. 收尾先用 `scripts\停止全部.cmd -Preview` 查看范围。中间件还要共用时用 `scripts\停止全部.cmd -KeepMiddleware`。确认没有其他项目依赖这些实例时才运行 `scripts\停止全部.cmd`。

## 入口选择

| 任务 | scripts 下的命令 | 范围 |
|---|---|---|
| 打包、测试 | `构建.cmd`、`运行测试.cmd` | 前者跳过测试打包，后者只跑 Maven 测试。完整验证可在仓库根目录运行 `mvn verify` |
| IDEA 运行后端 | `启动中间件.cmd` | 默认包含追踪平台，`-NoSkyWalking` 跳过它。IDEA 的 Agent 参数需自行配置 |
| 运行 JAR | `启动后端.cmd` | 检查 JAR，启动依赖与 9 个服务，等待网关地图接口。`-Service 名称` 仅启动指定服务，要求依赖已就绪 |
| 开发网站 | `启动前端.cmd`、`启动全部.cmd` | 前者只启动 Vite，后者按后端、前端顺序启动。两者都不自动打开页面 |
| 追踪平台 | `启动链路追踪.cmd` | 只启动 OAP 和 UI。首次运行后端、全部或演示时加 `-SkyWalking` 才会给 JAR 加载 Agent。已运行的普通模式服务需先停 |
| 查看状态 | `查看状态.cmd` | 区分端口可达、HTTP 就绪和服务健康，读取实际地图数与上架总量。`-SkyWalking` 另查平台、接收端口和 9 个 Agent 启动参数。是否成功上报需到 UI 核对 |
| 分别停止 | `停止前端.cmd`、`停止后端.cmd`、`停止中间件.cmd` | 都支持 `-Preview`。后端支持 `-Service 名称`。停止中间件包括追踪平台，业务端口仍在使用时会中止 |
| 生成访问记录 | `造演示流量.cmd` | 兼容入口，调用 [生成链路流量](demo/生成链路流量.ps1)。完整模式登录后共 13 项读取，`-PublicOnly` 只读 6 个公开接口 |

可选服务名为 `catalog`、`lineup`、`user`、`auth`、`interaction`、`content`、`mall`、`admin`、`gateway`。启停时不要同时运行另一条启停命令。自动化调用可在当前终端设置 `VALO_NO_PAUSE=1` 跳过窗口暂停，仍需提供所需凭据。失败返回非零退出码，部分组件可能已启动，可先查看状态再重试。

## 演示和数据安全

现场优先在后台操作。已有管理员通过用户管理查询练习账号后补分或授权，通过商品库存补货。演示 SQL 和交易脚本属于备选，不要为同一笔交易重复补分。当前运行日志在 `runtime/logs`，其中 `user.log` 记录补分和授权，`mall.log` 记录补货，`content.log` 记录上传拒绝，`gateway.log` 记录下游不可用。

- 冒烟和生成流量均不补分、不锁库存、不下单。登录和访问仍会产生会话、计数、缓存或日志。自检先用无关键词请求确认服务支持 `X-Record-Search: false`，再执行中文和拼音检索。正常搜索照常统计。默认读取个人信息里的积分，显式加 `-CheckPointsAccount` 才会访问可能为新用户创建账户的积分接口。
- [演示分布式事务](demo/演示分布式事务.ps1)默认预览两个不同普通用户的余额、库存和差额，商品编号默认 1、2，可传 `-FirstGoodsId` 和 `-SecondGoodsId`。**只在独占、可重置的演示库里操作**。核对服务实际连接的实例、用户和商品，确认有还原手段后，才可加 `-Execute` 并按提示输入 `REDEEM`。两笔真实兑换各自独立，可能只成功一笔。失败先按批次核对订单、积分流水和库存，不能直接重跑。
- `-GrantShortfall` 按差额补分，每人最多 1000。`-HoldStock` 使用本机 mysql.exe 对两行库存加锁约 14 秒，会阻塞其他兑换。锁事务回滚只释放锁，已完成的补分和订单仍保留。`-Observe` 查询 Seata 控制台，同一时间可能有其他会话。
- 手工补分使用[演示补分.sql](demo/演示补分.sql)的副本。先打开该普通用户的积分中心，再填写用户编号、当前余额、差额和唯一批次。在同一连接逐句执行，脚本默认执行 `ROLLBACK`。只有更新账户和新增流水均为 1 且核对无误时，才在同一连接用 `COMMIT` 替代回滚。异常时立即回滚。默认参数不加分。不要与自动补差重复使用。
- 优先在提示框输入凭据。也可临时设置 `VALO_DEMO_USER`、`VALO_DEMO_ADMIN`、`VALO_DEMO_SECOND`、`VALO_DEMO_SEATA` 及对应的 `_PASSWORD` 变量。库存锁另需 `VALO_DEMO_DB_USER` 和 `VALO_DB_PASSWORD`。只在相应演示终端使用，用完关闭窗口。不要把密码写入脚本、命令历史或 Git。

## 维护和排查

- 改动脚本后，可在项目根目录运行 `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\tests\脚本安全检查.ps1`。该检查使用模拟进程和端口，不需要启动项目。

- 服务、端口、JVM 参数见 [Config.ps1](lib/Config.ps1)，中间件布局见 [Middleware.ps1](lib/Middleware.ps1)。默认根目录为 `D:\microServiceMiddleWare`，可用 `VALO_MIDDLEWARE_DIR` 覆盖。修改脚本端口时还需同步核对各组件和应用自己的配置。外置图片基址可用 `VITE_STORAGE_BASE` 指定。
- 日志在 `runtime/logs/组件名.log` 和对应的 `.log.err`。端口通但未就绪时先看对应日志。`runtime/pids` 里的 `.owner.json` 用于核对项目路径、PID、启动时间、程序路径及命令行摘要，单独的 `.pid` 不能授权停止。外部进程、旧版进程保留，请从原入口停止。MySQL 始终保留。业务进程的停止采用直接终止，先确保没有投稿、上传和兑换正在处理。
- [网络检查](lib/Network.ps1)、[进程管理](lib/Process.ps1)、[服务启动](lib/Services.ps1)、[接口检查](lib/Api.ps1) 由 [Runtime.ps1](lib/Runtime.ps1) 统一加载。`perf/` 下是独立的性能采样工具，启动采样使用 PowerShell 7，`-Restart` 会重启后端，不用于常规自检。
