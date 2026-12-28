package net.vg.combo.combat;

import dev.architectury.event.events.common.TickEvent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Prototype "feel" layer: extra sound and particles on top of the combat rules, and a short
 * hit-stop on finishers (the target hangs in place for a moment before the knockback lands).
 * Only vanilla sounds, re-pitched and layered.
 */
public final class ComboFeel {
    /** Ticks a finisher's target hangs before it flies. */
    public static final int HIT_STOP_TICKS = 3;

    private record Hold(Entity target, int ticksLeft, Runnable then) {}

    private static final List<Hold> HOLDS = new ArrayList<>();

    private ComboFeel() {}

    public static void init() {
        TickEvent.SERVER_POST.register(server -> tickHolds());
    }

    private static void play(ServerLevel level, Entity at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Each combo hit before the finisher swooshes a little higher. */
    public static void comboStep(ServerLevel level, ServerPlayer player, Entity target, int stage) {
        play(level, player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.55F, 0.85F + 0.2F * stage);
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6D, target.getZ(),
                3 + stage * 2, 0.2D, 0.2D, 0.2D, 0.1D);
    }

    /** The finisher's weight: a low thud under the hit and a sweep slash across the target. */
    public static void finisherImpact(ServerLevel level, Entity target) {
        play(level, target, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.6F);
        play(level, target, SoundEvents.ANVIL_LAND, 0.25F, 0.5F);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ(),
                1, 0.0D, 0.0D, 0.0D, 0.0D);
    }

    /** Freezes the target for {@link #HIT_STOP_TICKS}, then runs the knockback. */
    public static void hitStop(Entity target, Runnable knockback) {
        target.setDeltaMovement(Vec3.ZERO);
        markMoved(target);
        synchronized (HOLDS) {
            HOLDS.add(new Hold(target, HIT_STOP_TICKS, () -> {
                knockback.run();
                markMoved(target); // sends the new motion to clients
            }));
        }
    }

    /** Makes the server send the entity's new motion to clients this tick. */
    private static void markMoved(Entity entity) {
        //? if >=26.1 {
        entity.needsSync = true;
        //? } else {
        /*entity.hurtMarked = true;
        *///? }
    }

    private static void tickHolds() {
        List<Runnable> due = new ArrayList<>();
        synchronized (HOLDS) {
            for (int i = 0; i < HOLDS.size(); i++) {
                Hold h = HOLDS.get(i);
                if (!h.target().isAlive()) {
                    HOLDS.remove(i--);
                    continue;
                }
                if (h.ticksLeft() <= 1) {
                    due.add(h.then());
                    HOLDS.remove(i--);
                } else {
                    h.target().setDeltaMovement(Vec3.ZERO);
                    markMoved(h.target());
                    HOLDS.set(i, new Hold(h.target(), h.ticksLeft() - 1, h.then()));
                }
            }
        }
        due.forEach(Runnable::run);
    }

    /** A bright metal "ting" and sparks between the shield and the attacker. */
    public static void parry(ServerLevel level, ServerPlayer defender, Entity attacker) {
        play(level, defender, SoundEvents.ANVIL_LAND, 0.45F, 2.0F);
        play(level, defender, SoundEvents.ANVIL_PLACE, 0.3F, 1.8F);
        Vec3 mid = defender.position().add(attacker.position()).scale(0.5D).add(0.0D, defender.getBbHeight() * 0.6D, 0.0D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, mid.x, mid.y, mid.z, 18, 0.15D, 0.2D, 0.15D, 0.35D);
        level.sendParticles(ParticleTypes.CRIT, mid.x, mid.y, mid.z, 8, 0.1D, 0.1D, 0.1D, 0.3D);
    }

    /** A soft whoosh and a puff of dust where the dodge started. */
    public static void dodge(ServerLevel level, ServerPlayer player) {
        play(level, player, SoundEvents.PHANTOM_FLAP, 0.6F, 1.5F);
        level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 0.1D, player.getZ(), 8, 0.25D, 0.05D, 0.25D, 0.02D);
    }

    /** A tired huff the moment the stamina bar empties. */
    public static void outOfBreath(ServerLevel level, ServerPlayer player) {
        play(level, player, SoundEvents.HORSE_BREATHE, 0.9F, 1.7F);
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getEyeY() - 0.1D, player.getZ(), 3, 0.15D, 0.05D, 0.15D, 0.01D);
    }
}
