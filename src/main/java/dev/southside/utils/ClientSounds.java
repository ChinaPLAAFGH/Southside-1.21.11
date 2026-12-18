package dev.southside.utils;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class ClientSounds {
   public static final Identifier SIGMA_ENABLE_ID = Identifier.parse("southside:sactivate");
   public static final Identifier SIGMA_DISABLE_ID = Identifier.parse("southside:sdeactivate");
   public static final Identifier DEFAULT_ENABLE_ID = Identifier.fromNamespaceAndPath("southside", "toggleon");
   public static final Identifier DEFAULT_DISABLE_ID = Identifier.fromNamespaceAndPath("southside", "toggleoff");
   public static final Identifier PIANO_ENABLE_ID = Identifier.fromNamespaceAndPath("southside", "toggleon2");
   public static final Identifier PIANO_DISABLE_ID = Identifier.fromNamespaceAndPath("southside", "toggleoff2");
   public static final SoundEvent SIGMA_ENABLE = SoundEvent.createVariableRangeEvent(SIGMA_ENABLE_ID);
   public static final SoundEvent SIGMA_DISABLE = SoundEvent.createVariableRangeEvent(SIGMA_DISABLE_ID);
   public static final SoundEvent DEFAULT_ENABLE = SoundEvent.createVariableRangeEvent(DEFAULT_ENABLE_ID);
   public static final SoundEvent DEFAULT_DISABLE = SoundEvent.createVariableRangeEvent(DEFAULT_DISABLE_ID);
   public static final SoundEvent PIANO_ENABLE = SoundEvent.createVariableRangeEvent(PIANO_ENABLE_ID);
   public static final SoundEvent PIANO_DISABLE = SoundEvent.createVariableRangeEvent(PIANO_DISABLE_ID);

   private ClientSounds() {
   }
}
