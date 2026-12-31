package net.vg.combo.combat;

import net.vg.combo.network.ComboNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.vg.combo.config.ComboConfig;
import net.vg.combo.network.ComboBackstabPayload;
import net.vg.combo.network.ComboDamagePopupPayload;
import net.vg.combo.network.ComboStaggerPayload;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative melee combo tracking. All calls happen on the server game thread
 * from the {@code Player.attack} redirect, so no external synchronization is needed here.
 */
public final class ComboCombat {
    // Structural: finisher-detection logic assumes exactly a 3-stage chain. Not a tuning knob.
    public static final int COMBO_LENGTH = 3;
    private static final double STAGGER_VISUAL_RADIUS = 24.0D;

    private static final Map<UUID, ComboState> STATES = new HashMap<>();

    private static final int HURT_IMMUNITY_TICKS = 10;

    private ComboCombat() {
    }

    public static PendingAttack prepareAttack(ServerPlayer player, Entity target, long gameTime,
                                               float attackStrength, float weaponDelayTicks) {
        ComboState state = STATES.computeIfAbsent(player.getUUID(), id -> new ComboState());
        // Fast weapons (fists) recharge before vanilla hurt immunity ends, so never allow less than that.
        int allowedGapTicks = Math.max(Math.round(weaponDelayTicks), HURT_IMMUNITY_TICKS) + ComboConfig.timeoutSlackTicks;

        int activeStage = state.stage;
        if (activeStage > 0 && gameTime - state.lastConfirmedTick > allowedGapTicks) {
            activeStage = 0;
        }

        // One swing that hits several targets (a spear jab) only counts once.
        if (attackStrength < ComboConfig.minAttackStrength || (state.lastConfirmedTick == gameTime && gameTime > 0)) {
            return new PendingAttack(false, false, 1.0F, activeStage, gameTime, allowedGapTicks, false, false);
        }

        boolean backstab = isBackstab(player, target);
        float backstabFactor = backstab ? (float) ComboConfig.backstabDamageMultiplier : 1.0F;

        float finisherFactor = (float) ComboConfig.finisherDamageMultiplier
                * ComboFinishers.damageBonus(player, target, WeaponCategory.resolve(player.getMainHandItem()));

        boolean parryArmed = state.parryFinisherExpiresTick > 0 && gameTime <= state.parryFinisherExpiresTick;
        if (parryArmed) {
            return new PendingAttack(true, true, finisherFactor * backstabFactor,
                    COMBO_LENGTH, gameTime, allowedGapTicks, backstab, true);
        }

        int prospectiveStage = activeStage + 1;
        boolean finisher = prospectiveStage >= COMBO_LENGTH;
        float multiplier = (finisher ? finisherFactor : 1.0F) * backstabFactor;
        return new PendingAttack(true, finisher, multiplier, prospectiveStage, gameTime, allowedGapTicks, backstab, false);
    }

    private static boolean isBackstab(ServerPlayer player, Entity target) {
        return player.isCrouching() && target instanceof LivingEntity && isBehind(player, target);
    }

    /**
     * Whether {@code mover} is standing within a configurable arc directly behind {@code facer}'s
     * own facing direction (both projected to the horizontal plane, so looking up or down doesn't
     * affect it). Shared by the backstab damage bonus and {@code StealthVisibilityMixin} (a mob's
     * own facing direction also determines how easily it notices a sneaking player approaching
     * from its blind spot).
     */
    public static boolean isBehind(Entity mover, Entity facer) {
        double dx = mover.getX() - facer.getX();
        double dz = mover.getZ() - facer.getZ();
        double lengthSq = dx * dx + dz * dz;
        if (lengthSq < 1.0E-4) {
            return false;
        }
        double length = Math.sqrt(lengthSq);
        double towardMoverX = dx / length;
        double towardMoverZ = dz / length;

        Vec3 facing = facer.getLookAngle();
        double facingLengthSq = facing.x * facing.x + facing.z * facing.z;
        if (facingLengthSq < 1.0E-4) {
            return false;
        }
        double facingLength = Math.sqrt(facingLengthSq);
        double facingX = facing.x / facingLength;
        double facingZ = facing.z / facingLength;

        double dot = towardMoverX * facingX + towardMoverZ * facingZ;
        double thresholdDot = Math.cos(Math.toRadians(180.0 - ComboConfig.backstabConeDegrees / 2.0));
        return dot <= thresholdDot;
    }

