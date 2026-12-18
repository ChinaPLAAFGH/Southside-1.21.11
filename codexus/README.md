# Codexus 源码模块

从 `F:/Codexus/java` 的 `dd3048903ba764d1a7305377a9f3ef2d18ad149a` 导入生产源码、资源和 LICENSE。源码在当前仓库内独立维护；构建不依赖 F 盘原项目，也没有复制账号、Cookie、设备数据、缓存、Git 元数据或测试代码/依赖。

| Gradle 项目 | 职责 | 客户端发布 |
| --- | --- | --- |
| `:codexus:csharpsup` | .NET 兼容工具和 JSON 编解码 | 合入主 JAR |
| `:codexus:development-sdk` | 连接、数据包、插件与事件 API | 合入主 JAR |
| `:codexus:cipher` | 网易认证、加密与 OCR | 合入主 JAR |
| `:codexus:interceptors` | 本地游戏连接转发 | 合入主 JAR |
| `:codexus:game-launcher` | 游戏认证资源与启动工具 | 合入主 JAR |
| `:codexus:plugin-base1206` | 基础协议插件 | 合入主 JAR |
| `:codexus:plugin-heypixel` | Heypixel 协议插件 | 合入主 JAR |
| `:codexus:gateway` | 原项目独立 Gateway 应用 | 单独构建，不作为客户端依赖 |

在 IDE 中重新加载根 Gradle 项目即可显示全部模块。直接修改各模块的 `src/main/java`，无需手工重新制作 lib JAR。

```powershell
.\gradlew.bat remapJar
.\gradlew.bat :codexus:gateway:installDist
```

客户端直接依赖源码模块，并把类和资源写入外层发布 JAR。`lib/codexus-*.jar` 保留为历史文件，已经退出依赖解析和打包。第三方 Jackson、Netty、ONNX、JNA 等仍按原方式打包；客户端与 Gateway 均仅保留 Windows x64 ONNX 原生资源。

发布混淆直接使用 `tool/obfuscate-southside.py` 的既有 profile。Codexus 类参与类名、控制流、字符串和引用变换；按反射调用要求保留 JSON/协议公开字段、部分 getter/setter、枚举数值入口和 JNA 方法。构建自动生成 `META-INF/codexus/classes`，混淆时改写类索引和 ServiceLoader 文件。打包检查核对索引完整性、服务提供者构造器、协议字段/方法签名和公开字段顺序，避免生成无法发现协议实现的包。

Gateway 的源码和资源完整导入，但它的独立分发不经过客户端 ZKM 脚本。客户端用到的全部七个模块会一起混淆。cloud profile 会按现有规则分拆这些类；新云端构建必须与对应的运行包一起发布。

保留上游许可证见 [LICENSE](LICENSE)。
