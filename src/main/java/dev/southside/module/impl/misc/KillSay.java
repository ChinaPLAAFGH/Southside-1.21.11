package dev.southside.module.impl.misc;

import dev.southside.Southside;
import dev.southside.event.Stage;
import dev.southside.event.events.AttackEntityEvent;
import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.RemoveEntityEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public class KillSay extends Module {
    private static final Path CONFIG_FILE = Southside.DIRECTORY.toPath().resolve("killsay.txt");
    private static final Pattern RANDOM_PLACEHOLDER = Pattern.compile("\\{random(?::(\\d+))?}");
    private static final String RANDOM_CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final long ATTACK_TIMEOUT_MS = 15000L;
    private static final List<String> DEFAULT_MESSAGES = List.of(
            "# KillSay新建文本文档。{name} 是击杀玩家名称占位符, {random} 随机5个字符, {random:10} 随机10个字符",
            "Ｌ {name}!",
            "ＦＷ {name}",
            "{name} 不要忘记每天朗读《欣欣茎》！",
            "{name} 一破！卧龙出山 你已被 southside 客户端击毙",
            "{name} 双连！一战成名 你已被 southside 客户端击毙",
            "{name} 三连！举世皆惊 你已被 southside 客户端击毙",
            "{name} 四连！天下无敌 你已被 southside 客户端击毙",
            "{name} 五连！诛天灭地 你已被 southside 客户端击毙");

    private final Map<Integer, Long> lastAttackTimes = new ConcurrentHashMap<>();
    private final Random random = new Random();
    private volatile List<String> killMessages = List.of();

    public KillSay() {
        super(Category.Misc, "KillSay", "击杀玩家后发送自定义消息");
        createConfigIfMissing();
    }

    private void createConfigIfMissing() {
        if (Files.exists(CONFIG_FILE)) {
            return;
        }
        try {
            Files.createDirectories(CONFIG_FILE.getParent());
            Files.write(CONFIG_FILE, DEFAULT_MESSAGES, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException exception) {
            Southside.LOGGER.warn("Failed to create killsay.txt", exception);
        }
    }

    @Override
    public void onEnable() {
        loadMessages();
        lastAttackTimes.clear();
    }

    private void loadMessages() {
        List<String> loaded = new ArrayList<>();
        try {
            if (Files.exists(CONFIG_FILE)) {
                for (String line : Files.readAllLines(CONFIG_FILE, StandardCharsets.UTF_8)) {
                    String message = line.trim();
                    if (!message.isEmpty() && !message.startsWith("#")) {
                        loaded.add(message);
                    }
                }
            }
        } catch (IOException exception) {
            Southside.LOGGER.warn("Failed to load killsay.txt", exception);
        }
        killMessages = List.copyOf(loaded);
    }

    private String replaceRandomPlaceholders(String message) {
        Matcher matcher = RANDOM_PLACEHOLDER.matcher(message);
        StringBuilder output = new StringBuilder();
        while (matcher.find()) {
            int length = 5;
            if (matcher.group(1) != null) {
                try {
                    length = Integer.parseInt(matcher.group(1));
                } catch (NumberFormatException ignored) {
                    length = 50;
                }
            }
            length = Math.clamp(length, 1, 50);
            StringBuilder replacement = new StringBuilder(length);
            for (int index = 0; index < length; index++) {
                replacement.append(RANDOM_CHARACTERS.charAt(random.nextInt(RANDOM_CHARACTERS.length())));
            }
            matcher.appendReplacement(output, replacement.toString());
        }
        matcher.appendTail(output);
        return output.toString();
    }

    @EventHandler
    public void onAttackEntity(AttackEntityEvent event) {
        if (event.phase == Stage.POST && event.entity instanceof Player
                && event.entity != mc.player && !AntiBot.isBot(event.entity)) {
            lastAttackTimes.put(event.entity.getId(), System.currentTimeMillis());
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (mc.level != null && mc.player != null
                && event.getPacket() instanceof ClientboundEntityEventPacket status && status.getEventId() == 3) {
            sendKillMessage(status.getEntity(mc.level));
        }
    }

    @EventHandler
    public void onRemoveEntity(RemoveEntityEvent event) {
        sendKillMessage(event.entity);
    }

    private void sendKillMessage(Entity entity) {
        if (!(entity instanceof Player player) || mc.level == null || mc.player == null
                || player == mc.player || AntiBot.isBot(player)
                || lastAttackTimes.remove(player.getId()) == null) {
            return;
        }
        List<String> messages = killMessages;
        if (mc.getConnection() == null || messages.isEmpty()) {
            return;
        }
        String name = player.getGameProfile() != null
                ? player.getGameProfile().name() : player.getName().getString();
        String template = messages.get(random.nextInt(messages.size())).replace("{name}", name);
        mc.getConnection().sendChat(replaceRandomPlaceholders(template));
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (event.getState() == Stage.POST && !lastAttackTimes.isEmpty()) {
            long now = System.currentTimeMillis();
            lastAttackTimes.entrySet().removeIf(entry -> now - entry.getValue() > ATTACK_TIMEOUT_MS);
        }
    }

    @EventHandler
    public void onSetWorld(SetWorldEvent event) {
        lastAttackTimes.clear();
    }

    @Override
    public void onDisable() {
        lastAttackTimes.clear();
    }
}
