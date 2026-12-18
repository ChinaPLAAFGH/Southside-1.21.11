package dev.southside.gui.menu;

import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractStringWidget;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.OptionsList;

import cc.polyfrost.oneconfig.internal.assets.Colors;
import dev.southside.gui.SouthsideMenuScreen;
import dev.southside.mixin.accessors.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.gui.screens.packs.TransferableSelectionList;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** Southside layouts and input; vanilla screen instances supply actions and setting values only. */
public final class MenuPage {
    private static final int HOME_BUTTON_WIDTH = 252;
    private static final int HOME_BUTTON_HEIGHT = 36;
    private static final int HOME_ROW_HEIGHT = HOME_BUTTON_HEIGHT + 6;

    private final Screen screen;
    private final Map<AbstractWidget, Position> originalPositions = new IdentityHashMap<>();
    private final Map<EditBox, MenuTextField> fields = new IdentityHashMap<>();
    private final List<Item> body = new ArrayList<>();
    private final List<Control> footer = new ArrayList<>();
    private final List<Control> visibleControls = new ArrayList<>();
    private final List<RowHit> visibleRows = new ArrayList<>();
    private final List<OptionsList> options = new ArrayList<>();
    private AbstractWidget captured;
    private AbstractWidget lastFocused;
    private float scroll, maxScroll;
    private int bodyTop, bodyBottom;
    private long shownAt;

    public MenuPage(Screen screen) {
        this.screen = screen;
    }

    public void shown() {
        captured = null;
        lastFocused = null;
        shownAt = Util.getMillis();
    }

