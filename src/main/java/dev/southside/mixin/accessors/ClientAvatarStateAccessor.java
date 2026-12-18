package dev.southside.mixin.accessors;

import net.minecraft.client.entity.ClientAvatarState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientAvatarState.class)
public interface ClientAvatarStateAccessor {
    @Accessor("xCloak") void southside$setXCloak(double value);
    @Accessor("yCloak") void southside$setYCloak(double value);
    @Accessor("zCloak") void southside$setZCloak(double value);
    @Accessor("xCloakO") void southside$setXCloakO(double value);
    @Accessor("yCloakO") void southside$setYCloakO(double value);
    @Accessor("zCloakO") void southside$setZCloakO(double value);
}
