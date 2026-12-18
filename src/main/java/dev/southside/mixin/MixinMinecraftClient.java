package dev.southside.mixin;

import dev.southside.Southside;
import dev.southside.input.TextInputManager;
import dev.southside.event.Stage;
import cc.polyfrost.oneconfig.events.event.RenderEvent;
import com.mojang.blaze3d.platform.Window;
import com.mojang.realmsclient.RealmsMainScreen;
import com.mojang.realmsclient.gui.screens.RealmsGenericErrorScreen;
import cc.polyfrost.oneconfig.events.event.FramebufferRenderEvent;
import dev.southside.event.events.RotationAppliedEvent;
import dev.southside.event.events.TickEvent;
import dev.southside.event.events.DisconnectEvent;
import dev.southside.event.events.PlaceEvent;
import dev.southside.event.events.PreRunTasksEvent;
import dev.southside.event.events.SetScreenEvent;
import dev.southside.event.events.SetWorldEvent;
import dev.southside.gui.menu.MenuScreens;
import dev.southside.module.impl.render.OldHitting;
import dev.southside.player.ItemUseHandler;
import dev.southside.mixininterfaces.IMinecraftClient;
import dev.southside.manager.PacketOrderManager;
import dev.southside.utils.MinecraftTickTimerUtils;
import dev.southside.manager.ServerPacketManager;
import dev.southside.manager.PingSpoofManager;
import dev.southside.utils.player.PlayerUtils;
import dev.southside.utils.rotation.RotationUtils;
import dev.southside.utils.raytrace.ClientRayTraceUtil;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.DeltaTracker.Timer;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.main.GameConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.tutorial.Tutorial;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Minecraft.class})
public abstract class MixinMinecraftClient implements IMinecraftClient {
   // Authentication already completed in FML's graphics bootstrap. Attach game
   // callbacks at the original Fabric client-entrypoint position, before the window.
   @Inject(
      method = "<init>(Lnet/minecraft/client/main/GameConfig;)V",
      at = @At(value = "INVOKE", target = "Ljava/lang/Thread;currentThread()Ljava/lang/Thread;"),
      require = 1,
      allow = 1
   )
   private void southside$initializeClient(GameConfig gameConfig, CallbackInfo callback) {
      Southside.INSTANCE.onInitializeClient();
   }

   // Preserve the original constructor-tail initialization after authentication.
   @Inject(method = "<init>(Lnet/minecraft/client/main/GameConfig;)V", at = @At("TAIL"))
   private void onInitTail(GameConfig gameConfig, CallbackInfo callback) {
      Southside.INSTANCE.init();
   }

   @Inject(method = "runTick", at = @At("HEAD"))
   private void beginTextInputFrame(boolean tick, CallbackInfo callback) {
      TextInputManager.INSTANCE.beginFrame();
   }

   @Inject(method = "runTick", at = @At("RETURN"))
   private void endTextInputFrame(boolean tick, CallbackInfo callback) {
      TextInputManager.INSTANCE.endFrame();
   }

   @Inject(method = "setScreen", at = @At("RETURN"))
   private void updateTextInputScreen(Screen screen, CallbackInfo callback) {
      TextInputManager.INSTANCE.screenChanged();
   }

   @Inject(method = "close", at = @At("HEAD"))
   private void closeTextInput(CallbackInfo callback) {
      TextInputManager.INSTANCE.close();
   }

   @Shadow
   public Screen screen;
   @Final
   @Shadow
   private static Logger LOGGER;
   @Shadow
   public int missTime;
   @Shadow
   public int rightClickDelay;
   @Shadow
   @Final
   private Window window;
   @Shadow
   Thread gameThread;
   @Shadow
   private boolean clientLevelTeardownInProgress;
   @Shadow
   public boolean noRender;
   @Final
   @Shadow
   private SoundManager soundManager;
   @Shadow
   @Nullable
   public LocalPlayer player;
   @Shadow
   @Nullable
   public HitResult hitResult;
   @Shadow
   @Final
   public Options options;
   @Shadow
   @Final
   public Timer deltaTracker;
   @Shadow
   @Final
   public GameRenderer gameRenderer;
   @Shadow
   @Final
   public LevelRenderer levelRenderer;
   @Shadow
   @Final
   public Gui gui;
   @Shadow
   @Final
   private static Component SOCIAL_INTERACTIONS_NOT_AVAILABLE;
   @Shadow
   @Final
   private GameNarrator narrator;
   @Shadow
   @Nullable
   private TutorialToast socialInteractionsToast;
   @Shadow
   @Final
   private Tutorial tutorial;
   @Shadow
   @Nullable
   public MultiPlayerGameMode gameMode;
   @Shadow
   @Nullable
   private Overlay overlay;
   @Shadow
   @Final
   public MouseHandler mouseHandler;
   @Shadow
   @Nullable
   public ClientLevel level;
   @Unique
   private AtomicBoolean screenCloseFlag;
   @Unique
   private AtomicBoolean tickObserved;
   @Unique
   private AtomicInteger initialTickCount;

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;startUseItem()V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   public void onDoItemUseHead(CallbackInfo callbackInfo) {
      callbackInfo.cancel();
      ItemUseHandler.doItemUse();
   }

