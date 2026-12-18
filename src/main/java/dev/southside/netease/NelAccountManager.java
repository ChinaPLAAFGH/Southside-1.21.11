package dev.southside.netease;

import codexus.cipher.protocol.WPFLauncher;
import codexus.development.sdk.entities.EntityAvailableUser;
import codexus.development.sdk.manager.IUserManager;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.southside.data.RemoteAccount;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/** Gateway account storage and token maintenance, owned directly by the client. */
final class NelAccountManager implements IUserManager, AutoCloseable {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private final Path file;
    private final Map<String, SavedAccount> saved = new LinkedHashMap<>();
    private final Map<String, EntityAvailableUser> available = new ConcurrentHashMap<>();

    NelAccountManager(Path directory) throws IOException {
        file = directory.resolve("accounts.json");
        if (Files.isRegularFile(file)) {
            try {
                SavedAccount[] accounts = JSON.fromJson(Files.readString(file), SavedAccount[].class);
                if (accounts == null) throw new IllegalArgumentException("Empty account document");
                for (SavedAccount account : accounts) {
                    if (account == null)
                        throw new IllegalArgumentException("Invalid account record");
                    saved.put(account.id(), account);
                }
            } catch (RuntimeException error) {
                throw new IOException("无法读取 NEL accounts.json，原文件已保留", error);
            }
        }
        IUserManager.Current.Instance = this;
    }

    List<RemoteAccount> list() {
        return saved.values().stream().map(account -> new RemoteAccount(account.id(), account.channel(),
                available.containsKey(account.id()) ? "已登录" : "待登录")).toList();
    }

    void addCookie(WPFLauncher.CookieLogin login, String cookie) throws IOException {
        validateLogin(login);
        add(login, new SavedAccount(login.user().EntityId, login.channel(), LoginType.COOKIE, null, null, cookie));
    }

    void addPassword(WPFLauncher.CookieLogin login, String account, String password) throws IOException {
        validateLogin(login);
        add(login, new SavedAccount(login.user().EntityId, login.channel(), LoginType.PASSWORD_4399, account, password, null));
    }

    private void add(WPFLauncher.CookieLogin login, SavedAccount account) throws IOException {
        String id = account.id();
        SavedAccount previous = saved.put(id, account);
        try { save(); }
        catch (IOException error) { if (previous == null) saved.remove(id); else saved.put(id, previous); throw error; }
        activate(id, login.user().Token);
    }

    EntityAvailableUser select(String id, Authenticator authenticator) throws IOException {
        SavedAccount account = saved.get(id);
        if (account == null) throw new IOException("账号不存在，请重新添加");
        EntityAvailableUser active = available.get(id);
        if (active == null) {
            WPFLauncher.CookieLogin login = authenticator.login(account);
            validateLogin(login);
            if (!id.equals(login.user().EntityId)) throw new IOException("保存的登录信息与账号不匹配，请重新添加");
            activate(id, login.user().Token);
        }
        return available.get(id);
    }

    private static void validateLogin(WPFLauncher.CookieLogin login) throws IOException {
        if (login == null || login.user() == null || login.user().EntityId == null || login.user().EntityId.isBlank()
                || login.user().Token == null || login.user().Token.isBlank() || login.channel() == null)
            throw new IOException("网易登录未返回有效会话");
    }

    @FunctionalInterface
    interface Authenticator {
        WPFLauncher.CookieLogin login(SavedAccount account) throws IOException;
    }

    void remove(String id) throws IOException {
        SavedAccount previous = saved.remove(id);
        try { save(); }
        catch (IOException error) { if (previous != null) saved.put(id, previous); throw error; }
        available.remove(id);
    }

    private void activate(String id, String token) {
        var active = new EntityAvailableUser();
        active.UserId = id;
        active.AccessToken = token;
        active.LastLoginTime = System.currentTimeMillis();
        available.put(id, active);
    }

    void maintain(WPFLauncher launcher) {
        long expiration = System.currentTimeMillis() - TimeUnit.MINUTES.toMillis(30);
        for (var user : List.copyOf(available.values())) {
            if (user.LastLoginTime >= expiration) continue;
            try {
                var update = launcher.authenticationUpdateAsync(user.UserId, user.AccessToken).join();
                if (update == null || update.Token == null || update.Token.isBlank()) throw new IllegalStateException("Missing renewed token");
                activate(user.UserId, update.Token);
            } catch (RuntimeException error) {
                available.remove(user.UserId, user);
                System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING, "NEL 会话续期失败，需要重新登录账号 " + user.UserId);
            }
        }
    }

    @Override public EntityAvailableUser getAvailableUser(String id) { return available.get(id); }

    private void save() throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "accounts-", ".tmp");
        try {
            Files.writeString(temporary, JSON.toJson(saved.values()));
            try { Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }

    @Override public void close() {
        available.clear();
        if (IUserManager.Current.Instance == this) IUserManager.Current.Instance = null;
    }

    enum LoginType { COOKIE, PASSWORD_4399 }

    record SavedAccount(String id, String channel, LoginType loginType, String account, String password, String cookie) {
        SavedAccount {
            if (id == null || id.isBlank() || channel == null) throw new IllegalArgumentException("Invalid account record");
            // Existing records have no loginType and only contain a Cookie.
            if (loginType == null) loginType = LoginType.COOKIE;
            switch (loginType) {
                case COOKIE -> {
                    if (cookie == null || cookie.isBlank()) throw new IllegalArgumentException("Missing account Cookie");
                    account = null;
                    password = null;
                }
                case PASSWORD_4399 -> {
                    if (account == null || account.isBlank() || password == null || password.isEmpty())
                        throw new IllegalArgumentException("Missing account or password");
                    cookie = null;
                }
            }
        }

        @Override public String toString() { return "SavedAccount[id=" + id + ", loginType=" + loginType + "]"; }
    }
}