    public void draw(GuiGraphics context, int mouseX, int mouseY) {
        body.clear();
        footer.clear();
        options.clear();
        visibleControls.clear();
        visibleRows.clear();
        boolean home = screen instanceof SouthsideMenuScreen;
        List<GuiEventListener> roots = new ArrayList<>(screen.children());
        for (GuiEventListener root : roots) if (root instanceof AbstractWidget widget) {
            originalPositions.computeIfAbsent(widget, w -> new Position(w.getY(), w.getY() >= screen.height - 56));
        }
        roots.sort(Comparator.comparingInt(e -> e instanceof AbstractWidget w ? originalPositions.get(w).y : 0));
        for (GuiEventListener root : roots) collect(root, List.of(screen), true, home);
        if (captured == null) for (var list : options) list.applyUnsavedChanges();
        if (!home) {
            String message = screen instanceof ConnectScreenAccessor connecting ? connecting.status().getString()
                    : screen.getNarrationMessage().getString();
            String title = screen.getTitle().getString();
            if (message.startsWith(title)) message = message.substring(title.length()).strip();
            if (!message.isBlank()) body.add(0, Item.label(message));
        }

        int contentHeight = 0;
        for (Item item : body) contentHeight += height(item, home);
        if (home) {
            bodyTop = Math.max(56, (screen.height - contentHeight + 28) / 2);
            MenuTheme.title(context, 40, bodyTop - 24);
        } else {
            MenuTheme.text(context, screen.getTitle().getString(), 28, 31, 24, Colors.WHITE);
            bodyTop = 66;
        }
        int columns = footer.size() > 4 ? 3 : Math.max(1, Math.min(2, footer.size()));
        int footerRows = (footer.size() + columns - 1) / columns;
        bodyBottom = screen.height - 18 - footerRows * 36;
        maxScroll = Math.max(0, contentHeight - (bodyBottom - bodyTop));
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        context.enableScissor(24, bodyTop - 2, screen.width - 24, bodyBottom);
        int y = bodyTop - Math.round(scroll);
        int entranceIndex = 0;
        int controlWidth = home ? Math.min(HOME_BUTTON_WIDTH, screen.width - 56) : screen.width - 56;
        for (Item item : body) {
            int height = height(item, home);
            boolean onScreen = y + height >= bodyTop && y < bodyBottom;
            int rowX = home ? 28 : 28 + entranceOffset(onScreen ? entranceIndex++ : 0);
            if (item.control != null) {
                var control = item.control;
                boolean field = control.widget instanceof EditBox;
                int controlHeight = field ? 34 : home ? HOME_BUTTON_HEIGHT : 30;
                control.widget.setRectangle(controlWidth, controlHeight, rowX, y + (field ? 18 : 0));
                if (y + height >= bodyTop && y < bodyBottom) {
                    if (field) MenuTheme.text(context, control.widget.getMessage().getString(), rowX + 2, y + 8, 10, Colors.WHITE_60);
                    drawControl(context, control, mouseX, mouseY);
                }
            } else if (item.entry != null) {
                item.list.setRectangle(screen.width - 56, bodyBottom - bodyTop, 28, bodyTop);
                if (onScreen) {
                    String title, detail = "";
                    if (item.entry instanceof ServerSelectionList.OnlineServerEntry serverEntry) {
                        var server = serverEntry.getServerData();
                        var access = (ServerEntryWidgetAccessor) serverEntry;
                        if (server.state() == ServerData.State.INITIAL) {
                            server.setState(ServerData.State.PINGING);
                            server.motd = Component.empty();
                            server.status = Component.empty();
                            ServerListWidgetAccessor.pinger().submit(access::ping);
                        }
                        access.updateStatus();
                        title = server.name;
                        detail = server.motd == null || server.motd.getString().isBlank() ? server.ip : server.motd.getString();
                    } else if (item.entry instanceof WorldSelectionList.WorldListEntry worldEntry) {
                        title = worldEntry.getLevelName();
                        detail = ((WorldEntryWidgetAccessor) (Object) worldEntry).summary().getInfo().getString();
                    } else if (item.entry instanceof TransferableSelectionList.PackEntry packEntry) {
                        var pack = ((PackEntryAccessor) packEntry).pack();
                        title = pack.getTitle().getString();
                        detail = pack.getDescription().getString();
                    } else if (item.entry instanceof ObjectSelectionList.Entry<?> entry) {
                        title = entry.getNarration().getString();
                    } else title = item.label;
                    boolean hover = mouseX >= rowX && mouseX < rowX + screen.width - 56 && mouseY >= y && mouseY < y + height - 6;
                    MenuTheme.row(context, title, detail, rowX, y, screen.width - 56, height - 6,
                            item.list.getSelected() == item.entry, hover);
                    if (item.entry instanceof PackEntryAccessor packEntry) {
                        var pack = packEntry.pack();
                        if (pack.canMoveUp()) MenuTheme.arrow(context, rowX + screen.width - 80, y + 12, true);
                        if (pack.canMoveDown()) MenuTheme.arrow(context, rowX + screen.width - 80, y + 38, false);
                    }
                    visibleRows.add(new RowHit(item, rowX, y, screen.width - 56, height - 6));
                }
            } else if (onScreen) {
                MenuTheme.paragraph(context, item.label, rowX + 2, y + 12, screen.width - 60);
            }
            y += height;
        }
        context.disableScissor();
        for (int i = 0; i < footer.size(); i++) {
            int width = (screen.width - 56 - (columns - 1) * 8) / columns;
            Control control = footer.get(i);
            control.widget.setRectangle(width, 28, 28 + i % columns * (width + 8) + entranceOffset(entranceIndex + i),
                    bodyBottom + 8 + i / columns * 36);
            drawControl(context, control, mouseX, mouseY);
        }
        if (maxScroll > 0) MenuTheme.scrollbar(context, screen.width - 17, bodyTop, bodyBottom - bodyTop, contentHeight, scroll);
        for (Item item : body) if (item.control != null && item.control.widget.isFocused()
                && item.control.widget != lastFocused) {
            var widget = item.control.widget;
            if (widget.getY() < bodyTop) scroll += widget.getY() - bodyTop;
            else if (widget.getBottom() > bodyBottom) scroll += widget.getBottom() - bodyBottom;
            lastFocused = widget;
        }
    }