   @Redirect(
      method = {"Lnet/minecraft/client/Minecraft;tick()V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/Minecraft;handleKeybinds()V"
      )
   )
   private void redirectTick(Minecraft minecraftClient) {
   }

   @Shadow
   public void setScreen(@Nullable Screen screen) {
   }

   @ModifyVariable(
      method = {"Lnet/minecraft/client/Minecraft;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V"},
      at = @At("HEAD"),
      ordinal = 0,
      argsOnly = true,
      require = 1,
      allow = 1
   )
   private Screen modifySetScreen(Screen screen) {
      return MenuScreens.route(this.screen, screen);
   }

   @Shadow
   public abstract Window getWindow();

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;tick()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/GameRenderer;pick(F)V",
         shift = Shift.BEFORE
      )}
   )
   public void onTickInvoke2(CallbackInfo callbackInfo) {
      if (net.minecraft.client.Minecraft.getInstance().player != null) {
         ClientRayTraceUtil.eyePos = net.minecraft.client.Minecraft.getInstance().player.getEyePosition();
      }

      RotationUtils.choose();
   }

   @Shadow
   protected abstract void openChatScreen(net.minecraft.client.gui.components.ChatComponent.ChatMethod method);

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;updateLevelInEngines(Lnet/minecraft/client/multiplayer/ClientLevel;)V"},
      at = {@At("HEAD")}
   )
   public void onSetWorldHead(ClientLevel clientWorld, CallbackInfo callbackInfo) {
      dev.southside.manager.GameplayState.resetSession();
      Southside.INSTANCE.getEventBus().post(new SetWorldEvent(clientWorld));
      PlayerUtils.sprinting = false;
      PingSpoofManager.delayedPackets.clear();
      ServerPacketManager.releaseAll();
   }

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;setScreen(Lnet/minecraft/client/gui/screens/Screen;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onSetScreenHead(Screen screen, CallbackInfo callbackInfo) {
      Screen currentScreen = this.screen;
      if (screen == null
         && !(currentScreen instanceof CreateWorldScreen)
         && !(currentScreen instanceof JoinMultiplayerScreen)
         && !(currentScreen instanceof SafetyScreen)
         && !(currentScreen instanceof RealmsMainScreen)
         && !(currentScreen instanceof OptionsScreen)
         && !(currentScreen instanceof RealmsGenericErrorScreen)) {
         if (this.screenCloseFlag == null) {
            this.screenCloseFlag = new AtomicBoolean(true);
         }

         if (!this.screenCloseFlag.get()) {
            this.screenCloseFlag.set(true);
         }
      }

      if (((SetScreenEvent)Southside.INSTANCE.getEventBus().postCancellable(new SetScreenEvent(screen))).isCancelled()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;handleKeybinds()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z",
         ordinal = 0,
         shift = Shift.BEFORE
      )},
      cancellable = true
   )
   private void onHandleInputEventsInvoke2(CallbackInfo callbackInfo) {
      if (Southside.INSTANCE != null && Southside.INSTANCE.getEventBus() != null) {
         PlaceEvent handleInputEventsEvent = new PlaceEvent();
         Southside.INSTANCE.getEventBus().postCancellable(handleInputEventsEvent);
         if (handleInputEventsEvent.isCancelled()) {
            callbackInfo.cancel();
         }
      }
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"Lnet/minecraft/client/Minecraft;destroy()V"}
   )
   private void onStopHead(CallbackInfo callbackInfo) {
      try {
         Southside.INSTANCE.shutdown();
      } catch (Exception exception) {
         Southside.LOGGER.error("Unexpected error in MixinMinecraftClient", exception);
      }
   }

   @Shadow
   public abstract boolean isSingleplayer();

   @Shadow
   @Nullable
   public abstract ClientPacketListener getConnection();

   @Override
   public boolean hasTicked() {
      return this.tickObserved.get();
   }

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V"},
      at = {@At("HEAD")}
   )
   private void onDisconnectHead(Screen disconnectionScreen, boolean transferring, boolean resetCamera, CallbackInfo callbackInfo) {
      dev.southside.world.MenuIslandWorld.stopLoadingOnDisconnect((Minecraft)(Object)this);
      dev.southside.netease.skin.NelSkins.disconnected();
      Southside.INSTANCE.getEventBus().post(new DisconnectEvent());
   }

   @Shadow
   protected abstract void pickBlock();

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;tick()V"},
      at = {@At("TAIL")}
   )
   public void onTickTail(CallbackInfo callbackInfo) {
      Southside.INSTANCE.getEventBus().post(new TickEvent(Stage.POST));
      PacketOrderManager.rightClicking = false;
      PacketOrderManager.swap = false;
   }

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;handleKeybinds()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z",
         shift = Shift.AFTER,
         ordinal = 0
      )}
   )
   private void onHandleInputEventsInvoke(CallbackInfo callbackInfo) {
      if (this.player.isPassenger() || this.hitResult == null
         || !Southside.INSTANCE.getModuleManager().getModuleByClass(OldHitting.class).isEnabled()) {
         return;
      }
      ItemUseAnimation useAction = this.player.getUseItem().getUseAnimation();
      boolean canSwing = dev.southside.utils.ItemKinds.isSword(this.player.getUseItem().getItem())
         || useAction.equals(ItemUseAnimation.EAT)
         || useAction.equals(ItemUseAnimation.BOW)
         || this.player.getUseItem().getItem() instanceof PotionItem;
      if (canSwing && this.options.keyAttack.isDown() && this.hitResult.getType() == Type.BLOCK) {
         this.player.swing(InteractionHand.MAIN_HAND, false);
      }
   }

   @Shadow
   protected abstract boolean startAttack();

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;runTick(Z)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V",
         shift = Shift.BEFORE
      )}
   )
   public void beforeGameRendererRender(CallbackInfo callback) {
      Southside.INSTANCE.getEventBus().post(new RenderEvent(Stage.PRE, this.deltaTracker.getGameTimeDeltaPartialTick(false)));
   }

   @Override
   public boolean getScreenCloseFlag() {
      return this.screenCloseFlag.get();
   }

   @Shadow
   @Nullable
   public abstract Entity getCameraEntity();

   @Override
   public void setAttackCooldown(int cooldownTicks) {
      this.missTime = cooldownTicks;
   }

   @Shadow
   protected abstract void continueAttack(boolean breaking);

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;runTick(Z)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen()V",
         shift = Shift.AFTER
      )}
   )
   public void afterFramebufferDraw(CallbackInfo callback) {
      Southside.INSTANCE.getEventBus().post(new FramebufferRenderEvent(Stage.POST));
   }

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;tick()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/Minecraft;handleKeybinds()V",
         shift = Shift.BEFORE
      )}
   )
   public void beforeInputTick(CallbackInfo callbackInfo) {
      ServerPacketManager.flushAndHold();
      Southside.INSTANCE.getEventBus().postCancellable(new RotationAppliedEvent());
   }

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;tick()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/sounds/MusicManager;tick()V"
      )}
   )
   public void onTickInvoke(CallbackInfo callbackInfo) {
      if (this.tickObserved == null) {
         this.tickObserved = new AtomicBoolean(false);
      }

      if (this.initialTickCount == null) {
         this.initialTickCount = new AtomicInteger(0);
      }

      if (!this.tickObserved.get()) {
         this.tickObserved.set(true);
      }

      if (this.initialTickCount.get() <= 50) {
         this.initialTickCount.getAndIncrement();
      }
   }

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;runTick(Z)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/Minecraft;runAllTasks()V",
         shift = Shift.BEFORE
      )}
   )
   private void beforeRenderTaskRun(CallbackInfo callback) {
      Southside.INSTANCE.getEventBus().postCancellable(new PreRunTasksEvent());
   }

   @Shadow
   public void updateTitle() {
   }

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;runTick(Z)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen()V",
         shift = Shift.BEFORE
      )}
   )
   public void beforeFramebufferDraw(CallbackInfo callback) {
      Southside.INSTANCE.getEventBus().post(new FramebufferRenderEvent(Stage.PRE));
   }

   @Override
   public void attack() {
      this.startAttack();
   }

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;createTitle()Ljava/lang/String;"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void onGetWindowTitleReturn(CallbackInfoReturnable<String> callbackInfoReturnable) {
      callbackInfoReturnable.setReturnValue("southside");
   }

   @Inject(
      method = {"Lnet/minecraft/client/Minecraft;tick()V"},
      at = {@At("HEAD")}
   )
   public void onTickHead(CallbackInfo callbackInfo) {
      MinecraftTickTimerUtils.setMultiplier(1.0F);
      dev.southside.manager.GameplayState.tick();
      Southside.INSTANCE.getEventBus().post(new TickEvent(Stage.PRE));
      PingSpoofManager.tick();
      ServerPacketManager.tick();
   }

   @Override
   public void setScreenCloseFlag(boolean screenClosed) {
      this.screenCloseFlag.set(screenClosed);
   }

   @Override
   public int getInitialTickCount() {
      return this.initialTickCount.get();
   }
}
