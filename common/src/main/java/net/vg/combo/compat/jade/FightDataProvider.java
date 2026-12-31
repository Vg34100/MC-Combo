package net.vg.combo.compat.jade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.vg.combo.combat.ComboBleed;
import net.vg.combo.combat.ComboCombat;
import net.vg.combo.util.ComboIds;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IServerDataProvider;

/** Server side: bleed and stagger ticks left, which the client does not otherwise know. */
public enum FightDataProvider implements IServerDataProvider<EntityAccessor> {
    INSTANCE;

    static final Identifier UID = ComboIds.id("fight");
    static final String BLEED = "ComboBleedTicks";
    static final String STAGGER = "ComboStaggerTicks";

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, EntityAccessor accessor) {
        if (!(accessor.getEntity() instanceof LivingEntity living)) return;
        int bleed = ComboBleed.remainingTicks(living);
        int stagger = ComboCombat.staggerTicksLeft(living);
        if (bleed > 0) data.putInt(BLEED, bleed);
        if (stagger > 0) data.putInt(STAGGER, stagger);
    }
}
