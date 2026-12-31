package net.vg.combo.combat;

import dev.architectury.event.events.common.TickEvent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The "feel" layer: extra sound and particles on top of the combat rules, and a short hit-stop on
 * finishers (the target hangs in place for a moment before the knockback lands). Only vanilla
 * sounds, re-pitched and layered.
 */
public final class ComboFeel {
    /** Ticks a finisher's target hangs before it flies. */

    private record Hold(Entity target, int ticksLeft, Runnable then) {}

    private static final List<Hold> HOLDS = new ArrayList<>();

    private ComboFeel() {}

    public static void init() {
        TickEvent.SERVER_POST.register(server -> tickHolds());
    }

    // ---- sound helpers (vanilla sound fields are SoundEvent on some versions, Holder on others) ----

    static void play(ServerLevel level, Entity at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    static void play(ServerLevel level, Entity at, Holder<SoundEvent> sound, float volume, float pitch) {
        play(level, at, sound.value(), volume, pitch);
    }

    /** A sound only this player hears (heartbeat, finisher-ready chime). */
    static void playTo(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        playTo(player, Holder.direct(sound), volume, pitch);
    }

    static void playTo(ServerPlayer player, Holder<SoundEvent> sound, float volume, float pitch) {
        player.connection.send(new ClientboundSoundPacket(sound, SoundSource.PLAYERS,
                player.getX(), player.getEyeY(), player.getZ(), volume, pitch, player.getRandom().nextLong()));
    }

    static void burst(ServerLevel level, ParticleOptions particle, Entity at, double heightFraction, int count,
                      double spread, double speed) {
        level.sendParticles(particle, at.getX(), at.getY() + at.getBbHeight() * heightFraction, at.getZ(),
                count, spread, spread, spread, speed);
    }

    static BlockParticleOption block(BlockState state) {
        return new BlockParticleOption(ParticleTypes.BLOCK, state);
    }

    // ---- combo hits ----

    /** Each combo hit before the finisher swooshes a little higher, with a weapon-specific hit sound. */
    public static void comboStep(ServerLevel level, ServerPlayer player, Entity target, int stage, WeaponCategory category) {
        ComboSounds.play(level, player, ComboSounds.COMBO_SWING, 1.0F, 0.85F + 0.2F * stage);
        weaponHit(level, target, category, 0.8F + 0.15F * stage);
        if (category.heavy()) {
            // A heavy weapon cuts the air with a deeper whoosh.
            ComboSounds.play(level, player, ComboSounds.HEAVY_SWING, 1.0F, 1.0F);
        }
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6D, target.getZ(),
                3 + stage * 2, 0.2D, 0.2D, 0.2D, 0.1D);
        if (stage == ComboCombat.COMBO_LENGTH - 1) {
            // Next hit is the finisher: a soft chime only the attacker hears, and a glint on the target.
            ComboSounds.playTo(player, ComboSounds.FINISHER_READY, 1.0F, 1.0F);
            burst(level, ParticleTypes.ENCHANTED_HIT, target, 0.8D, 6, 0.25D, 0.05D);
        }
    }

    /** Material of the hit: steel, wood, stone, dirt, crops or knuckles. */
    static void weaponHit(ServerLevel level, Entity target, WeaponCategory category, float pitch) {
        ComboSounds.ComboSound sound = switch (category) {
            case SWORD -> ComboSounds.HIT_SWORD;
            case AXE -> ComboSounds.HIT_AXE;
            case MACE -> ComboSounds.HIT_MACE;
            case TRIDENT -> ComboSounds.HIT_TRIDENT;
            case SPEAR -> ComboSounds.HIT_SPEAR;
            case PICKAXE -> ComboSounds.HIT_PICKAXE;
            case SHOVEL -> ComboSounds.HIT_SHOVEL;
            case HOE -> ComboSounds.HIT_HOE;
            case FIST -> ComboSounds.HIT_FIST;
            default -> ComboSounds.HIT_OTHER;
        };
        ComboSounds.play(level, target, sound, 1.0F, pitch);
    }

    /** The finisher's weight: a low thud under the hit, a sweep slash and the weapon's own finisher sound. */
    public static void finisherImpact(ServerLevel level, Entity target, WeaponCategory category) {
        ComboSounds.play(level, target, ComboSounds.FINISHER, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ(),
                1, 0.0D, 0.0D, 0.0D, 0.0D);
        ComboSounds.play(level, target, switch (category) {
            case SWORD -> ComboSounds.FINISHER_SWORD;
            case AXE -> ComboSounds.FINISHER_AXE;
            case MACE -> ComboSounds.FINISHER_MACE;
            default -> ComboSounds.FINISHER_OTHER;
        }, 1.0F, 1.0F);
    }

