package dev.southside.gui;

import dev.southside.utils.compat.IasAccountScreenFactory;
import dev.southside.netease.NelScreen;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;

public final class SouthsideMenuScreen extends Screen {
    private int contentTop;

    public SouthsideMenuScreen() {
        super(Component.literal("Southside"));
    }

    @Override
    protected void init() {
        contentTop = Math.max(20, (height - 325) / 2);
        int y = contentTop + 66;
        int x = 34;
        int buttonWidth = width - x * 2;
        addRenderableWidget(Button.builder(Component.translatable("menu.singleplayer"),
                button -> minecraft.setScreen(new SelectWorldScreen(this))).bounds(x, y, buttonWidth, 32).build());
        addRenderableWidget(Button.builder(Component.translatable("menu.multiplayer"), button -> minecraft.setScreen(
                minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this)))
                .bounds(x, y + 40, buttonWidth, 32).build());
        addRenderableWidget(Button.builder(Component.literal("NEL 内置进服"),
                button -> minecraft.setScreen(new NelScreen(this)))
                .bounds(x, y + 80, buttonWidth, 32).build());
        addRenderableWidget(Button.builder(Component.translatable("menu.options"),
                button -> minecraft.setScreen(new OptionsScreen(this, minecraft.options)))
                .bounds(x, y + 120, buttonWidth, 32).build());
        int quitY = y + 160;
        if (ModList.get().isLoaded("ias")) {
            addRenderableWidget(Button.builder(Component.literal("账号管理"),
                    button -> minecraft.setScreen(IasAccountScreenFactory.createAccountScreen(this)))
                    .bounds(x, quitY, buttonWidth, 32).build());
            quitY += 40;
        }
        addRenderableWidget(Button.builder(Component.translatable("menu.quit"), button -> minecraft.stop())
                .bounds(x, quitY, buttonWidth, 32).build());
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
