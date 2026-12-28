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
    public static final int HIT_STOP_TICKS = 3;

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
        play(level, player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.55F, 0.85F + 0.2F * stage);
        weaponHit(level, target, category, 0.8F + 0.15F * stage);
        if (category.heavy()) {
            // A heavy weapon cuts the air with a deeper whoosh.
            play(level, player, SoundEvents.ENDER_DRAGON_FLAP, 0.35F, 1.7F);
        }
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6D, target.getZ(),
                3 + stage * 2, 0.2D, 0.2D, 0.2D, 0.1D);
        if (stage == ComboCombat.COMBO_LENGTH - 1) {
            // Next hit is the finisher: a soft chime only the attacker hears, and a glint on the target.
            playTo(player, SoundEvents.NOTE_BLOCK_CHIME, 0.5F, 1.9F);
            burst(level, ParticleTypes.ENCHANTED_HIT, target, 0.8D, 6, 0.25D, 0.05D);
        }
    }

    /** Material of the hit: steel, wood, stone, dirt, crops or knuckles. */
    static void weaponHit(ServerLevel level, Entity target, WeaponCategory category, float pitch) {
        switch (category) {
            case SWORD -> play(level, target, SoundEvents.PLAYER_ATTACK_STRONG, 0.6F, 1.25F * pitch);
            case AXE -> {
                play(level, target, SoundEvents.WOOD_HIT, 0.9F, 0.7F * pitch);
                play(level, target, SoundEvents.PLAYER_ATTACK_STRONG, 0.5F, 0.8F * pitch);
            }
            case MACE -> play(level, target, SoundEvents.ANVIL_LAND, 0.2F, 0.7F * pitch);
            case TRIDENT -> play(level, target, SoundEvents.TRIDENT_HIT, 0.7F, 1.1F * pitch);
            case SPEAR -> {
                //? if >=26.1 {
                play(level, target, SoundEvents.SPEAR_HIT, 0.7F, 1.0F * pitch);
                //? } else {
                /*play(level, target, SoundEvents.TRIDENT_HIT, 0.7F, 1.3F * pitch);
                *///? }
            }
            case PICKAXE -> play(level, target, SoundEvents.STONE_HIT, 1.0F, 0.9F * pitch);
            case SHOVEL -> play(level, target, SoundEvents.GRAVEL_HIT, 1.0F, 0.9F * pitch);
            case HOE -> play(level, target, SoundEvents.CROP_BREAK, 1.0F, 1.1F * pitch);
            case FIST -> play(level, target, SoundEvents.PLAYER_ATTACK_WEAK, 0.9F, 0.7F * pitch);
            default -> play(level, target, SoundEvents.PLAYER_ATTACK_STRONG, 0.5F, pitch);
        }
    }

    /** The finisher's weight: a low thud under the hit, a sweep slash and the weapon's own finisher sound. */
    public static void finisherImpact(ServerLevel level, Entity target, WeaponCategory category) {
        play(level, target, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.6F);
        play(level, target, SoundEvents.ANVIL_LAND, 0.25F, 0.5F);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ(),
                1, 0.0D, 0.0D, 0.0D, 0.0D);
        switch (category) {
            case SWORD -> play(level, target, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.0F);
            case AXE -> {
                play(level, target, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.8F);
                play(level, target, SoundEvents.AXE_STRIP, 1.0F, 0.6F);
            }
            case MACE -> {
                //? if >=1.21 {
                play(level, target, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.0F, 1.0F);
                //? } else {
                /*play(level, target, SoundEvents.GENERIC_EXPLODE, 0.4F, 1.6F);
                *///? }
            }
            default -> play(level, target, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.9F);
        }
    }

    /** A finisher that kills: a low gong and a ring of sparks where the target stood. */
    public static void finisherKill(ServerLevel level, Entity target) {
        play(level, target, SoundEvents.BELL_BLOCK, 0.7F, 0.5F);
        play(level, target, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.6F);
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
        play(level, target, SoundEvents.GENERIC_BIG_FALL, 0.8F, 0.6F);
        BlockState ground = level.getBlockState(BlockPos.containing(target.getX(), target.getY() - 0.2D, target.getZ()));
        if (ground.isAir()) {
            ground = Blocks.DIRT.defaultBlockState();
        }
        level.sendParticles(block(ground), target.getX(), target.getY() + 0.05D, target.getZ(), 14, 0.35D, 0.02D, 0.35D, 0.1D);
    }

    /** Backstab: a thin, nasty sting and a puff of enchant sparks on the target's back. */
    public static void backstabSting(ServerLevel level, ServerPlayer player, Entity target) {
        play(level, target, SoundEvents.BEE_STING, 1.0F, 0.6F);
        play(level, target, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.8F);
        Vec3 back = player.position().subtract(target.position()).normalize().scale(target.getBbWidth() * 0.5D);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX() + back.x, target.getY() + target.getBbHeight() * 0.6D,
                target.getZ() + back.z, 14, 0.12D, 0.2D, 0.12D, 0.25D);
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
        play(level, defender, SoundEvents.ANVIL_LAND, 0.45F, 2.0F);
        play(level, defender, SoundEvents.ANVIL_PLACE, 0.3F, 1.8F);
        Vec3 mid = defender.position().add(attacker.position()).scale(0.5D).add(0.0D, defender.getBbHeight() * 0.6D, 0.0D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, mid.x, mid.y, mid.z, 18, 0.15D, 0.2D, 0.15D, 0.35D);
        level.sendParticles(ParticleTypes.CRIT, mid.x, mid.y, mid.z, 8, 0.1D, 0.1D, 0.1D, 0.3D);
    }

    /** Projectile parry: the same ting plus a deflect whoosh, sparks right in front of the shield. */
    public static void projectileParry(ServerLevel level, ServerPlayer defender, Vec3 at) {
        play(level, defender, SoundEvents.ANVIL_LAND, 0.45F, 2.0F);
        play(level, defender, SoundEvents.SHIELD_BLOCK, 1.0F, 1.6F);
        //? if >=1.21 {
        play(level, defender, SoundEvents.BREEZE_DEFLECT, 1.0F, 1.2F);
        //? } else {
        /*play(level, defender, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.6F);
        *///? }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 22, 0.12D, 0.12D, 0.12D, 0.45D);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.1D, 0.1D, 0.1D, 0.4D);
    }

    /** Raising the shield opens the parry window: a quiet metal "shk" and a glint on the shield. */
    public static void shieldRaised(ServerLevel level, ServerPlayer player) {
        play(level, player, SoundEvents.ARMOR_EQUIP_IRON, 0.5F, 1.8F);
        Vec3 look = player.getLookAngle();
        Vec3 side = new Vec3(look.z, 0.0D, -look.x).normalize().scale(0.35D); // off-hand side
        Vec3 at = player.getEyePosition().add(look.scale(0.8D)).add(side).add(0.0D, -0.35D, 0.0D);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.08D, 0.12D, 0.08D, 0.01D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 4, 0.1D, 0.15D, 0.1D, 0.05D);
    }

    /** A soft whoosh and a puff of dust where the dodge started. */
    public static void dodge(ServerLevel level, ServerPlayer player) {
        play(level, player, SoundEvents.PHANTOM_FLAP, 0.6F, 1.5F);
        level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 0.1D, player.getZ(), 8, 0.25D, 0.05D, 0.25D, 0.02D);
    }

    /** A dodge that actually slipped a hit: a high blink and a smear of portal dust. */
    public static void perfectDodge(ServerLevel level, ServerPlayer player) {
        play(level, player, SoundEvents.ENDERMAN_TELEPORT, 0.5F, 1.9F);
        play(level, player, SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.8F, 1.4F);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1.0D, player.getZ(), 30, 0.3D, 0.5D, 0.3D, 0.05D);
    }

    /** A tired huff the moment the stamina bar empties. */
    public static void outOfBreath(ServerLevel level, ServerPlayer player) {
        play(level, player, SoundEvents.HORSE_BREATHE, 0.9F, 1.7F);
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getEyeY() - 0.1D, player.getZ(), 3, 0.15D, 0.05D, 0.15D, 0.01D);
    }

    /** Low stamina: a heartbeat only you hear, quicker and louder as the bar drains. */
    public static void heartbeat(ServerPlayer player, float fraction) {
        playTo(player, SoundEvents.WARDEN_HEARTBEAT, 0.5F + (0.25F - fraction) * 2.0F, 1.25F);
    }

    /** Catching your breath after running dry. */
    public static void breath(ServerPlayer player) {
        playTo(player, SoundEvents.PLAYER_BREATH, 0.5F, 0.9F);
    }
}