    private void collect(GuiEventListener element, List<ContainerEventHandler> path, boolean root, boolean home) {
        if (element instanceof AbstractSelectionList<?> list) {
            if (list instanceof PackListWidgetAccessor packList) body.add(Item.label(packList.title().getString()));
            if (list instanceof WorldSelectionList) {
                var access = (WorldListWidgetAccessor) list;
                var loaded = access.loadedWorlds();
                if (loaded != access.visibleWorlds()) access.showWorlds(loaded);
            }
            if (list instanceof OptionsList optionList) options.add(optionList);
            var nested = append(path, list);
            for (GuiEventListener entry : list.children()) {
                if (entry instanceof KeyCategoryEntryAccessor category) {
                    body.add(Item.label(category.categoryWidget().getMessage().getString()));
                    continue;
                }
                if (entry instanceof RuleCategoryWidgetAccessor category) {
                    body.add(Item.label(category.name().getString()));
                    continue;
                }
                if (entry instanceof ContainerEventHandler parent && !parent.children().isEmpty()) {
                    if (entry instanceof KeyBindingEntryAccessor binding) body.add(Item.label(binding.bindingName().getString()));
                    if (entry instanceof RuleNameWidgetAccessor rule) {
                        var name = new StringBuilder();
                        for (var line : rule.name()) line.accept((index, style, codePoint) -> { name.appendCodePoint(codePoint); return true; });
                        body.add(Item.label(name.toString()));
                    }
                    for (GuiEventListener child : parent.children()) collect(child, append(nested, parent), false, home);
                } else body.add(new Item(null, list, entry, ""));
            }
        } else if (element instanceof AbstractStringWidget text) {
            if (!text.getMessage().getString().equals(screen.getTitle().getString())) body.add(Item.label(text.getMessage().getString()));
        } else if (element instanceof AbstractWidget widget) {
            if (!widget.visible) return;
            Control control = new Control(widget, path);
            Position position = originalPositions.computeIfAbsent(widget, w -> new Position(w.getY(), w.getY() >= screen.height - 56));
            if (root && !home && widget instanceof AbstractButton && position.footer) footer.add(control);
            else body.add(new Item(control, null, null, ""));
        } else if (element instanceof ContainerEventHandler parent) {
            for (GuiEventListener child : parent.children()) collect(child, append(path, parent), false, home);
        }
    }

    private void drawControl(GuiGraphics context, Control control, int mouseX, int mouseY) {
        var widget = control.widget;
        if (widget != captured && widget instanceof OptionSliderWidgetAccessor pending) pending.southside$applyPendingValue();
        visibleControls.add(control);
        if (widget instanceof EditBox field) fields.computeIfAbsent(field, ignored -> new MenuTextField()).draw(context, field);
        else if (widget instanceof AbstractSliderButton slider) MenuTheme.slider(context, slider, ((MenuSliderAccess) slider).menuValue());
        else if (widget instanceof AbstractButton button) MenuTheme.button(context, button, widget.isMouseOver(mouseX, mouseY));
        else MenuTheme.text(context, widget.getMessage().getString(), widget.getX(), widget.getY() + 15, 12, Colors.WHITE_90);
    }