    public static ConfirmResult confirmAttack(ServerPlayer player, PendingAttack pending, boolean didDamage) {
        if (!didDamage || !pending.countsTowardCombo()) {
            return ConfirmResult.NONE;
        }

        ComboState state = STATES.computeIfAbsent(player.getUUID(), id -> new ComboState());
        state.lastConfirmedTick = pending.gameTime();

        if (pending.finisher()) {
            state.stage = 0;
            state.parryFinisherExpiresTick = 0;
            return new ConfirmResult(true, true, COMBO_LENGTH, 0);
        }

        state.stage = pending.prospectiveStage();
        return new ConfirmResult(true, false, state.stage, pending.allowedGapTicks());
    }

    /**
     * Arms a one-shot bonus: the next hit this player lands (on anything, before the window
     * expires) is treated as a finisher outright, bypassing the normal 3-stage progression.
     */
    public static void armParryFinisher(ServerPlayer player, long gameTime) {
        ComboState state = STATES.computeIfAbsent(player.getUUID(), id -> new ComboState());
        state.parryFinisherExpiresTick = gameTime + ComboConfig.parryFinisherWindowTicks;
    }

    public static void applyFinisherFeedback(ServerPlayer player, Entity target, ServerLevel level, boolean smash) {
        ComboStamina.drainSpike(player, (float) ComboConfig.staminaFinisherSpike);

        WeaponCategory category = WeaponCategory.resolve(player.getMainHandItem());
        double categoryMultiplier = switch (category) {
            case AXE -> ComboConfig.axeKnockbackMultiplier;
            case MACE -> ComboConfig.maceKnockbackMultiplier;
            default -> 1.0D;
        };
        double knockback = ComboConfig.finisherExtraKnockback * categoryMultiplier
                * ComboFinishers.knockbackFactor(player, category);
        double lift = ComboFinishers.lift(category);

        // Hit-stop: the target hangs for a moment, then the knockback lands.
        ComboFeel.hitStop(target, () -> {
            double dx = player.getX() - target.getX();
            double dz = player.getZ() - target.getZ();
            double lengthSq = dx * dx + dz * dz;
            if (lengthSq > 1.0E-4) {
                double length = Math.sqrt(lengthSq);
                double nx = dx / length;
                double nz = dz / length;
                if (target instanceof LivingEntity livingTarget) {
                    // Direction convention matches vanilla LivingEntity#actuallyHurt: push away from the attacker.
                    //? if >=26.2 {
                    /*livingTarget.knockback(knockback, nx, nz, player.damageSources().playerAttack(player), 0.0F, true);
                    *///? } else {
                    livingTarget.knockback(knockback, nx, nz);
                    //? }
                } else {
                    target.push(-nx * knockback, 0.1D, -nz * knockback);
                }
            }
            if (lift > 0.0D) {
                target.push(0.0D, lift, 0.0D);
            }
        });
        ComboFeel.finisherImpact(level, target, category);
        ComboFinishers.apply(player, target, level, category);

        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                14, 0.3D, 0.35D, 0.3D, 0.05D);

        if (target instanceof LivingEntity livingTarget) {
            applyStagger(livingTarget, level);

            boolean bleedAllowed = !(livingTarget instanceof Player) || ComboConfig.pvpBleedEnabled;
            if (category == WeaponCategory.SWORD && ComboConfig.swordBleedDurationTicks > 0 && livingTarget.isAlive() && bleedAllowed) {
                if (ComboConfig.realBleedEnabled) {
                    ComboBleed.apply(livingTarget, level, ComboConfig.swordBleedDurationTicks, ComboConfig.swordBleedAmplifier, player);
                } else {
                    livingTarget.addEffect(new MobEffectInstance(
                            MobEffects.WITHER, ComboConfig.swordBleedDurationTicks, ComboConfig.swordBleedAmplifier));
                }
            }

            if (livingTarget.isDeadOrDying()) {
                ComboFeel.finisherKill(level, target);
            }
        }

