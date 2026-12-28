package net.vg.combo.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.vg.combo.combat.ComboDodge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Notices when a dodge's immunity frames actually turn a hit away: {@code isInvulnerableTo} is the
 * check the damage code asks before applying a hit, so a {@code true} answer mid-dodge means the
 * dodge just slipped something.
 */
@Mixin(Player.class)
public abstract class PlayerDodgeMixin {
    @Inject(method = "isInvulnerableTo", at = @At("RETURN"))
    private void combo$noticeSlippedHit(
            //? if >=26.1 {
            net.minecraft.server.level.ServerLevel level,
            //? }
            DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && (Object) this instanceof ServerPlayer player && ComboDodge.isDodging(player)
                && source.getEntity() != null) {
            ComboDodge.onHitSlipped(player, source);
        }
    }
}
