package dev.southside.netease;

import codexus.base1206.plugin.Base1206;
import codexus.cipher.connection.NetEaseConnection;
import codexus.cipher.entities.Entity;
import codexus.cipher.entities.EntityResponse;
import codexus.cipher.entities.wpflauncher.netgame.*;
import codexus.cipher.protocol.*;
import codexus.cipher.utils.GameVersionConverter;
import codexus.cipher.utils.exception.CaptchaException;
import codexus.csharpsup.DotNetJson;
import codexus.development.sdk.entities.EntityAvailableUser;
import codexus.development.sdk.entities.EntitySocks5;
import codexus.development.sdk.manager.PacketManager;
import codexus.development.sdk.utils.ClassCatalog;
import codexus.game.launcher.services.java.InstallerService;
import codexus.game.launcher.utils.GameVersionUtil;
import codexus.heypixel.plugin.HeypixelProtocolPlugin;
import codexus.interceptors.Interceptor;
import dev.southside.data.*;
import dev.southside.netease.skin.NelSkins;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;

/** Direct SDK calls. There is no Gateway transport or external NEL process. */
public final class NelRuntime implements AutoCloseable {
    private final NelAccountManager accounts;
    private final Map<String, Game> games = new LinkedHashMap<>();
    private final Consumer<String> progress;
    private WPFLauncher launcher;
    private Pc4399 pc4399;
    private HeypixelProtocolPlugin heypixel;
    private boolean queryInitialized;
    private String selectedAccount;

    NelRuntime(Path directory, Consumer<String> progress) throws IOException {
        this.accounts = new NelAccountManager(directory);
        this.progress = progress;
    }

    private void initializeQuery() {
        if (!queryInitialized) { progress.accept("正在初始化网易登录服务…"); InternalQuery.initialize(); queryInitialized = true; }
    }

    private WPFLauncher launcher() {
        if (launcher == null) {
            initializeQuery();
            // Account reporting belongs to the standalone Gateway; it is not used by the client.
            launcher = new WPFLauncher(false);
        }
        return launcher;
    }

    public List<RemoteAccount> listAccounts() { return accounts.list(); }

    public List<RemoteAccount> deleteAccount(String id) throws IOException {
        accounts.remove(id);
        for (Game game : List.copyOf(games.values())) if (game.accountId().equals(id)) shutdownGame(game.interceptor().Identifier.toString());
        if (id.equals(selectedAccount)) selectedAccount = null;
        return accounts.list();
    }

    public void selectAccount(String id) throws IOException {
        accounts.select(id, account -> authenticateSavedAccount(account, null, null));
        selectedAccount = id;
    }

    public void loginWithCookie(String cookie) throws IOException {
        progress.accept("正在登录网易账号…");
        var login = launcher().loginWithCookie(cookie);
        accounts.addCookie(login, cookie);
        selectedAccount = login.user().EntityId;
    }

    public String login4399(String account, String password, String sessionId, String captcha) throws IOException {
        WPFLauncher.CookieLogin login;
        try { login = authenticate4399(account, password, sessionId, captcha); }
        catch (CaptchaException error) { return newCaptchaId(); }
        // The SDK's intermediate Cookie is only used to obtain a session, never persisted here.
        accounts.addPassword(login, account, password);
        selectedAccount = login.user().EntityId;
        return "";
    }

    public String completeAccountLogin(String id, String sessionId, String captcha) throws IOException {
        try { accounts.select(id, account -> authenticateSavedAccount(account, sessionId, captcha)); }
        catch (AccountCaptchaRequiredException error) { return error.sessionId(); }
        selectedAccount = id;
        return "";
    }

    private WPFLauncher.CookieLogin authenticateSavedAccount(NelAccountManager.SavedAccount account,
                                                            String sessionId, String captcha) throws IOException {
        if (account.loginType() == NelAccountManager.LoginType.COOKIE) {
            progress.accept("正在登录网易账号…");
            return launcher().loginWithCookie(account.cookie());
        }
        try { return authenticate4399(account.account(), account.password(), sessionId, captcha); }
        catch (CaptchaException error) { throw new AccountCaptchaRequiredException(account.id(), newCaptchaId()); }
    }