        if (category == WeaponCategory.MACE) {
            applyMaceSplash(player, target, level);
            if (smash && ComboConfig.maceSmashShockwaveEnabled) {
                ComboFinishers.maceShockwave(player, target, level);
            }
        }
    }

    public static void applyBackstabFeedback(ServerPlayer player, Entity target, ServerLevel level) {
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.6F);
        ComboFeel.backstabSting(level, player, target);
        //? if >=26.2 {
        /*if (target.getType() == net.minecraft.world.entity.EntityTypes.ENDERMAN) {
        *///? } else {
        if (target.getType() == net.minecraft.world.entity.EntityType.ENDERMAN) {
        //? }
            ComboAdvancements.award(player, ComboAdvancements.BEHIND_YOU);
        }

        // Display preference is read client-side (see Combo.java's receiver) rather than gated
        // here, since the server's own config copy isn't necessarily the attacking player's.
        ComboNetworking.sendToPlayer(player, new ComboBackstabPayload());
    }

    private static final java.util.WeakHashMap<LivingEntity, Long> STAGGERED_UNTIL = new java.util.WeakHashMap<>();

    /** Game ticks of stagger left on this entity (for the Jade line), 0 when none. */
    public static int staggerTicksLeft(LivingEntity target) {
        Long until = STAGGERED_UNTIL.get(target);
        if (until == null) return 0;
        long left = until - target.level().getGameTime();
        if (left <= 0) {
            STAGGERED_UNTIL.remove(target);
            return 0;
        }
        return (int) left;
    }

    /** Reused by both the finisher payoff and a successful parry. */
    public static void applyStagger(LivingEntity target, ServerLevel level) {
        int duration = ComboConfig.staggerDurationTicks;
        if (duration <= 0) {
            return;
        }
        STAGGERED_UNTIL.put(target, level.getGameTime() + duration);

        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, duration, ComboConfig.staggerSlownessAmplifier));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, duration, ComboConfig.staggerWeaknessAmplifier));
        ComboFeel.staggerThud(level, target);

        ComboNetworking.sendToPlayers(
                level.getPlayers(p -> p.distanceToSqr(target) <= STAGGER_VISUAL_RADIUS * STAGGER_VISUAL_RADIUS),
                new ComboStaggerPayload(target.getId(), duration));
    }

    private static void applyMaceSplash(ServerPlayer player, Entity target, ServerLevel level) {
        double radius = ComboConfig.maceAoeRadius;
        if (radius <= 0.0D) {
            return;
        }

        float splashDamage = (float) ComboConfig.maceAoeDamage;
        DamageSource source = player.damageSources().playerAttack(player);
        AABB area = target.getBoundingBox().inflate(radius);

        for (LivingEntity nearby : level.getEntities(EntityTypeTest.forClass(LivingEntity.class), area,
                e -> e != target && e != player && e.isAlive())) {
            float healthBefore = nearby.getHealth();
            nearby.hurt(source, splashDamage);

            float dealt = healthBefore - nearby.getHealth();
            if (dealt > 0.0F) {
                ComboNetworking.sendToPlayer(player, new ComboDamagePopupPayload(nearby.getId(), dealt,
                        ComboDamagePopupPayload.SPLASH, nearby.isDeadOrDying()));
            }
        }
    }

    public static void clear(Player player) {
        STATES.remove(player.getUUID());
    }

    public record PendingAttack(boolean countsTowardCombo, boolean finisher, float damageMultiplier,
                                 int prospectiveStage, long gameTime, int allowedGapTicks, boolean backstab,
                                 boolean fromParry) {
    }

    public record ConfirmResult(boolean advanced, boolean finisher, int stage, int remainingTicks) {
        static final ConfirmResult NONE = new ConfirmResult(false, false, 0, 0);
    }
}
