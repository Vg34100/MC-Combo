package net.vg.combo.combat;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.vg.combo.config.ComboConfig;

/**
 * What the player's body does to stamina and dodging: armour weight (armour points plus toughness,
 * read from the attributes so modded armour counts), vanilla effects and the hunger bar.
 */
public final class ComboBody {
    /** Full leather is 7 armour points: at or below this counts as light. */
    private static final double LIGHT_LOAD = 7.0D;
    /** Full netherite: 20 armour + 12 toughness. */
    private static final double HEAVY_LOAD = 32.0D;

    private ComboBody() {}

    /** 0 for light armour (or none), up to 1 for full netherite. */
    public static double heaviness(Player player) {
        if (!ComboConfig.armorWeightEnabled) return 0.0D;
        double load = player.getArmorValue() + player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        if (load <= LIGHT_LOAD) return 0.0D;
        return Math.min(1.0D, (load - LIGHT_LOAD) / (HEAVY_LOAD - LIGHT_LOAD));
    }

    public static boolean isLight(Player player) {
        return ComboConfig.armorWeightEnabled
                && player.getArmorValue() + player.getAttributeValue(Attributes.ARMOR_TOUGHNESS) <= LIGHT_LOAD;
    }

    /** Dodge immunity ticks after armour weight: +2 when light, up to -3 in full netherite (never below 2). */
    public static int dodgeTicks(Player player) {
        int base = ComboConfig.dodgeInvulnerabilityTicks;
        if (!ComboConfig.armorWeightEnabled || base <= 0) return base;
        if (isLight(player)) return base + 2;
        return Math.max(Math.min(base, 2), base - (int) Math.round(3.0D * heaviness(player)));
    }

    /** Multiplier on stamina regen from armour weight and effects. */
    public static double regenMultiplier(Player player) {
        double m = 1.0D - 0.35D * heaviness(player);
        if (ComboConfig.staminaEffectsEnabled) {
            m *= 1.0D + 0.25D * level(player.getEffect(MobEffects.SPEED));
            m *= 1.0D + 0.15D * level(player.getEffect(MobEffects.HASTE));
            m *= Math.max(0.25D, 1.0D - 0.2D * level(player.getEffect(MobEffects.SLOWNESS)));
            m *= Math.max(0.25D, 1.0D - 0.25D * level(player.getEffect(MobEffects.MINING_FATIGUE)));
        }
        return m;
    }

    /** Stamina drained every tick by the Hunger effect. */
    public static float hungerDrain(Player player) {
        if (!ComboConfig.staminaEffectsEnabled) return 0.0F;
        return 0.06F * level(player.getEffect(MobEffects.HUNGER));
    }

    /** Max stamina after the hunger bar: below 6 food points it shrinks, down to half at 0. */
    public static float maxStamina(Player player) {
        float max = (float) ComboConfig.staminaMax;
        if (!ComboConfig.staminaEffectsEnabled) return max;
        int food = player.getFoodData().getFoodLevel();
        if (food >= 6) return max;
        return max * (0.5F + 0.5F * food / 6.0F);
    }

    private static int level(MobEffectInstance effect) {
        return effect == null ? 0 : effect.getAmplifier() + 1;
    }
}