    private WPFLauncher.CookieLogin authenticate4399(String account, String password, String sessionId,
                                                    String captcha) throws IOException {
        initializeQuery();
        if (pc4399 == null) {
            var created = new Pc4399();
            try { created.MPay.configure("EEkEEXLymcNjM42yLY3Bn6AO15aGy4yq", "4399pc").join(); pc4399 = created; }
            catch (RuntimeException error) { created.close(); throw error; }
        }
        progress.accept("正在登录 4399…");
        String cookie;
        try { cookie = pc4399.loginWithPasswordAsync(account, password, sessionId, sessionId == null ? null : captcha).join(); }
        catch (RuntimeException error) {
            Throwable cause = error;
            while (cause instanceof java.util.concurrent.CompletionException && cause.getCause() != null) cause = cause.getCause();
            if (cause instanceof CaptchaException challenge) throw challenge;
            throw error;
        }
        progress.accept("正在登录网易账号…");
        return launcher().loginWithCookie(cookie);
    }

    private static String newCaptchaId() { return UUID.randomUUID().toString().replace("-", ""); }

    public static final class AccountCaptchaRequiredException extends IOException {
        private final String accountId;
        private final String sessionId;

        private AccountCaptchaRequiredException(String accountId, String sessionId) {
            super("保存的账号需要验证码，请完成验证后继续");
            this.accountId = accountId;
            this.sessionId = sessionId;
        }

        public String accountId() { return accountId; }
        public String sessionId() { return sessionId; }
    }

    public List<ServerRole> openServer(String serverId) throws IOException {
        var user = selectedUser();
        var response = launcher().queryNetGameCharacters(user.UserId, user.AccessToken, serverId);
        requireSuccess(response);
        if (response.Data == null) throw new IOException("网易未返回角色列表");
        return Arrays.stream(response.Data).map(role -> new ServerRole(role.Name, role.Name)).toList();
    }

    public List<ServerRole> createRole(String serverId, String name) throws IOException {
        var user = selectedUser();
        launcher().createCharacter(user.UserId, user.AccessToken, serverId, name);
        return openServer(serverId);
    }

    public ServerEndpoint joinGame(String serverId, ServerRole role) throws Exception {
        var user = selectedUser();
        for (Game game : games.values()) {
            if (game.accountId().equals(user.UserId) && game.serverId().equals(serverId) && game.role().equals(role.name())) {
                NelSkins.register(game.interceptor().getLocalPort(), serverId, role.name(), user.UserId, user.AccessToken);
                return endpoint(game.interceptor());
            }
        }
        progress.accept("正在获取服务器地址和版本…");
        var details = requireData(launcher().queryNetGameDetailById(user.UserId, user.AccessToken, serverId));
        var address = requireData(launcher().getNetGameServerAddress(user.UserId, user.AccessToken, serverId));
        if (address.Ip == null || address.Ip.isBlank() || address.Port <= 0) throw new IOException("服务器未返回可用地址");
        EnumGameVersion version = selectVersion(details.McVersionList);
        String versionName = GameVersionUtil.getGameVersionFromEnum(version);
        progress.accept("正在准备网易 " + versionName + " 认证数据…");
        InstallerService.prepareAuthentication(user.UserId, user.AccessToken, launcher(), version).join();
        progress.accept("正在准备服务器组件…");
        String mods = DotNetJson.serialize(InstallerService.installGameMods(user.UserId, user.AccessToken, version, launcher(), serverId, false).join());
        initializePlugins();
        progress.accept("正在建立内置游戏连接…");
        // Match Gateway defaults: disabled SOCKS5 config and port selection from 6445 upward.
        // The SDK dereferences Socks5 when opening the upstream channel, so it must not be null.
        Interceptor interceptor = Interceptor.createInterceptor(false, new EntitySocks5(), mods, serverId, details.Name, versionName,
                address.Ip, address.Port, role.name(), user.UserId, user.AccessToken, (config, certificate) -> {
                    var current = accounts.getAvailableUser(config.UserId);
                    if (current == null) throw new IllegalStateException("网易登录已过期，请重新选择账号");
                    NetEaseConnection.createAuthenticatorAsync(certificate, config.GameId, config.ServerVersion, config.ModInfo,
                            "", Integer.parseInt(current.UserId), current.AccessToken, () -> { }).join();
                });
        try {
            ServerEndpoint endpoint = endpoint(interceptor);
            InterConn.gameStart(user.UserId, user.AccessToken, serverId).join();
            NelSkins.register(interceptor.getLocalPort(), serverId, role.name(), user.UserId, user.AccessToken);
            games.put(interceptor.Identifier.toString(), new Game(user.UserId, serverId, role.name(), interceptor));
            return endpoint;
        } catch (RuntimeException error) { interceptor.close(); throw error; }
    }

