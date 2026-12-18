# 内置 NEL：客户端直连网易皮肤

当前客户端直接使用已登录的网易账号查询玩家皮肤，从网易 CDN 下载 PNG，然后通过 Mixin 覆盖当前玩家条目的材质。此流程不请求 Southside 服务端、不调用 MineSkin，也不需要 Mojang 皮肤签名。

## 数据流

1. 在 NEL 玩家列表 `ADD_PLAYER` 处理后查询当前服务器角色的 `skin_id` 和 `skin_mode`。
2. 通过网易 `user-item-download-v2` 取得资源 URL，由客户端直接从网易 CDN 下载，限制响应大小并验证 PNG 尺寸。
3. 在后台线程解码图片，将符合比例的高清图片采样为 64 像素宽，复用 Minecraft 的皮肤处理方法转换 64×32 旧版布局及基础层透明度。
4. 在渲染线程注册 `NativeImageBackedTexture`；玩家条目的动态 supplier 返回本地材质及网易提供的粗臂/细臂模型。玩家实体、TAB 等共用同一条目。
5. 同会话相同皮肤共用下载与材质；断开游戏或关闭 NEL 中转时释放 GPU 材质，阻止旧请求在新会话中应用。失败后保留默认皮肤并在后续查询重试。

本地皮肤不会写入 GameProfile 的签名属性，也不会标记成 Mojang 已签名材质；普通服务器的皮肤签名逻辑保持原样。NEL 的回退使用默认皮肤，不再为了回退向 Mojang 请求原有的签名皮肤。PlayerAppearance 模块仍可覆盖自己的皮肤和披风。此改变只影响当前客户端看到的外观，不向游戏服务器或其他客户端广播。

## 日志标记

- `NEL skin session registered ... (direct CDN textures)`：已进入当前直连皮肤流程。
- `NEL direct skin loaded ...`：已完成网易 PNG 下载、转换及本地材质注册。
- `NEL direct skin applied ...`：玩家条目的材质 supplier 已更新。
- `NEL skin lookup found no matching Java skin ...`：网易查询未返回匹配的普通 Java 皮肤。
- `NEL skin for ... is unavailable ...`：网易查询或本地加载失败。

## 构建验证

`./gradlew build` 会同时编译客户端与 NEL 相关代码。当前流程没有额外的原生 DLL 或皮肤缓存构建步骤。未启动游戏验证网易查询、GPU 上传或最终显示，因此不把编译通过视为游戏实测成功。
