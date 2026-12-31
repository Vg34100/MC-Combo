package net.vg.combo.combat;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.vg.combo.config.ComboConfig;
import net.vg.combo.stats.ComboStats;

/**
 * Shield bash: sneak + attack with a shield in either hand shoves the mob in front of you back and
 * interrupts what it was doing (a creeper stops swelling, a mob drawing a bow or drinking stops).
 * From behind, the same input stays a backstab.
 */
public final class ComboShieldBash {
    /** How long a bashed mob stays interrupted (a creeper cannot start swelling again, a bow or potion stays down). */
    private static final int INTERRUPT_TICKS = 30;
    private static final java.util.Map<LivingEntity, Integer> INTERRUPTED = new java.util.WeakHashMap<>();

    private ComboShieldBash() {}

    public static void init() {
        dev.architectury.event.events.common.TickEvent.SERVER_POST.register(server -> tick());
    }

    private static void tick() {
        var it = INTERRUPTED.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            LivingEntity mob = e.getKey();
            if (!mob.isAlive() || e.getValue() <= 1) {
                it.remove();
                continue;
            }
            e.setValue(e.getValue() - 1);
            interrupt(mob);
        }
    }

    private static void interrupt(LivingEntity target) {
        if (target instanceof Creeper creeper) {
            creeper.setSwellDir(-1);
        }
        if (target.isUsingItem()) {
            target.stopUsingItem();
        }
    }

    public static boolean holdsShield(ServerPlayer player) {
        return player.getOffhandItem().is(Items.SHIELD) || player.getMainHandItem().is(Items.SHIELD);
    }

    /** Whether this attack should be a bash instead of a hit. */
    public static boolean wants(ServerPlayer player, Entity target, float attackStrength) {
        return ComboConfig.shieldBashEnabled && player.isCrouching() && holdsShield(player)
                && target instanceof LivingEntity && !ComboCombat.isBehind(player, target)
                && attackStrength >= ComboConfig.minAttackStrength;
    }

    /** Runs the bash. Returns false (and does nothing) when the player lacks the stamina. */
    public static boolean bash(ServerPlayer player, LivingEntity target, ServerLevel level) {
        if (!ComboStamina.consume(player, (float) ComboConfig.shieldBashStaminaCost)) {
            return false;
        }
        Vec3 away = target.position().subtract(player.position());
        Vec3 flat = new Vec3(away.x, 0.0D, away.z);
        if (flat.lengthSqr() < 1.0E-4) flat = player.getLookAngle();
        flat = new Vec3(flat.x, 0.0D, flat.z).normalize();
        double strength = 0.9D * ComboConfig.shieldBashStrength;
        //? if >=26.2 {
        /*target.knockback(strength, -flat.x, -flat.z, player.damageSources().playerAttack(player), 0.0F, true);
        *///? } else {
        target.knockback(strength, -flat.x, -flat.z);
        //? }
        target.push(0.0D, 0.1D, 0.0D);
        ComboFeel.markMoved(target);

        // Interrupt: whatever the mob was winding up stops.
        interrupt(target);
        INTERRUPTED.put(target, INTERRUPT_TICKS);
        if (target instanceof Mob mob) {
            mob.getNavigation().stop();
        }
        target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.SLOWNESS, 20, 3));

        ComboSounds.play(level, target, ComboSounds.SHIELD_BASH, 1.0F, 1.0F);
        Vec3 at = player.getEyePosition().add(flat.scale(0.9D)).add(0.0D, -0.5D, 0.0D);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.2D, 0.2D, 0.2D, 0.25D);
        level.sendParticles(ParticleTypes.POOF, target.getX(), target.getY() + 0.1D, target.getZ(), 6, 0.25D, 0.05D, 0.25D, 0.02D);
        player.awardStat(ComboStats.SHIELD_BASHES.get(), 1);
        return true;
    }
}
