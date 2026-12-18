package dev.southside.netease.ui;

import cc.polyfrost.oneconfig.gui.elements.BasicButton;
import cc.polyfrost.oneconfig.gui.elements.BasicElement;
import cc.polyfrost.oneconfig.renderer.NanoVGHelper;
import cc.polyfrost.oneconfig.renderer.font.Fonts;
import cc.polyfrost.oneconfig.utils.InputHandler;
import cc.polyfrost.oneconfig.utils.color.ColorPalette;
import dev.southside.data.RemoteAccount;
import dev.southside.netease.NelRuntime;
import dev.southside.netease.NelScreen;
import java.util.ArrayList;
import java.util.List;

/** Account list using shared page scrolling, surfaces and action buttons. */
public final class AccountListPage extends NelPage {
    private final BasicButton refreshButton, addButton;
    private final List<AccountRow> rows = new ArrayList<>();

    public AccountListPage(NelScreen screen) {
        super(screen, "Accounts");
        refreshButton = button(100, BasicButton.SIZE_40, "Refresh", this::refreshAccounts);
        refreshButton.setColorPalette(ColorPalette.SECONDARY);
        addButton = button(128, BasicButton.SIZE_40, "Add account", () -> screen.showPage(new AddAccountPage(screen, this)));
    }

    public void refreshAccounts() { screen.run("Fetching..", NelRuntime::listAccounts, this::setAccounts); }
    private void setAccounts(List<RemoteAccount> accounts) {
        rows.clear();
        for (RemoteAccount account : accounts) rows.add(new AccountRow(account));
    }

    @Override public int getMaxScrollHeight() { return Math.max(728, 128 + rows.size() * 76); }
    @Override public int drawStatic(long vg, int x, int y, InputHandler input) {
        var renderer = NanoVGHelper.INSTANCE;
        renderer.drawText(vg, "Accounts", x + 45, y + 40, -1, 28, Fonts.BOLD);
        refreshButton.draw(vg, x + 783, y + 20, input);
        addButton.draw(vg, x + 893, y + 20, input);
        renderer.drawLine(vg, x + 55, y + 80, x + 1021, y + 80, 1, -14539994);
        renderer.drawText(vg, "ID", x + 71, y + 102, Integer.MAX_VALUE, 12, Fonts.SEMIBOLD);
        renderer.drawText(vg, "CHANNEL", x + 285, y + 102, Integer.MAX_VALUE, 12, Fonts.SEMIBOLD);
        renderer.drawText(vg, "STATUS", x + 891, y + 102, Integer.MAX_VALUE, 12, Fonts.SEMIBOLD);
        return 116;
    }

    @Override public void draw(long vg, int x, int y, InputHandler input) {
        if (rows.isEmpty()) {
            NanoVGHelper.INSTANCE.drawCenteredText(vg, "No accounts", x + 528, y + 364, -855638017, 24, Fonts.REGULAR);
            return;
        }
        for (int i = 0; i < rows.size(); i++) rows.get(i).draw(vg, x + 55, y + 120 + i * 76, input);
    }

    private final class AccountRow extends BasicElement {
        private final RemoteAccount account;
        private final BasicButton openButton = new BasicButton(88, BasicButton.SIZE_36, "Open", ColorPalette.PRIMARY);
        private final BasicButton deleteButton = new BasicButton(88, BasicButton.SIZE_36, "Delete", ColorPalette.SECONDARY_DESTRUCTIVE);

        AccountRow(RemoteAccount account) {
            super(936, 64, ColorPalette.SECONDARY, false);
            this.account = account;
            openButton.setClickAction(() -> screen.defer(() -> {
                var details = new AccountDetailsPage(screen, AccountListPage.this, account, NelScreen.DEFAULT_SERVER);
                screen.showPage(details);
                details.refreshRoles();
            }));
            deleteButton.setClickAction(() -> screen.defer(() -> screen.run("Deleting..",
                    runtime -> runtime.deleteAccount(account.entityId()), AccountListPage.this::setAccounts)));
        }

        @Override public void draw(long vg, float x, float y, InputHandler input) {
            super.draw(vg, x, y, input);
            var renderer = NanoVGHelper.INSTANCE;
            renderer.drawEllipsizedText(vg, account.entityId(), x + 16, y + 32, 200, -855638017, 18, Fonts.REGULAR);
            renderer.drawEllipsizedText(vg, account.channel(), x + 230, y + 32, 360, -855638017, 18, Fonts.REGULAR);
            renderer.drawEllipsizedText(vg, account.status(), x + 836, y + 32, 84, -855638017, 16, Fonts.REGULAR);
            openButton.draw(vg, x + 624, y + 14, input);
            deleteButton.draw(vg, x + 722, y + 14, input);
        }
    }
}
