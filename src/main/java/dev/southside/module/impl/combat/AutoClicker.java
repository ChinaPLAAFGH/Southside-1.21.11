package dev.southside.module.impl.combat;

import cc.polyfrost.oneconfig.config.options.impl.Slider;
import cc.polyfrost.oneconfig.config.options.impl.Switch;
import dev.southside.orbit.EventHandler;
import dev.southside.event.events.Render3DEvent;
import dev.southside.module.Category;
import dev.southside.module.Module;
import dev.southside.utils.misc.TimerUtil;
import net.minecraft.world.item.BlockItem;
import dev.southside.mixininterfaces.IMinecraftClient;
import org.apache.commons.lang3.RandomUtils;

public class AutoClicker extends Module {
   public Switch leftClick = new Switch("Left Click", true);
   public Slider minLeftCps = new Slider("Min Left CPS", 8.0, 0.0, 20.0, 1.0);
   public Slider maxLeftCps = new Slider("Max Left CPS", 10.0, 0.0, 20.0, 1.0);
   public Switch stopWhileBreaking = new Switch("Stop While Break", true);
   public Switch rightClick = new Switch("Right Click", true);
   public Slider minRightCps = new Slider("Min Right CPS", 8.0, 0.0, 20.0, 1.0);
   public Slider maxRightCps = new Slider("Max Right CPS", 10.0, 0.0, 20.0, 1.0);
   public Switch onlyBlocks = new Switch("Only Blocks", true);
   private final TimerUtil leftClickTimer = new TimerUtil();
   private final TimerUtil rightClickTimer = new TimerUtil();
   private long leftClickDelay;
   private long rightClickDelay;

   public AutoClicker() {
      super(Category.Combat, "AutoClicker", "Auto Simulation Click");
   }

   @Override
   public void initPostRunnable() {
      super.initPostRunnable();
      this.linkMinMax(this.minLeftCps, this.maxLeftCps);
      this.linkMinMax(this.minRightCps, this.maxRightCps);
   }

   @EventHandler
   public void onRender3D(Render3DEvent event) {
      if (minecraftClient.player == null) {
         return;
      }
      this.handleLeftClick();
      this.handleRightClick();
   }

   private void handleLeftClick() {
      if (this.leftClick.getValue()
         && this.leftClickTimer.hasElapsed((double)this.leftClickDelay)
         && minecraftClient.options.keyAttack.isDown()
         && (!this.stopWhileBreaking.getValue() || !minecraftClient.gameMode.isDestroying())) {
         this.leftClickTimer.reset();
         ((IMinecraftClient)minecraftClient).setAttackCooldown(0);
         ((IMinecraftClient)minecraftClient).attack();
         this.leftClickDelay = nextClickDelay(this.minLeftCps, this.maxLeftCps);
      }
   }

   private void handleRightClick() {
      if (this.rightClick.getValue()
         && this.rightClickTimer.hasElapsed((double)this.rightClickDelay)
         && minecraftClient.options.keyUse.isDown()
         && (!this.onlyBlocks.getValue()
            || minecraftClient.player.getMainHandItem().getItem() instanceof BlockItem
            || minecraftClient.player.getOffhandItem().getItem() instanceof BlockItem)) {
         this.rightClickTimer.reset();
         ((IMinecraftClient)minecraftClient).useItem();
         this.rightClickDelay = nextClickDelay(this.minRightCps, this.maxRightCps);
      }
   }

   private static long nextClickDelay(Slider minimum, Slider maximum) {
      return (long)(1000.0 / RandomUtils.nextDouble(minimum.getValue().doubleValue(), maximum.getValue().doubleValue()));
   }
}
