package dev.southside.mixin.entity;

import com.mojang.authlib.GameProfile;
import dev.southside.Southside;
import dev.southside.netease.skin.NelSkins;
import dev.southside.mixininterfaces.PlayerSkinAccess;
import dev.southside.module.impl.render.PlayerAppearance;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.core.ClientAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({PlayerInfo.class})
public abstract class MixinPlayerListEntry implements PlayerSkinAccess {
   @Shadow
   private Supplier<PlayerSkin> skinLookup;

   @Override
   public void southside$setSkinTextures(Supplier<PlayerSkin> textures) {
      this.skinLookup = textures;
   }

   @Unique
   private static boolean shouldUseDefaultSkins() {
      if (Minecraft.getInstance().isLocalServer() || Minecraft.getInstance().level == null) {
         return false;
      }
      PlayerTabOverlay playerListHud = Minecraft.getInstance().gui.getTabList();
      if (playerListHud == null) {
         return false;
      }
      Component header = playerListHud.header;
      return header != null && header.getString().toLowerCase(Locale.ROOT).contains("布吉岛");
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/PlayerInfo;getSkin()Lnet/minecraft/world/entity/player/PlayerSkin;"},
      at = {@At("TAIL")},
      cancellable = true
   )
   private void onGetSkinTexturesTail(CallbackInfoReturnable<PlayerSkin> callbackInfoReturnable) {
      if (Minecraft.getInstance().player == null) {
         return;
      }
      PlayerAppearance appearance = Southside.INSTANCE.getModuleManager().getModuleByClass(PlayerAppearance.class);
      if (!appearance.isEnabled()) {
         return;
      }
      PlayerInfo entry = (PlayerInfo)(Object)this;
      if (!entry.getProfile().id().equals(Minecraft.getInstance().player.getGameProfile().id())) {
         return;
      }
      if (appearance.getCapeTexture() == null) {
         return;
      }

      PlayerSkin original = callbackInfoReturnable.getReturnValue();
      ClientAsset.Texture skinTexture = appearance.playerSkin.getValue() ? texture(appearance.getSkinTexture()) : original.body();
      ClientAsset.Texture capeTexture = appearance.clientCape.getValue() ? texture(appearance.getCapeTexture()) : original.cape();
      ClientAsset.Texture elytraTexture = appearance.clientCape.getValue() ? texture(appearance.getCapeTexture()) : original.elytra();
      PlayerModelType model = appearance.playerSkin.getValue() ? PlayerModelType.SLIM : original.model();
      boolean secure = original.secure();
      callbackInfoReturnable.setReturnValue(new PlayerSkin(skinTexture, capeTexture, elytraTexture, model, secure));
   }

   @Unique
   private static ClientAsset.Texture texture(Identifier path) {
      return path == null ? null : new ClientAsset.ResourceTexture(path, path);
   }

   @Inject(
      method = {"Lnet/minecraft/client/multiplayer/PlayerInfo;createSkinLookup(Lcom/mojang/authlib/GameProfile;)Ljava/util/function/Supplier;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void onTexturesSupplierHead(GameProfile profile, CallbackInfoReturnable<Supplier<PlayerSkin>> callbackInfoReturnable) {
      Supplier<PlayerSkin> nelSkins = NelSkins.texturesSupplier(profile);
      if (nelSkins != null) {
         callbackInfoReturnable.setReturnValue(nelSkins);
         return;
      }
      if (shouldUseDefaultSkins()) {
         PlayerSkin defaultSkin = DefaultPlayerSkin.get(profile);
         callbackInfoReturnable.setReturnValue(() -> defaultSkin);
         callbackInfoReturnable.cancel();
      }
   }
}
