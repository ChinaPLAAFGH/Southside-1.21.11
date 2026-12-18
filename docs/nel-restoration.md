# NEL 内置进服

入口位于 Southside 主菜单“NEL 内置进服”、原版主菜单原 Realms 按钮位置，以及多人游戏页左上角，避免与 ViaFabricPlus 的右上角入口重叠。

关闭 ClientSettings 的 Custom Main Menu 后，从多人游戏、设置或 NEL 页面返回时会重新检查当前开关，使用原版主菜单。主菜单路由在 setScreen 开始时只执行一次，不再挂到 currentScreen 的多处读写上。

## 公共组件

NEL 继续保留主菜单/多人游戏页入口与 Accounts / Interceptors 页面，控件直接复用现有 OneConfig 实现：

- 页面继承公共 Page，复用滚动、滚动条拖拽、裁剪和输入拦截。NelPage 只持有 NEL 页面宿主并绑定业务回调。
- 侧栏、表单操作、角色选择和列表操作均使用公共 BasicButton；已删除私有 MenuButton 与 RoleTabBar。
- 账号和连接行使用公共 BasicElement 背景及按钮，Open / Delete、Join / Stop 常驻显示；列表标题和操作区固定，列表内容独立滚动。
- 账号、密码、验证码和角色名称输入继续使用公共 TextInputField。输入框采用 16 号文字，密码输入掩码显示；控件字体和配色使用公共 Fonts / ColorPalette。
- 角色数量达到 3 个或更多时隐藏名称输入框和 Add，取消输入焦点并上移 Cancel；刷新或新增成功后按返回数量更新，不足 3 个时恢复添加入口。
- 账号查询/添加/删除、验证码、角色查询/新增/选择、进服与拦截器停止继续直接调用 NelService / NelRuntime。
- 不提供 COOKIES / FreeCookie 页面和 Restart NEL 按钮；默认服务器 ID 为 4661334467366178884。

界面早期从删除提交 8095affd0b56dbc82170b96246cdbdc3e401ba2f 的父版本迁移。本次按用户要求改用公共组件，控件样式以公共实现为准。

## 内嵌 Java SDK

依赖源码位于 `codexus/`，由 Gradle 子项目编译后嵌入成品。没有引入 gateway 模块，也没有启动 OpenNEL EXE、Gateway HTTP/WebSocket 控制服务或旧的 Relay 回连服务。

NelService 串行调度 SDK 操作；NelAccountManager 负责账号保存、选取和会话维护；NelRuntime 负责网易登录、角色、认证文件、组件准备与游戏连接。Cookie 和 4399 登录、图片验证码、删除账号、查询/创建角色、加入/关闭游戏连接均通过 Java 方法直接调用。

“直接调用”指客户端与 SDK 之间没有控制层网络。网易登录及进服仍使用正常网络请求，同 JVM 内 Interceptor 仍使用本地游戏套接字转接游戏连接。

SDK 适配：

- WPFLauncher(false) 禁用独立 Gateway 的账号会话上报。
- HeypixelProtocolPlugin.initializeEmbedded() 注册插件但不启动 23233 HTTP hook。
- ClassCatalog 默认 classpath 扫描限制在 codexus 包；客户端显式补充嵌套 JAR 的 packet 注册。
- JreService 使用 os.arch 检查架构，不读取环境变量。

客户端及 SDK 要求 Java 25。

账号凭证保存于游戏目录 Southside-nextgen-reborn/nel/accounts.json，按用户实际输入的登录方式保存：

- 输入 4399 账号和密码：保存 loginType=PASSWORD_4399、account 和 password；登录过程中 SDK 生成的 Cookie 仅用于换取网易会话，不写入账号记录。
- 密码留空、输入 Cookie：保存 loginType=COOKIE 和 cookie，不保存账号密码字段。
- 同一网易账号重新添加时替换其凭证类型和内容；保存仍采用临时文件与原子替换，写入失败回滚内存记录。
- 重新启动或会话续期失败后，按记录中的登录方式重新认证，并检查网易账号 ID 是否一致。密码认证要求验证码时，打开公共验证码表单，完成后继续原操作。
- 兼容旧版只有 id/channel/cookie 的记录，按 Cookie 登录读取。旧 Cookie 无法反推出账号密码；需要用账号密码重新添加一次，才会改为密码记录。

