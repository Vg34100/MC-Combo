package net.vg.combo.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.vg.combo.combat.ComboDodge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * A dodge makes the player invulnerable for a few ticks, and a Warden drops any target that is
 * invulnerable: its charged sonic boom then never fires, so Not Today could never happen. The
 * Warden keeps seeing a dodging player as a target; the dodge's own immunity still eats the boom.
 */
@Mixin(Warden.class)
public abstract class WardenDodgeMixin {
    @Redirect(method = "canTargetEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;isInvulnerable()Z"))
    private boolean combo$seeThroughDodge(LivingEntity target) {
        if (target instanceof Player player && ComboDodge.isDodging(player)) {
            return false;
        }
        return target.isInvulnerable();
    }
}
