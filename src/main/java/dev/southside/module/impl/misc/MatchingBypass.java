package dev.southside.module.impl.misc;

import dev.southside.event.events.PacketEvent;
import dev.southside.event.events.PlayerEntityTickEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.orbit.EventHandler;
import dev.southside.utils.ChatUtils;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundPlayerChatPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;

public class MatchingBypass extends Module {
    private static final Pattern PLAYER_COUNT = Pattern.compile("\\(\\s*(\\d+)\\s*/\\s*(\\d+)\\s*\\)");
    private static final long MATCH_DELAY_MS = 5000L;

    private int currentGameCount = -1;
    private int maxGameCount = -1;
    private long joinMessageTime = -1L;
    private boolean pendingBypass;

    public MatchingBypass() {
        super(Category.Misc, "MatchingBypass",false,false);
    }

    private boolean isOnGlassBlock() {
        if (mc.level == null || mc.player == null) {
            return false;
        }
        BlockPos position = mc.player.blockPosition();
        return isGlassAt(position.below()) || isGlassAt(position.above());
    }

    private boolean isGlassAt(BlockPos position) {
        return mc.level.getBlockState(position).getBlock().toString().toLowerCase(Locale.ROOT).contains("glass");
    }

    private void parseJoinCountMessage(String message) {
        if (!message.contains("加入了游戏")) {
            return;
        }
        Matcher counts = PLAYER_COUNT.matcher(message);
        if (!counts.find()) {
            return;
        }
        int currentCount;
        int maxCount;
        try {
            currentCount = Integer.parseInt(counts.group(1));
            maxCount = Integer.parseInt(counts.group(2));
        } catch (NumberFormatException ignored) {
            return;
        }
        currentGameCount = currentCount;
        maxGameCount = maxCount;
        joinMessageTime = System.currentTimeMillis();
        pendingBypass = true;
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.getPacket() instanceof ClientboundPlayerChatPacket message) {
            parseJoinCountMessage(message.body().content());
        } else if (event.getPacket() instanceof ClientboundSystemChatPacket message) {
            parseJoinCountMessage(message.content().getString());
        }
    }

    @EventHandler
    public void onPlayerEntityTick(PlayerEntityTickEvent event) {
        if (!pendingBypass || System.currentTimeMillis() - joinMessageTime < MATCH_DELAY_MS) {
            return;
        }
        if (mc.player != null && mc.player.connection != null && isOnGlassBlock()
                && currentGameCount < maxGameCount && currentGameCount <= 7) {
            mc.player.connection.sendCommand("play swrsolo");
            ChatUtils.info("bypass");
        }
        pendingBypass = false;
        currentGameCount = -1;
        maxGameCount = -1;
    }
}