    private static EnumGameVersion selectVersion(EntityMcVersion[] versions) throws IOException {
        if (versions == null || versions.length == 0) throw new IOException("服务器未返回支持的游戏版本");
        // Prefer the current client's version; otherwise use the server's first advertised Java version.
        for (EntityMcVersion version : versions) if (net.minecraft.SharedConstants.getCurrentVersion().name().equals(version.Name)) return GameVersionConverter.convert(version.McVersionId);
        for (EntityMcVersion version : versions) {
            EnumGameVersion value = GameVersionConverter.convert(version.McVersionId);
            if (GameVersionUtil.getGameVersionFromEnum(value).startsWith("1.")) return value;
        }
        throw new IOException("该服务器没有可用的 Java 版协议");
    }

    private void initializePlugins() throws Exception {
        if (heypixel != null) return;
        progress.accept("正在初始化内置协议插件…");
        Interceptor.ensureLoaded();
        // The generated index works with source modules and renamed cloud class directories.
        PacketManager.Instance.registerPacketClasses(ClassCatalog.classPathClasses());
        new Base1206().onInitialize();
        var plugin = new HeypixelProtocolPlugin();
        try { plugin.initializeEmbedded(); heypixel = plugin; }
        catch (RuntimeException | Error error) { plugin.close(); throw error; }
    }

    public List<InterceptedGame> games() {
        return games.values().stream().map(game -> new InterceptedGame(game.accountId(), game.serverId(), game.role(),
                endpoint(game.interceptor()).address(), game.interceptor().Identifier.toString())).toList();
    }

    public List<InterceptedGame> shutdownGame(String guid) {
        Game game = games.remove(guid);
        if (game != null) {
            NelSkins.unregister(game.interceptor().getLocalPort());
            game.interceptor().close();
        }
        return games();
    }

    private EntityAvailableUser selectedUser() throws IOException {
        if (selectedAccount == null) throw new IOException("请先选择网易账号");
        return accounts.select(selectedAccount, account -> authenticateSavedAccount(account, null, null));
    }

    void maintain() {
        if (launcher != null) accounts.maintain(launcher);
        for (Game game : games.values()) {
            var user = accounts.getAvailableUser(game.accountId());
            NelSkins.refresh(game.interceptor().getLocalPort(), game.accountId(), user == null ? null : user.AccessToken);
        }
    }

    private static ServerEndpoint endpoint(Interceptor interceptor) {
        String address = interceptor.getLocalAddress();
        int port = interceptor.getLocalPort();
        if (address == null || address.isBlank() || port < 1 || port > 65535) {
            throw new IllegalStateException("内置拦截器未返回有效监听地址，请关闭连接后重新进服");
        }
        return new ServerEndpoint(address + ":" + port, interceptor.Identifier.toString());
    }

    private static void requireSuccess(EntityResponse response) throws IOException {
        if (response == null) throw new IOException("网易服务未返回响应");
        if (response.Code != 0) throw new IOException(response.Message == null || response.Message.isBlank() ? "网易服务错误：" + response.Code : response.Message);
    }

    private static <T> T requireData(Entity<T> response) throws IOException {
        requireSuccess(response);
        if (response.Data == null) throw new IOException("网易服务返回空数据");
        return response.Data;
    }

    @Override public void close() {
        for (Game game : games.values()) {
            NelSkins.unregister(game.interceptor().getLocalPort());
            game.interceptor().close();
        }
        games.clear();
        if (heypixel != null) { heypixel.close(); heypixel = null; }
        accounts.close();
        if (pc4399 != null) pc4399.close();
        if (launcher != null) launcher.close();
    }

    private record Game(String accountId, String serverId, String role, Interceptor interceptor) {}
}