    public boolean click(double x, double y, int button, int modifiers, boolean doubleClick) {
        for (Control control : visibleControls) {
            AbstractWidget widget = control.widget;
            boolean inBody = y >= bodyTop && y < bodyBottom;
            if (!widget.active || !widget.isMouseOver(x, y) || !inBody && !footer.contains(control)) continue;
            focus(control.path, widget);
            if (widget instanceof EditBox field && button == 0) {
                fields.computeIfAbsent(field, ignored -> new MenuTextField()).click(field, x, false);
                captured = field;
                return true;
            }
            if (widget.mouseClicked(mouse(x, y, button, modifiers), doubleClick)) {
                captured = widget;
                return true;
            }
        }
        if (y < bodyTop || y >= bodyBottom) return false;
        for (RowHit row : visibleRows) {
            if (x < row.x || x >= row.x + row.width || y < row.y || y >= row.y + row.height) continue;
            screen.setFocused(row.item.list);
            if (row.item.entry instanceof TransferableSelectionList.PackEntry packEntry && button == 0) {
                var pack = ((PackEntryAccessor) packEntry).pack();
                if (x >= row.x + row.width - 32 && y < row.y + row.height / 2 && pack.canMoveUp()) pack.moveUp();
                else if (x >= row.x + row.width - 32 && y >= row.y + row.height / 2 && pack.canMoveDown()) pack.moveDown();
                else packEntry.keyboardSelection();
                return true;
            }
            int offset = row.item.list instanceof WorldSelectionList || row.item.list instanceof ServerSelectionList ? 40 : 16;
            return row.item.entry.mouseClicked(mouse(row.item.list.getRowLeft() + offset,
                    row.item.list.getRowTop(row.item.list.children().indexOf(row.item.entry)) + 10, button, modifiers), doubleClick);
        }
        return false;
    }

    private static net.minecraft.client.input.MouseButtonEvent mouse(double x, double y, int button, int modifiers) {
        return new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(button, modifiers));
    }

    public boolean release(double x, double y, int button, int modifiers) {
        if (captured == null) return false;
        captured.mouseReleased(mouse(x, y, button, modifiers));
        captured = null;
        for (var list : options) list.applyUnsavedChanges();
        return true;
    }

    public boolean drag(double x, double y, int button, int modifiers, double dx, double dy) {
        if (captured instanceof EditBox field) {
            fields.get(field).click(field, x, true);
            return true;
        }
        return captured != null && captured.mouseDragged(mouse(x, y, button, modifiers), dx, dy);
    }

    public boolean scroll(double amount) {
        scroll = (float) Math.max(0, Math.min(maxScroll, scroll - amount * 40));
        return maxScroll > 0;
    }

    private static void focus(List<ContainerEventHandler> path, GuiEventListener target) {
        for (int i = 0; i < path.size(); i++) path.get(i).setFocused(i + 1 < path.size() ? path.get(i + 1) : target);
        target.setFocused(true);
    }

    private static List<ContainerEventHandler> append(List<ContainerEventHandler> path, ContainerEventHandler parent) {
        var result = new ArrayList<>(path);
        result.add(parent);
        return result;
    }

    private int height(Item item, boolean home) {
        if (item.entry != null) return 62;
        if (item.control == null) {
            int lines = 0;
            for (String line : item.label.split("\n", -1)) {
                int estimatedWidth = line.codePoints().map(c -> c > 255 ? 13 : 7).sum();
                lines += Math.max(1, (estimatedWidth + screen.width - 61) / (screen.width - 60));
            }
            return Math.max(30, lines * 18 + 8);
        }
        if (item.control.widget instanceof EditBox) return 60;
        return home ? HOME_ROW_HEIGHT : 38;
    }

    private int entranceOffset(int index) {
        long elapsed = Util.getMillis() - shownAt;
        float progress = Math.max(0, Math.min(1, (elapsed - Math.min(index, 10) * 55) / 320F));
        return -Math.round((screen.width + 32) * (float) Math.pow(1 - progress, 4));
    }

    private record Position(int y, boolean footer) {}
    private record Control(AbstractWidget widget, List<ContainerEventHandler> path) {}
    private record Item(Control control, AbstractSelectionList<?> list, GuiEventListener entry, String label) {
        static Item label(String label) { return new Item(null, null, null, label); }
    }
    private record RowHit(Item item, int x, int y, int width, int height) {}
}
