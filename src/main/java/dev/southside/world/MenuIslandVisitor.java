package dev.southside.world;

import com.mojang.authlib.GameProfile;
import dev.southside.Southside;
import dev.southside.gui.menu.MenuSkin;
import dev.southside.render.MenuIslandNectarDrops;
import dev.southside.render.MenuIslandSkinParticles;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The person from the main menu, seated on the island's front edge in the playable copy.
 *
 * <p>It is a client-side entity only: the integrated server never knows about it, so it cannot be
 * hit, saved or replicated. The seated model pose itself is applied by
 * {@code MixinPlayerEntityModel}, which asks {@link #isSeated(int)} about the render state id.
 */
public class MenuIslandVisitor extends RemotePlayer {
    private static final float HEAD_TURN_SPEED = 0.22F;
    private static final float MAX_HEAD_TURN = 70.0F;
    private static final float MAX_LOOK_PITCH = 35.0F;
    private static final long TOUCH_COOLDOWN_MS = 1200L;
    private static final float NOD_SPEED = 0.032F;
    private static final long HEART_INTERVAL_MS = 220L;
    /** Three health drops on the figure itself; the nectar stops once the last one has happened. */
    private static final long DAMAGE_FIRST_MS = 1_700L;
    private static final long DAMAGE_INTERVAL_MS = 900L;
    private static final int DAMAGE_HITS = 3;
    private static final long NECTAR_INTERVAL_MS = 220L;
    private static final long NECTAR_DURATION_MS =
            DAMAGE_FIRST_MS + (DAMAGE_HITS - 1) * DAMAGE_INTERVAL_MS + 600L;
    private static final MenuSkin MENU_SKIN = new MenuSkin();
    private static volatile int seatedRenderStateId = -1;

    private final double homeX;
    private final double homeY;
    private final double homeZ;
    private final float restYaw;
    private PlayerSkin seatedSkin;
    private Identifier seatedSkinTexture;
    private long nextTouchAt;
    private long chewUntil;
    private long heartsUntil;
    private long nextHeartAt;
    private long damageUntil;
    private long nextDamageAt;
    private long nectarUntil;
    private long nextNectarAt;

    public MenuIslandVisitor(ClientLevel world, GameProfile source, double x, double y, double z, float yaw) {
        // A fresh UUID is required: the client indexes entities by UUID and silently drops duplicates.
        super(world, new GameProfile(UUID.randomUUID(), source.name()));
        this.homeX = x;
        this.homeY = y;
        this.homeZ = z;
        this.restYaw = yaw;
        this.setPos(x, y, z);
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.yBodyRot = yaw;
        this.yBodyRotO = yaw;
        this.yHeadRot = yaw;
        this.yHeadRotO = yaw;
        this.setXRot(0.0F);
        this.xRotO = 0.0F;
        this.setNoGravity(true);
        this.setInvulnerable(true);
        this.setSilent(true);
        // Same skin customisation as the menu figure, so the jacket, sleeves, pants and hat layers show.
        LocalPlayer local = Minecraft.getInstance().player;
        if (local != null) {
            this.getEntityData().set(Player.DATA_PLAYER_MODE_CUSTOMISATION,
                    local.getEntityData().get(Player.DATA_PLAYER_MODE_CUSTOMISATION));
        }
        seatedRenderStateId = this.getId();
    }

    /** True when the given render state belongs to the seated menu visitor. */
    public static boolean isSeated(int renderStateId) {
        int seatedId = seatedRenderStateId;
        return seatedId >= 0 && renderStateId == seatedId;
    }

    @Override
    public PlayerSkin getSkin() {
        // Exactly the menu's rule: a premium session uses the account skin, an offline one uses the
        // Player Appearance skin the menu preview shows.
        PlayerSkin source = MENU_SKIN.get();
        if (seatedSkin == null || !source.body().texturePath().equals(seatedSkinTexture)) {
            seatedSkinTexture = source.body().texturePath();
            // The menu preview always builds the slim model, and the render dispatcher picks the
            // model from this value, so the visitor has to advertise SLIM to match it.
            seatedSkin = source.model() == net.minecraft.world.entity.player.PlayerModelType.SLIM ? source : new PlayerSkin(
                    source.body(), source.cape(), source.elytra(),
                    net.minecraft.world.entity.player.PlayerModelType.SLIM, source.secure());
        }
        return seatedSkin;
    }

    @Override
    public void tick() {
        super.tick();
        // The visitor is pinned in place: no gravity, no knockback, no drifting.
        this.setDeltaMovement(Vec3.ZERO);
        this.setPos(this.homeX, this.homeY, this.homeZ);
        this.setYRot(this.restYaw);
        this.setYBodyRot(this.restYaw);
        this.yBodyRot = this.restYaw;
        this.lookAtPlayer();
        long now = System.currentTimeMillis();
        if (now < heartsUntil && now >= nextHeartAt) {
            this.emitHeart();
            nextHeartAt = now + HEART_INTERVAL_MS;
        }
        if (now >= nextDamageAt && now < damageUntil) {
            // "Losing health" belongs to the seated figure, not to the player.
            this.hurtTime = 10;
            this.hurtDuration = 10;
            for (int i = 0; i < 4; i++) this.emitNectar();
            nextDamageAt = now + DAMAGE_INTERVAL_MS;
        }
        if (now < nectarUntil && now >= nextNectarAt) {
            this.emitNectar();
            nextNectarAt = now + NECTAR_INTERVAL_MS;
        }
    }

    private void lookAtPlayer() {
        Player player = Minecraft.getInstance().player;
        if (player == null || player == this) return;
        Vec3 eyes = this.getEyePosition();
        Vec3 target = player.getEyePosition();
        double dx = target.x - eyes.x;
        double dy = target.y - eyes.y;
        double dz = target.z - eyes.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 0.01 && Math.abs(dy) < 0.01) return;
        float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        float targetPitch = (float) (-(Mth.atan2(dy, horizontal) * (180.0 / Math.PI)));
        float turn = Mth.wrapDegrees(targetYaw - this.restYaw);
        turn = Mth.clamp(turn, -MAX_HEAD_TURN, MAX_HEAD_TURN);
        float wantedHead = this.restYaw + turn;
        float delta = Mth.wrapDegrees(wantedHead - this.yHeadRot);
        this.yHeadRot += delta * HEAD_TURN_SPEED;
        float wantedPitch = Mth.clamp(targetPitch, -MAX_LOOK_PITCH, MAX_LOOK_PITCH);
        float pitch = this.getXRot() + (wantedPitch - this.getXRot()) * HEAD_TURN_SPEED;
        // A slow chewing nod is the audible-free confirmation that the interaction registered.
        long now = System.currentTimeMillis();
        if (now < chewUntil) {
            float weight = Math.min(1.0F, (chewUntil - now) / 250.0F);
            pitch += Mth.sin((now % 4000L) * NOD_SPEED) * 14.0F * weight;
        }
        this.setXRot(Mth.clamp(pitch, -80.0F, 60.0F));
    }

    private void emitHeart() {
        if (!(this.level() instanceof ClientLevel world)) return;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        world.addParticle(ParticleTypes.HEART,
                this.getX() + (random.nextDouble() - 0.5) * 0.35,
                this.getY() + 1.25 + random.nextDouble() * 0.15,
                this.getZ() + (random.nextDouble() - 0.5) * 0.35,
                0.0, 0.02, 0.0);
    }

    /** The white droplets a bee leaves behind after feeding, dripping from the lap. */
    private void emitNectar() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        MenuIslandNectarDrops.spawn(
                this.getX() + (random.nextDouble() - 0.5) * 0.3,
                this.getY() + 0.78,
                this.getZ() + 0.15 + (random.nextDouble() - 0.5) * 0.3);
    }

    public void despawn() {
        if (seatedRenderStateId == this.getId()) seatedRenderStateId = -1;
        this.discard();
    }

    /** A sneaking player right-clicked the seated figure: chew, hearts, then slowly lose health. */
    public static void onTouched(MenuIslandVisitor visitor, Player player) {
        Level world = visitor.level();
        if (world == null) return;
        long now = System.currentTimeMillis();
        // Debounce: holding right click must not retrigger the whole sequence every tick.
        if (now < visitor.nextTouchAt) return;
        visitor.nextTouchAt = now + TOUCH_COOLDOWN_MS;
        visitor.chewUntil = now + 1100L;
        visitor.heartsUntil = now + 1700L;
        visitor.nextHeartAt = now;
        visitor.nextDamageAt = now + DAMAGE_FIRST_MS;
        visitor.damageUntil = now + DAMAGE_FIRST_MS + (DAMAGE_HITS - 1) * DAMAGE_INTERVAL_MS + 500L;
        // The dripping starts together with the first health drop, not when the figure is touched.
        visitor.nextNectarAt = now + DAMAGE_FIRST_MS;
        visitor.nectarUntil = now + NECTAR_DURATION_MS;
        world.playSound(player, visitor.getX(), visitor.getY() + 0.8, visitor.getZ(),
                SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 1.0F, 1.02F);
        MenuIslandSkinParticles.emit(visitor.getSkin().body().texturePath(),
                visitor.getX(), visitor.getY() + 0.75, visitor.getZ() + 0.1);
        Southside.LOGGER.info("The menu visitor was touched by {}", player.getName().getString());
    }
}
