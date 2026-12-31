package net.vg.combo.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.vg.combo.client.ComboClientState;
import net.vg.combo.combat.ComboCombat;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Client side: "Staggered 1.4s", "Bleeding 2.0s", and "Finisher ready" when your next hit is the third. */
public enum FightTooltip implements IEntityComponentProvider {
    INSTANCE;

    @Override
    public Identifier getUid() {
        return FightDataProvider.UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        int stagger = ticks(data, FightDataProvider.STAGGER);
        int bleed = ticks(data, FightDataProvider.BLEED);
        if (stagger > 0) {
            tooltip.add(Component.translatable("jade.combo.staggered", seconds(stagger)).withStyle(ChatFormatting.YELLOW));
        }
        if (bleed > 0) {
            tooltip.add(Component.translatable("jade.combo.bleeding", seconds(bleed)).withStyle(ChatFormatting.RED));
        }
        if (ComboClientState.stage() == ComboCombat.COMBO_LENGTH - 1) {
            tooltip.add(Component.translatable("jade.combo.finisher_ready").withStyle(ChatFormatting.GOLD));
        }
    }

    private static String seconds(int ticks) {
        return String.format(java.util.Locale.ROOT, "%.1f", ticks / 20.0F);
    }

    private static int ticks(CompoundTag data, String key) {
        //? if >=26.1 {
        return data.getIntOr(key, 0);
        //? } else {
        /*return data.getInt(key);
        *///? }
    }
}
