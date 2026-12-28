package net.vg.combo.combat;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
//? if >=1.21 {
import net.minecraft.world.entity.projectile.ProjectileDeflection;
//? } else {
/*import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
*///? }
//? if >=26.1 {
import net.minecraft.world.entity.EntityReference;
//? }

/**
 * Projectile parry: a shield raised just in time sends arrows, tridents and fireballs back at
 * whoever shot them. Runs every tick while the parry window is open and catches projectiles that
 * will reach the shield within the next tick or two, before vanilla's own block can absorb them.
 * Uses vanilla's {@code ProjectileDeflection} where it exists (1.21+), a manual reversal on 1.20.1.
 */
public final class ComboProjectileParry {
    private static final Logger LOGGER = LogUtils.getLogger();

    private ComboProjectileParry() {}

    static void tick(ServerPlayer player, ServerLevel level) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(6.0D),
                p -> p.isAlive() && p.getOwner() != player)) {
            Vec3 velocity = projectile.getDeltaMovement();
            double speed = velocity.length();
            if (speed < 0.05D) continue; // stuck in the ground or hovering
            Vec3 toPlayer = eye.subtract(projectile.position());
            double distance = toPlayer.length();
            if (distance > speed * 2.0D + 1.5D) continue; // not arriving within ~2 ticks
            if (velocity.dot(toPlayer) <= 0.0D) continue; // flying away
            if (look.dot(toPlayer.scale(-1.0D / Math.max(distance, 1.0E-4))) < 0.2D) continue; // not in front of the shield
            deflect(player, level, projectile, speed);
        }
    }

    private static void deflect(ServerPlayer player, ServerLevel level, Projectile projectile, double speed) {
        Entity shooter = projectile.getOwner();
        Vec3 hitPoint = projectile.position();

        //? if >=26.3 {
        /*projectile.deflect(ProjectileDeflection.AIM_DEFLECT, player, EntityReference.of(player), true, new Vec3(1.0D, 1.0D, 1.0D));
        *///? } else if >=26.1 {
        projectile.deflect(ProjectileDeflection.AIM_DEFLECT, player, EntityReference.of(player), true);
        //? } else if >=1.21 {
        /*projectile.deflect(ProjectileDeflection.AIM_DEFLECT, player, player, true);
        *///? } else {
        /*projectile.setOwner(player);
        *///? }

        // Send it back at the shooter (or where the player looks if there is none), a bit faster.
        Vec3 target = shooter != null && shooter.isAlive()
                ? shooter.position().add(0.0D, shooter.getBbHeight() * 0.6D, 0.0D)
                : player.getEyePosition().add(player.getLookAngle().scale(20.0D));
        Vec3 dir = target.subtract(projectile.position()).normalize();
        double returnSpeed = Math.max(speed * 1.15D, 1.2D);
        Vec3 velocity = dir.scale(returnSpeed);
        projectile.setDeltaMovement(velocity);
        //? if <1.21 {
        /*if (projectile instanceof AbstractHurtingProjectile fireball) {
            fireball.xPower = dir.x * 0.1D;
            fireball.yPower = dir.y * 0.1D;
            fireball.zPower = dir.z * 0.1D;
        }
        *///? }
        double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        projectile.setYRot((float) (Math.atan2(velocity.x, velocity.z) * (180.0D / Math.PI)));
        projectile.setXRot((float) (Math.atan2(velocity.y, horizontal) * (180.0D / Math.PI)));
        projectile.yRotO = projectile.getYRot();
        projectile.xRotO = projectile.getXRot();
        ComboFeel.markMoved(projectile);

        LOGGER.info("combo-parry: PROJECTILE PARRY defender={} projectile={} shooter={}",
                player.getName().getString(), projectile.getType(), shooter == null ? "none" : shooter.getType());
        ComboFeel.projectileParry(level, player, hitPoint);
        ComboAdvancements.award(player, ComboAdvancements.RETURN_TO_SENDER);
    }
}