现有其他账号文件保留。SDK 的 .game_cache、resources/heypixel 和 MPay 文件仍采用 SDK 自身相对工作目录的路径。

## 验证范围

使用实际 Gradle 编译、打包与成品内容检查；不新增测试代码或脚本。字体文件曾与历史 Git 核对一致；当前控件使用公共组件的字号、交互和绘制实现。

本轮还使用实际 SDK JAR 手动执行了 Interceptor / Base1206 / Heypixel 的 packet 注册、initializeEmbedded 和 close；初始化完成并载入 55 类内置元数据。该检查未建立游戏连接。

本轮桌面控制工具返回 native pipe unavailable，未完成游戏内截图和点击验证。未使用真实网易账号验证登录、角色创建或实际进服；编译和打包不代表这些环节已通过。

## 连接端口修正（2026-11-22）

内置客户端连接的是同 JVM 的 Interceptor 本地入口，因此 127.0.0.1 正常，端口必须与实际监听一致。`getAvailablePort(0, ...)` 仍按“交给系统分配端口”的语义返回 0；如果要拿到具体端口，必须从 6445 等非零端口开始选择。

NelRuntime 使用 Gateway 同款的 `createInterceptor` 默认重载，从 6445 开始选择可用端口。端口探测在 Windows 上读取 netstat，在 Linux/macOS 上直接尝试绑定，因此客户端在这三个平台都能选择本地端口。创建后先检查监听地址，再上报游戏开始并存入连接列表；无效地址会关闭新建拦截器。NelScreen 的连接入口也拒绝无效地址和零端口，并显示错误。

使用项目实际 SDK JAR 在 Windows 手动执行：原调用返回端口 0、实际监听 60644；修正后两个同时存活的拦截器分别返回 6445 和 6446，均与底层 Channel.localAddress() 的监听端口一致。检查结束后已关闭这三个临时拦截器。Gradle :remapJar 编译打包成功。该验证覆盖本地代理创建、端口占用选择和实际监听地址，尚未覆盖真实网易鉴权、Minecraft 游戏连接和最终进服。

## 上游通道配置修正（2026-11-22）

客户端创建 Interceptor 时曾将 Socks5 参数传为 null，覆盖 SDK 的默认对象。SDK 的 GameConnection.initChannel 直接读取 Config.Socks5.Enabled，因此监听端口正常时仍会在连接远端服务器前抛出空指针。

NelRuntime 现传入 new EntitySocks5()，与 Gateway 默认行为一致：对象非空、Enabled=false，使用直接连接。继续使用从 6445 起的默认端口选择。

使用项目实际 SDK JAR 在 JShell 手动建立本地上游套接字，经 Interceptor 接入后，上游 accept 成功，GameConnection.ServerChannel 为 active，管线包含 splitter / handler / pre-encoder / encoder，Socks5.Enabled=false，未出现该空指针。检查结束已关闭全部临时套接字、拦截器与 JShell。本项覆盖 SDK 上游通道初始化和本地 TCP 转发连接，不代表真实网易鉴权或完整进服通过。

凭证记录使用项目 Gson 与已编译的 SavedAccount 实际序列化检查：旧记录解析为 COOKIE；密码记录输出字段为 id/channel/loginType/account/password；Cookie 记录输出字段为 id/channel/loginType/cookie。仅使用临时示例数据，未读取或改写用户账号文件。

## ViaFabricPlus 版本选择

安装 ViaFabricPlus 时，NEL 角色页和 Interceptors 页的 Join 都会给本次 ServerInfo 指定 1.20.6，然后交由 ViaFabricPlus 在连接时应用并在断开后恢复原先版本。没有安装时按原连接流程继续，不额外捆绑 ViaFabricPlus。适配加载失败会显示错误并取消本次连接。

接口依据本地 ViaFabricPlus-4.0.5-BACKPORT.jar 核对：IServerInfo.viaFabricPlus$forceVersion 接收 ProtocolVersion；其中 v1_20_5 代表 1.20.5/1.20.6 共用协议。未修改普通多人服务器连接入口或全局默认版本。