    /** A finisher that kills: a low gong and a ring of sparks where the target stood. */
    public static void finisherKill(ServerLevel level, Entity target) {
        ComboSounds.play(level, target, ComboSounds.FINISHER_KILL, 1.0F, 1.0F);
        double y = target.getY() + target.getBbHeight() * 0.5D;
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2.0D * i / 16.0D;
            level.sendParticles(ParticleTypes.END_ROD, target.getX(), y, target.getZ(), 0,
                    Math.cos(a), 0.05D, Math.sin(a), 0.25D);
        }
        burst(level, ParticleTypes.CRIT, target, 0.5D, 24, 0.4D, 0.4D);
    }

    /** A dazed thud: the staggered target's feet hit the ground hard, kicking up its floor block. */
    public static void staggerThud(ServerLevel level, Entity target) {
        ComboSounds.play(level, target, ComboSounds.STAGGER, 1.0F, 1.0F);
        BlockState ground = level.getBlockState(BlockPos.containing(target.getX(), target.getY() - 0.2D, target.getZ()));
        if (ground.isAir()) {
            ground = Blocks.DIRT.defaultBlockState();
        }
        level.sendParticles(block(ground), target.getX(), target.getY() + 0.05D, target.getZ(), 14, 0.35D, 0.02D, 0.35D, 0.1D);
    }

    /** Backstab: a thin, nasty sting and a puff of enchant sparks on the target's back. */
    public static void backstabSting(ServerLevel level, ServerPlayer player, Entity target) {
        ComboSounds.play(level, target, ComboSounds.BACKSTAB, 1.0F, 1.0F);
        Vec3 back = player.position().subtract(target.position()).normalize().scale(target.getBbWidth() * 0.5D);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX() + back.x, target.getY() + target.getBbHeight() * 0.6D,
                target.getZ() + back.z, 14, 0.12D, 0.2D, 0.12D, 0.25D);
    }

    /** Freezes the target for the configured hit-stop ticks, then runs the knockback. */
    public static void hitStop(Entity target, Runnable knockback) {
        if (net.vg.combo.config.ComboConfig.hitStopTicks <= 0) {
            knockback.run();
            markMoved(target);
            return;
        }
        target.setDeltaMovement(Vec3.ZERO);
        markMoved(target);
        synchronized (HOLDS) {
            HOLDS.add(new Hold(target, net.vg.combo.config.ComboConfig.hitStopTicks, () -> {
                knockback.run();
                markMoved(target); // sends the new motion to clients
            }));
        }
    }

    /** Makes the server send the entity's new motion to clients this tick. */
    public static void markMoved(Entity entity) {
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

    // ---- defence ----

    /** A bright metal "ting" and sparks between the shield and the attacker. */
    public static void parry(ServerLevel level, ServerPlayer defender, Entity attacker) {
        ComboSounds.play(level, defender, ComboSounds.PARRY, 1.0F, 1.0F);
        Vec3 mid = defender.position().add(attacker.position()).scale(0.5D).add(0.0D, defender.getBbHeight() * 0.6D, 0.0D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, mid.x, mid.y, mid.z, 18, 0.15D, 0.2D, 0.15D, 0.35D);
        level.sendParticles(ParticleTypes.CRIT, mid.x, mid.y, mid.z, 8, 0.1D, 0.1D, 0.1D, 0.3D);
    }

    /** Projectile parry: the same ting plus a deflect whoosh, sparks right in front of the shield. */
    public static void projectileParry(ServerLevel level, ServerPlayer defender, Vec3 at) {
        ComboSounds.play(level, defender, ComboSounds.PROJECTILE_PARRY, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 22, 0.12D, 0.12D, 0.12D, 0.45D);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.1D, 0.1D, 0.1D, 0.4D);
    }

    /** Raising the shield opens the parry window: a quiet metal "shk" and a glint on the shield. */
    public static void shieldRaised(ServerLevel level, ServerPlayer player) {
        ComboSounds.play(level, player, ComboSounds.SHIELD_READY, 1.0F, 1.0F);
        Vec3 look = player.getLookAngle();
        Vec3 side = new Vec3(look.z, 0.0D, -look.x).normalize().scale(0.35D); // off-hand side
        Vec3 at = player.getEyePosition().add(look.scale(0.8D)).add(side).add(0.0D, -0.35D, 0.0D);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.08D, 0.12D, 0.08D, 0.01D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4, 0.1D, 0.15D, 0.1D, 0.05D);
    }

    /** A soft whoosh and a puff of dust where the dodge started. */
    public static void dodge(ServerLevel level, ServerPlayer player) {
        ComboSounds.play(level, player, ComboSounds.DODGE, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 0.1D, player.getZ(), 8, 0.25D, 0.05D, 0.25D, 0.02D);
    }

    /** A dodge that actually slipped a hit: a high blink and a smear of portal dust. */
    public static void perfectDodge(ServerLevel level, ServerPlayer player) {
        ComboSounds.play(level, player, ComboSounds.PERFECT_DODGE, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1.0D, player.getZ(), 30, 0.3D, 0.5D, 0.3D, 0.05D);
    }

    /** A tired huff the moment the stamina bar empties. */
    public static void outOfBreath(ServerLevel level, ServerPlayer player) {
        ComboSounds.play(level, player, ComboSounds.OUT_OF_BREATH, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getEyeY() - 0.1D, player.getZ(), 3, 0.15D, 0.05D, 0.15D, 0.01D);
    }

    /** Low stamina: a heartbeat only you hear, quicker and louder as the bar drains. */
    public static void heartbeat(ServerPlayer player, float fraction) {
        ComboSounds.playTo(player, ComboSounds.HEARTBEAT, 0.5F + (0.25F - fraction) * 2.0F, 1.0F);
    }

    /** Catching your breath after running dry. */
    public static void breath(ServerPlayer player) {
        ComboSounds.playTo(player, ComboSounds.CATCH_BREATH, 1.0F, 1.0F);
    }
}
