package dev.southside.utils.player;

import dev.southside.utils.types.Rotation;
import net.minecraft.world.phys.Vec3;

public record AimPoint(Vec3 position, Rotation rotation) {
}
