package net.vg.combo.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.vg.combo.combat.ComboDodge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The dodge's damage immunity uses the entity invulnerable flag, and mobs stop attacking anything
 * invulnerable ({@code canBeSeenAsEnemy}). Without this, every mob forgot its target the moment
 * the player dodged (a Warden even cancelled its charged sonic boom). A dodging player stays an enemy.
 */
@Mixin(LivingEntity.class)
public abstract class DodgeTargetingMixin {
    @Redirect(method = "canBeSeenAsEnemy", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;isInvulnerable()Z"))
    private boolean combo$stillAnEnemyWhileDodging(LivingEntity self) {
        if (self instanceof Player player && ComboDodge.isDodging(player)) {
            return false;
        }
        return self.isInvulnerable();
    }
}
