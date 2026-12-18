package dev.southside.netease.ui;

import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.gui.elements.text.TextInputField;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import dev.southside.data.RemoteAccount;
import dev.southside.data.ServerRole;
import dev.southside.netease.NelScreen;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Account details and character selection using shared OneConfig controls. */
public final class AccountDetailsPage extends NelPage {
    private static final int MAX_ROLES = 3;
    private final RemoteAccount account;
    private final String serverId;
    private final BasicButton joinButton, addButton, refreshButton, cancelButton;
    private final TextInputField nameField = new TextInputField(300, 48, "name", false, false);
    private final List<BasicButton> roleButtons = new ArrayList<>();
    private List<ServerRole> roles = List.of();
    private int selectedRole;
    private boolean rolesLoaded;

    public AccountDetailsPage(NelScreen screen, AccountListPage parent, RemoteAccount account, String serverId) {
        super(screen, "AccountDetails");
        this.account = account;
        this.serverId = serverId;
        nameField.setFontSize(16);
        joinButton = button(100, BasicButton.SIZE_40, "Join", this::joinSelectedRole);
        joinButton.disable(true);
        addButton = button(100, BasicButton.SIZE_48, "Add", this::createRole);
        refreshButton = button(100, BasicButton.SIZE_40, "Refresh", this::refreshRoles);
        cancelButton = button(100, BasicButton.SIZE_40, "Cancel", () -> screen.showPage(parent));
        refreshButton.setColorPalette(ColorPalette.SECONDARY);
        cancelButton.setColorPalette(ColorPalette.SECONDARY);
    }

    public void refreshRoles() {
        screen.run("Fetching roles..", runtime -> {
            runtime.selectAccount(account.entityId());
            return runtime.openServer(serverId);
        }, this::setRoles);
    }

    private void setRoles(List<ServerRole> value) {
        String previousRole = roles.isEmpty() ? null : roles.get(selectedRole).id();
        roles = List.copyOf(value);
        rolesLoaded = true;
        selectedRole = 0;
        roleButtons.clear();
        for (int index = 0; index < roles.size(); index++) {
            int roleIndex = index;
            BasicButton roleButton = new BasicButton(300, BasicButton.SIZE_40, roles.get(index).name(),
                    BasicButton.ALIGNMENT_LEFT, ColorPalette.SECONDARY);
            roleButton.setClickAction(() -> screen.defer(() -> selectRole(roleIndex)));
            roleButtons.add(roleButton);
            if (roles.get(index).id().equals(previousRole)) selectedRole = index;
        }
        selectRole(selectedRole);
        joinButton.disable(roles.isEmpty());
        addButton.disable(!canCreateRole());
        if (!canCreateRole()) {
            nameField.setToggled(false);
            nameField.onClose();
        }
    }

    private void selectRole(int index) {
        selectedRole = index;
        for (int i = 0; i < roleButtons.size(); i++) {
            roleButtons.get(i).setColorPalette(i == index ? ColorPalette.PRIMARY : ColorPalette.SECONDARY);
        }
    }

    private boolean canCreateRole() { return roles.size() < MAX_ROLES; }

    private void createRole() {
        if (!canCreateRole()) return;
        String name = nameField.getInput().trim();
        if (name.isEmpty()) { screen.showError("请输入角色名称"); return; }
        screen.run("Creating..", runtime -> {
            runtime.selectAccount(account.entityId());
            return runtime.createRole(serverId, name);
        }, this::setRoles);
    }

    private void joinSelectedRole() {
        if (roles.isEmpty()) { screen.showError("请选择角色"); return; }
        ServerRole role = roles.get(selectedRole);
        screen.run("Joining..", runtime -> {
            runtime.selectAccount(account.entityId());
            return runtime.joinGame(serverId, role);
        }, screen::connect);
    }

    @Override public void draw(long vg, int x, int y, InputHandler input) {
        var renderer = NanoVGHelper.INSTANCE;
        renderer.drawText(vg, "Account - " + account.entityId(), x + 45, y + 40, -1, 28, Fonts.BOLD);
        renderer.drawLine(vg, x + 55, y + 70, x + 1021, y + 70, 1, -14539994);
        float labelX = x + 95;
        float controlX = labelX + renderer.getTextWidth(vg, "CHARACTERS: ", 20, Fonts.SEMIBOLD) + 15;
        renderer.drawText(vg, "SERVER ID: ", labelX, y + 115, Integer.MAX_VALUE, 20, Fonts.SEMIBOLD);
        renderer.drawText(vg, serverId, controlX, y + 115, -855638017, 20, Fonts.SEMIBOLD);
        renderer.drawText(vg, "CHANNEL: ", labelX, y + 175, Integer.MAX_VALUE, 20, Fonts.SEMIBOLD);
        renderer.drawText(vg, account.channel().toUpperCase(Locale.ROOT), controlX, y + 175, -855638017, 20, Fonts.SEMIBOLD);
        renderer.drawText(vg, "CHARACTERS: ", labelX, y + 235, Integer.MAX_VALUE, 20, Fonts.SEMIBOLD);
        if (roleButtons.isEmpty()) {
            renderer.drawText(vg, rolesLoaded ? "No characters" : "Unfetched", controlX, y + 235, -855638017, 16, Fonts.REGULAR);
        } else {
            for (int i = 0; i < roleButtons.size(); i++) roleButtons.get(i).draw(vg, controlX, y + 215 + i * 48, input);
        }
        float actionsY = y + 235 + Math.max(140, roleButtons.size() * 48);
        refreshButton.draw(vg, controlX, actionsY, input);
        joinButton.draw(vg, controlX + refreshButton.getWidth() + 10, actionsY, input);
        float formY = actionsY + joinButton.getHeight() + 20;
        if (canCreateRole()) {
            nameField.draw(vg, controlX, formY, input);
            addButton.draw(vg, controlX + nameField.getWidth() + 10, formY, input);
            formY += nameField.getHeight() + 20;
        }
        cancelButton.draw(vg, controlX, formY, input);
    }

    @Override public int getMaxScrollHeight() { return Math.max(728, 480 + roleButtons.size() * 48); }
    @Override public void onKeyPressed(int key) { if (canCreateRole()) nameField.keyPressed(key); }
    @Override public void onCharTyped(int codePoint) { if (canCreateRole()) nameField.charTyped(codePoint); }
    @Override public void onMouseClicked(double x, double y, int button) { if (canCreateRole()) nameField.onClick(button); }
    @Override public void onMouseReleased(double x, double y, int button) { if (canCreateRole()) nameField.onMouseReleased(button); }
    @Override public boolean onEscape() { return canCreateRole() && nameField.onEscape(); }
    @Override public void finishUpAndClose() {
        super.finishUpAndClose();
        nameField.setToggled(false);
        nameField.onClose();
    }
}
