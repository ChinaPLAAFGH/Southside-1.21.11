package dev.southside.mixin.input;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.southside.gui.menu.MenuScene;
import dev.southside.gui.menu.MenuScreens;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MouseHandler.class)
public abstract class MixinMenuMouse {
    @WrapOperation(method = "onButton", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"))
    private boolean menuClick(Screen screen, MouseButtonEvent event, boolean doubleClick, Operation<Boolean> original) {
        double x = event.x(), y = event.y(); int button = event.button();
        if (!MenuScreens.applies(screen)) return original.call(screen, event, doubleClick);
        var view = MenuScreens.viewport(screen);
        if (!view.contains(x, y)) return MenuScreens.clickScene(screen, x, y, button);
        return MenuScreens.page(screen).click(view.mouseX(x), view.mouseY(y), button, event.modifiers(), doubleClick);
    }

    @WrapOperation(method = "onButton", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;mouseReleased(Lnet/minecraft/client/input/MouseButtonEvent;)Z"))
    private boolean menuRelease(Screen screen, MouseButtonEvent event, Operation<Boolean> original) {
        double x = event.x(), y = event.y(); int button = event.button();
        if (!MenuScreens.applies(screen)) return original.call(screen, event);
        if (MenuScene.INSTANCE.mouseReleased(button)) return true;
        var view = MenuScreens.viewport(screen);
        return MenuScreens.page(screen).release(view.mouseX(x), view.mouseY(y), button, event.modifiers());
    }

    @WrapOperation(method = "onScroll", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;mouseScrolled(DDDD)Z"))
    private boolean menuScroll(Screen screen, double x, double y, double horizontal, double vertical, Operation<Boolean> original) {
        if (!MenuScreens.applies(screen)) return original.call(screen, x, y, horizontal, vertical);
        var view = MenuScreens.viewport(screen);
        if (!view.contains(x, y)) return false;
        return MenuScreens.page(screen).scroll(vertical);
    }

    @WrapOperation(method = "handleAccumulatedMovement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;mouseMoved(DD)V"))
    private void menuMove(Screen screen, double x, double y, Operation<Void> original) {
        if (MenuScreens.applies(screen)) {
            // Southside hit testing is performed against the displayed page layout.
        } else original.call(screen, x, y);
    }

    @WrapOperation(method = "handleAccumulatedMovement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;mouseDragged(Lnet/minecraft/client/input/MouseButtonEvent;DD)Z"))
    private boolean menuDrag(Screen screen, MouseButtonEvent event, double deltaX, double deltaY, Operation<Boolean> original) {
        double x = event.x(), y = event.y(); int button = event.button();
        if (!MenuScreens.applies(screen)) return original.call(screen, event, deltaX, deltaY);
        if (MenuScene.INSTANCE.mouseDragged(deltaX, deltaY)) return true;
        var view = MenuScreens.viewport(screen);
        return MenuScreens.page(screen).drag(view.mouseX(x), view.mouseY(y), button, event.modifiers(), deltaX / view.scale(), deltaY / view.scale());
    }
}
