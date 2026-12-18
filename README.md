# Southside-Reborn（离线 NeoForge 客户端）

这个分支移除了 Southside 原有的启动登录、原生鉴权 DLL、云端运行时代码下发、IRC/在线状态服务以及 HWID 硬件绑定。客户端启动时不再要求 Southside 账号，也不会连接 Southside 认证服务器。构建目标为 **Minecraft 1.21.11 + NeoForge**。

## 环境

- Minecraft Java Edition 1.21.11
- NeoForge 21.11.x
- JDK 25（构建和运行都需要）

一次构建同时生成 Linux x64 和 Windows x64 两个平台包，各包只包含对应平台的 NanoVG / ONNX Runtime 原生库。

## 构建

Linux（示例，按实际 JDK 路径调整）：

```bash
JAVA_HOME=/usr/lib/jvm/java-25-microsoft-openjdk ./gradlew build
```

Windows：

```powershell
.\gradlew.bat build
```

产物位于 `build/libs/`，一次构建同时生成两个平台包：

- `Southside1.21.11-linuxx64.jar`（Linux x64：Linux NanoVG / ONNX Runtime 原生库）
- `Southside1.21.11-winx64.jar`（Windows x64：Windows NanoVG / ONNX Runtime 原生库）

首次构建需要联网下载 Gradle、ModDevGradle、NeoForge userdev、Minecraft 和依赖；其中 `maven.neoforged.net` 在国内网络下可能无法直连，需要自备代理或镜像。

## 运行

把构建出的 mod JAR 放入 NeoForge 1.21.11 客户端的 `mods/` 目录（NeoForge 已自带所需的库，不需要额外安装 Fabric API）。启动游戏即可，不会弹出 Southside 登录窗口。

配置文件保存在游戏目录下的 `Southside-nextgen-reborn/`。

## 保留的功能

- 客户端模块、HUD、配置、命令和 Mixin 功能
- 网易 NEL 内置进服（需要自行添加网易账号；该功能只连接网易服务）
- 本地皮肤、贴图和音乐等不依赖 Southside 服务端的功能

## 已移除

- `src/main/native/`：Windows 原生登录窗口、凭据存储、HWID 和签名租约
- `wtf/southside/`、`dev/southside/bootstrap/`：WSS 传输、IRC、在线状态、云端通道和早期鉴权引导
- `dev/southside/auth/`、`dev/southside/cloud/`：客户端授权检查和云端运行时加载
- Fabric/NeoForge 的早期登录引导入口及相关 source set
- 随包发布的 `southside_auth.dll` 及其 VMProtect 产物
- `server/`：账号、卡密、HWID 绑定和云端下发的服务端
- `tool/`：原生 DLL 混淆与云运行时发布脚本
- `lib/`：旧的 Codexus 预编译 JAR（现在直接编译 `codexus/` 源码）
- 介绍登录、授权租约、云端运行时和远程部署的文档

## 已验证

- 源码已从 1.21.4 Fabric（Yarn 映射）移植到 1.21.11 NeoForge（Mojang 映射 + ModDevGradle）。
- `./gradlew build` 已通过，一次生成 `Southside1.21.11-linuxx64.jar` 和 `Southside1.21.11-winx64.jar`；已检查两个包分别只包含对应平台的 NanoVG / ONNX Runtime 原生库。
- 尚未完成游戏内完整实机验证，Windows 包未在 Windows 上实机启动测试。
- NEL 模块保留，但当前版本不可用，未修复。

## 许可证

本项目以 **GNU Affero General Public License v3.0（AGPL-3.0-only）** 开源，完整条款见 [LICENSE](LICENSE)。

- `codexus/` 模块来自 Codexus，按 AGPL-3.0 授权，原许可证见 [codexus/LICENSE](codexus/LICENSE)。
- 内嵌的 OneConfig 代码按 LGPL-3.0 及 Polyfrost 附加条款授权，原始版权与许可证声明保留在对应源文件中。
- 第三方依赖（Jackson、Netty、ONNX Runtime、JNA、JLayer、LWJGL 等）保留各自的许可证。
