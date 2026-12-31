package net.vg.combo.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.vg.combo.combat.ComboBleed;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Finishing a honey bottle or a bucket of milk stops a bleed, the way honey cures poison. */
@Mixin(LivingEntity.class)
public abstract class BleedCureMixin {
    @Inject(method = "completeUsingItem", at = @At("HEAD"))
    private void combo$cureBleed(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self.level() instanceof ServerLevel)) return;
        ItemStack using = self.getUseItem();
        if (using.is(Items.HONEY_BOTTLE) || using.is(Items.MILK_BUCKET)) {
            ComboBleed.cure(self);
        }
    }
}
