package net.vg.combo.client;

import com.mojang.serialization.Codec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21 {
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
//? } else {
/*import net.minecraft.client.gui.screens.OptionsSubScreen;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.client.gui.GuiGraphics;
*///? }
import net.minecraft.network.chat.Component;
import net.vg.combo.config.ComboConfig;

import java.util.function.Consumer;

/**
 * Standard vanilla options screen (same base class Minecraft's own settings screens use), so it
 * gets the usual label+value slider rows and a "Done" button for free, and behaves consistently
 * whether opened from ModMenu or NeoForge's native config screen entry point.
 */
public final class ComboConfigScreen extends OptionsSubScreen {
    private static final Component TITLE = Component.translatable("combo.config.title");
    //? if <1.21 {
    /*private OptionsList list;
    *///? }

    public ComboConfigScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, TITLE);
    }

    @Override
    //? if >=1.21 {
    protected void addOptions() {
    //? } else {
    /*protected void init() {
        this.list = new OptionsList(this.minecraft, this.width, this.height, 56, this.height - 32, 25);
        this.addRenderableWidget(presetButton(this.width / 2 - 155, 30));
        this.addRenderableWidget(applyButton(this.width / 2 + 5, 30));
    *///? }
        OptionInstance<Double> minAttackStrength = doubleOption(
                "combo.min_attack_strength", 0.0D, 1.0D, 100,
                ComboConfig.minAttackStrength, value -> ComboConfig.minAttackStrength = value,
                value -> String.format("%.0f%%", value * 100.0));

        OptionInstance<Integer> timeoutSlackTicks = intOption(
                "combo.timeout_slack_ticks", 0, 40,
                ComboConfig.timeoutSlackTicks, value -> ComboConfig.timeoutSlackTicks = value);

        OptionInstance<Double> finisherDamageMultiplier = doubleOption(
                "combo.finisher_damage_multiplier", 1.0D, 5.0D, 80,
                ComboConfig.finisherDamageMultiplier, value -> ComboConfig.finisherDamageMultiplier = value,
                value -> String.format("%.2fx", value));

        OptionInstance<Double> finisherExtraKnockback = doubleOption(
                "combo.finisher_extra_knockback", 0.0D, 3.0D, 60,
                ComboConfig.finisherExtraKnockback, value -> ComboConfig.finisherExtraKnockback = value,
                value -> String.format("%.2f", value));

        OptionInstance<Double> axeKnockbackMultiplier = doubleOption(
                "combo.axe_knockback_multiplier", 1.0D, 3.0D, 40,
                ComboConfig.axeKnockbackMultiplier, value -> ComboConfig.axeKnockbackMultiplier = value,
                value -> String.format("%.2fx", value));

        OptionInstance<Double> maceKnockbackMultiplier = doubleOption(
                "combo.mace_knockback_multiplier", 1.0D, 4.0D, 60,
                ComboConfig.maceKnockbackMultiplier, value -> ComboConfig.maceKnockbackMultiplier = value,
                value -> String.format("%.2fx", value));

        OptionInstance<Boolean> damagePopupEnabled = booleanOption(
                "combo.damage_popup_enabled", ComboConfig.damagePopupEnabled, value -> ComboConfig.damagePopupEnabled = value);

        OptionInstance<Integer> staggerDurationTicks = intOption(
                "combo.stagger_duration_ticks", 0, 100,
                ComboConfig.staggerDurationTicks, value -> ComboConfig.staggerDurationTicks = value);

        OptionInstance<Integer> staggerSlownessAmplifier = intOption(
                "combo.stagger_slowness_amplifier", 0, 5,
                ComboConfig.staggerSlownessAmplifier, value -> ComboConfig.staggerSlownessAmplifier = value);

        OptionInstance<Integer> staggerWeaknessAmplifier = intOption(
                "combo.stagger_weakness_amplifier", 0, 5,
                ComboConfig.staggerWeaknessAmplifier, value -> ComboConfig.staggerWeaknessAmplifier = value);

        OptionInstance<Boolean> staggerVisualEnabled = booleanOption(
                "combo.stagger_visual_enabled", ComboConfig.staggerVisualEnabled, value -> ComboConfig.staggerVisualEnabled = value);

        OptionInstance<Integer> swordBleedDurationTicks = intOption(
                "combo.sword_bleed_duration_ticks", 0, 120,
                ComboConfig.swordBleedDurationTicks, value -> ComboConfig.swordBleedDurationTicks = value);

        OptionInstance<Integer> swordBleedAmplifier = intOption(
                "combo.sword_bleed_amplifier", 0, 5,
                ComboConfig.swordBleedAmplifier, value -> ComboConfig.swordBleedAmplifier = value);

        OptionInstance<Boolean> realBleedEnabled = booleanOption(
                "combo.real_bleed_enabled", ComboConfig.realBleedEnabled, value -> ComboConfig.realBleedEnabled = value);

        OptionInstance<Double> maceAoeRadius = doubleOption(
                "combo.mace_aoe_radius", 0.0D, 8.0D, 32,
                ComboConfig.maceAoeRadius, value -> ComboConfig.maceAoeRadius = value,
                value -> String.format("%.1f", value));

        OptionInstance<Double> maceAoeDamage = doubleOption(
                "combo.mace_aoe_damage", 0.0D, 20.0D, 40,
                ComboConfig.maceAoeDamage, value -> ComboConfig.maceAoeDamage = value,
                value -> String.format("%.1f", value));

        OptionInstance<Integer> parryWindowTicks = intOption(
                "combo.parry_window_ticks", 0, 30,
                ComboConfig.parryWindowTicks, value -> ComboConfig.parryWindowTicks = value);

        OptionInstance<Double> parryKnockback = doubleOption(
                "combo.parry_knockback", 0.0D, 3.0D, 60,
                ComboConfig.parryKnockback, value -> ComboConfig.parryKnockback = value,
                value -> String.format("%.2f", value));

        OptionInstance<Integer> parryFinisherWindowTicks = intOption(
                "combo.parry_finisher_window_ticks", 0, 100,
                ComboConfig.parryFinisherWindowTicks, value -> ComboConfig.parryFinisherWindowTicks = value);

        OptionInstance<Double> shieldBlockDelayMultiplier = doubleOption(
                "combo.shield_block_delay_multiplier", 0.0D, 1.0D, 100,
                ComboConfig.shieldBlockDelayMultiplier, value -> ComboConfig.shieldBlockDelayMultiplier = value,
                value -> String.format("%.0f%%", value * 100.0));

        OptionInstance<Double> backstabDamageMultiplier = doubleOption(
                "combo.backstab_damage_multiplier", 1.0D, 3.0D, 40,
                ComboConfig.backstabDamageMultiplier, value -> ComboConfig.backstabDamageMultiplier = value,
                value -> String.format("%.2fx", value));

        OptionInstance<Integer> backstabConeDegrees = intOption(
                "combo.backstab_cone_degrees", 30, 180,
                ComboConfig.backstabConeDegrees, value -> ComboConfig.backstabConeDegrees = value);

        OptionInstance<Boolean> backstabVignetteEnabled = booleanOption(
                "combo.backstab_vignette_enabled", ComboConfig.backstabVignetteEnabled,
                value -> ComboConfig.backstabVignetteEnabled = value);

        OptionInstance<Double> sneakVisibilityMultiplier = doubleOption(
                "combo.sneak_visibility_multiplier", 0.0D, 1.0D, 100,
                ComboConfig.sneakVisibilityMultiplier, value -> ComboConfig.sneakVisibilityMultiplier = value,
                value -> String.format("%.0f%%", value * 100.0));

        OptionInstance<Double> takedownRange = doubleOption(
                "combo.takedown_range", 0.5D, 4.0D, 35,
                ComboConfig.takedownRange, value -> ComboConfig.takedownRange = value,
                value -> String.format("%.1f", value));

        OptionInstance<Double> takedownDamageMultiplier = doubleOption(
                "combo.takedown_damage_multiplier", 1.0D, 15.0D, 70,
                ComboConfig.takedownDamageMultiplier, value -> ComboConfig.takedownDamageMultiplier = value,
                value -> String.format("%.1fx", value));

        OptionInstance<Boolean> fullSneakModeEnabled = booleanOption(
                "combo.full_sneak_mode_enabled", ComboConfig.fullSneakModeEnabled,
                value -> ComboConfig.fullSneakModeEnabled = value);

        OptionInstance<Double> fullSneakOmniVisibilityMultiplier = doubleOption(
                "combo.full_sneak_omni_visibility_multiplier", 0.0D, 1.0D, 100,
                ComboConfig.fullSneakOmniVisibilityMultiplier, value -> ComboConfig.fullSneakOmniVisibilityMultiplier = value,
                value -> String.format("%.0f%%", value * 100.0));

        OptionInstance<Double> staminaMax = doubleOption(
                "combo.stamina_max", 20.0D, 200.0D, 90,
                ComboConfig.staminaMax, value -> ComboConfig.staminaMax = value,
                value -> String.format("%.0f", value));

        OptionInstance<Double> staminaRegenPerTick = doubleOption(
                "combo.stamina_regen_per_tick", 0.1D, 3.0D, 58,
                ComboConfig.staminaRegenPerTick, value -> ComboConfig.staminaRegenPerTick = value,
                value -> String.format("%.2f", value));

        OptionInstance<Integer> staminaRegenDelayTicks = intOption(
                "combo.stamina_regen_delay_ticks", 0, 100,
                ComboConfig.staminaRegenDelayTicks, value -> ComboConfig.staminaRegenDelayTicks = value);

        OptionInstance<Double> staminaSprintDrainPerTick = doubleOption(
                "combo.stamina_sprint_drain_per_tick", 0.0D, 5.0D, 100,
                ComboConfig.staminaSprintDrainPerTick, value -> ComboConfig.staminaSprintDrainPerTick = value,
                value -> String.format("%.2f", value));

        OptionInstance<Double> staminaBlockDrainPerTick = doubleOption(
                "combo.stamina_block_drain_per_tick", 0.0D, 5.0D, 100,
                ComboConfig.staminaBlockDrainPerTick, value -> ComboConfig.staminaBlockDrainPerTick = value,
                value -> String.format("%.2f", value));

        OptionInstance<Double> staminaFullSneakDrainPerTick = doubleOption(
                "combo.stamina_full_sneak_drain_per_tick", 0.0D, 5.0D, 100,
                ComboConfig.staminaFullSneakDrainPerTick, value -> ComboConfig.staminaFullSneakDrainPerTick = value,
                value -> String.format("%.2f", value));

        OptionInstance<Double> staminaDodgeCost = doubleOption(
                "combo.stamina_dodge_cost", 0.0D, 100.0D, 100,
                ComboConfig.staminaDodgeCost, value -> ComboConfig.staminaDodgeCost = value,
                value -> String.format("%.0f", value));

        OptionInstance<Double> staminaParrySpike = doubleOption(
                "combo.stamina_parry_spike", 0.0D, 50.0D, 100,
                ComboConfig.staminaParrySpike, value -> ComboConfig.staminaParrySpike = value,
                value -> String.format("%.0f", value));

        OptionInstance<Double> staminaFinisherSpike = doubleOption(
                "combo.stamina_finisher_spike", 0.0D, 50.0D, 100,
                ComboConfig.staminaFinisherSpike, value -> ComboConfig.staminaFinisherSpike = value,
                value -> String.format("%.0f", value));

        OptionInstance<Double> staminaTakedownSpike = doubleOption(
                "combo.stamina_takedown_spike", 0.0D, 50.0D, 100,
                ComboConfig.staminaTakedownSpike, value -> ComboConfig.staminaTakedownSpike = value,
                value -> String.format("%.0f", value));

        OptionInstance<Double> dodgeStrength = doubleOption(
                "combo.dodge_strength", 0.1D, 2.5D, 48,
                ComboConfig.dodgeStrength, value -> ComboConfig.dodgeStrength = value,
                value -> String.format("%.2f", value));

        OptionInstance<Integer> dodgeInvulnerabilityTicks = intOption(
                "combo.dodge_invulnerability_ticks", 0, 30,
                ComboConfig.dodgeInvulnerabilityTicks, value -> ComboConfig.dodgeInvulnerabilityTicks = value);

        OptionInstance<Integer> dodgeCooldownTicks = intOption(
                "combo.dodge_cooldown_ticks", 0, 60,
                ComboConfig.dodgeCooldownTicks, value -> ComboConfig.dodgeCooldownTicks = value);

        OptionInstance<Boolean> staminaHudEnabled = booleanOption(
                "combo.stamina_hud_enabled", ComboConfig.staminaHudEnabled, value -> ComboConfig.staminaHudEnabled = value);
        OptionInstance<Integer> staminaHudOffsetX = intOption("combo.stamina_hud_offset_x",
                -ComboConfig.HUD_OFFSET_LIMIT, ComboConfig.HUD_OFFSET_LIMIT, ComboConfig.staminaHudOffsetX, value -> ComboConfig.staminaHudOffsetX = value);
        OptionInstance<Integer> staminaHudOffsetY = intOption("combo.stamina_hud_offset_y",
                -ComboConfig.HUD_OFFSET_LIMIT, ComboConfig.HUD_OFFSET_LIMIT, ComboConfig.staminaHudOffsetY, value -> ComboConfig.staminaHudOffsetY = value);
        OptionInstance<Boolean> comboCounterEnabled = booleanOption(
                "combo.combo_counter_enabled", ComboConfig.comboCounterEnabled, value -> ComboConfig.comboCounterEnabled = value);
        OptionInstance<Integer> comboCounterOffsetX = intOption("combo.combo_counter_offset_x",
                -ComboConfig.HUD_OFFSET_LIMIT, ComboConfig.HUD_OFFSET_LIMIT, ComboConfig.comboCounterOffsetX, value -> ComboConfig.comboCounterOffsetX = value);
        OptionInstance<Integer> comboCounterOffsetY = intOption("combo.combo_counter_offset_y",
                -ComboConfig.HUD_OFFSET_LIMIT, ComboConfig.HUD_OFFSET_LIMIT, ComboConfig.comboCounterOffsetY, value -> ComboConfig.comboCounterOffsetY = value);
        OptionInstance<Boolean> damagePopupAllHits = booleanOption(
                "combo.damage_popup_all_hits", ComboConfig.damagePopupAllHits, value -> ComboConfig.damagePopupAllHits = value);
        OptionInstance<Integer> cameraShake = labeledOption("combo.camera_shake", ComboConfig.cameraShake,
                value -> ComboConfig.cameraShake = value, "options.off", "combo.camera_shake.low", "combo.camera_shake.normal");
        OptionInstance<Integer> hitStopTicks = intOption("combo.hit_stop_ticks", 0, 5,
                ComboConfig.hitStopTicks, value -> ComboConfig.hitStopTicks = value);
        OptionInstance<Boolean> bloodParticlesEnabled = booleanOption(
                "combo.blood_particles_enabled", ComboConfig.bloodParticlesEnabled, value -> ComboConfig.bloodParticlesEnabled = value);
        OptionInstance<Boolean> bleedCured = booleanOption(
                "combo.bleed_cured_by_honey_and_milk", ComboConfig.bleedCuredByHoneyAndMilk, value -> ComboConfig.bleedCuredByHoneyAndMilk = value);
        OptionInstance<Boolean> pvpBleed = booleanOption(
                "combo.pvp_bleed_enabled", ComboConfig.pvpBleedEnabled, value -> ComboConfig.pvpBleedEnabled = value);
        OptionInstance<Boolean> armorWeight = booleanOption(
                "combo.armor_weight_enabled", ComboConfig.armorWeightEnabled, value -> ComboConfig.armorWeightEnabled = value);
        OptionInstance<Boolean> staminaEffects = booleanOption(
                "combo.stamina_effects_enabled", ComboConfig.staminaEffectsEnabled, value -> ComboConfig.staminaEffectsEnabled = value);
        OptionInstance<Boolean> shieldBashEnabled = booleanOption(
                "combo.shield_bash_enabled", ComboConfig.shieldBashEnabled, value -> ComboConfig.shieldBashEnabled = value);
        OptionInstance<Double> shieldBashCost = doubleOption(
                "combo.shield_bash_stamina_cost", 0.0D, 100.0D, 100,
                ComboConfig.shieldBashStaminaCost, value -> ComboConfig.shieldBashStaminaCost = value,
                value -> String.format("%.0f", value));
        OptionInstance<Double> shieldBashStrength = doubleOption(
                "combo.shield_bash_strength", 0.0D, 3.0D, 60,
                ComboConfig.shieldBashStrength, value -> ComboConfig.shieldBashStrength = value,
                value -> String.format("%.2f", value));
        OptionInstance<Boolean> maceShockwave = booleanOption(
                "combo.mace_smash_shockwave_enabled", ComboConfig.maceSmashShockwaveEnabled, value -> ComboConfig.maceSmashShockwaveEnabled = value);

        //? if >=1.21 {
        this.list.addSmall(presetButton(0, 0), applyButton(0, 0));
        //? }

        OptionInstance<?>[] display = new OptionInstance[]{
                staminaHudEnabled, comboCounterEnabled,
                staminaHudOffsetX, staminaHudOffsetY,
                comboCounterOffsetX, comboCounterOffsetY,
                damagePopupAllHits, cameraShake,
                bloodParticlesEnabled, hitStopTicks
        };
        this.list.addSmall(display);

        OptionInstance<?>[] options = new OptionInstance[]{
                minAttackStrength,
                timeoutSlackTicks,
                finisherDamageMultiplier,
                finisherExtraKnockback,
                axeKnockbackMultiplier,
                maceKnockbackMultiplier,
                damagePopupEnabled,
                staggerDurationTicks,
                staggerSlownessAmplifier,
                staggerWeaknessAmplifier,
                staggerVisualEnabled,
                swordBleedDurationTicks,
                swordBleedAmplifier,
                realBleedEnabled,
                maceAoeRadius,
                maceAoeDamage,
                parryWindowTicks,
                parryKnockback,
                parryFinisherWindowTicks,
                shieldBlockDelayMultiplier,
                backstabDamageMultiplier,
                backstabConeDegrees,
                backstabVignetteEnabled,
                sneakVisibilityMultiplier,
                takedownRange,
                takedownDamageMultiplier,
                fullSneakModeEnabled,
                fullSneakOmniVisibilityMultiplier,
                staminaMax,
                staminaRegenPerTick,
                staminaRegenDelayTicks,
                staminaSprintDrainPerTick,
                staminaBlockDrainPerTick,
                staminaFullSneakDrainPerTick,
                staminaDodgeCost,
                staminaParrySpike,
                staminaFinisherSpike,
                staminaTakedownSpike,
                dodgeStrength,
                dodgeInvulnerabilityTicks,
                dodgeCooldownTicks,
                bleedCured,
                pvpBleed,
                armorWeight,
                staminaEffects,
                shieldBashEnabled,
                shieldBashCost,
                shieldBashStrength,
                maceShockwave
        };
        this.list.addSmall(options);
        //? if <1.21 {
        /*this.addWidget(this.list);
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(this.width / 2 - 100, this.height - 27, 200, 20).build());
        *///? }
    }

    //? if <1.21 {
    /*@Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        basicListRender(graphics, this.list, mouseX, mouseY, partialTick);
    }
    *///? }

    @Override
    public void onClose() {
        ComboConfig.saveConfigs();
        //? if >=26.2 {
        /*this.minecraft.gui.setScreen(this.lastScreen);
        *///? } else {
        this.minecraft.setScreen(this.lastScreen);
        //? }
    }

    private ComboConfig.Preset selectedPreset = ComboConfig.Preset.DEFAULT;

    private Component presetLabel() {
        return Component.translatable("combo.preset", Component.translatable("combo.preset." + selectedPreset.name().toLowerCase(java.util.Locale.ROOT)));
    }

    private net.minecraft.client.gui.components.Button presetButton(int x, int y) {
        return net.minecraft.client.gui.components.Button.builder(presetLabel(), button -> {
            ComboConfig.Preset[] all = ComboConfig.Preset.values();
            selectedPreset = all[(selectedPreset.ordinal() + 1) % all.length];
            button.setMessage(presetLabel());
        }).bounds(x, y, 150, 20).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.translatable("tooltip.combo.preset"))).build();
    }

    private net.minecraft.client.gui.components.Button applyButton(int x, int y) {
        return net.minecraft.client.gui.components.Button.builder(Component.translatable("combo.preset.apply"), button -> {
            ComboConfig.applyPreset(selectedPreset);
            ComboConfig.saveConfigs();
            ComboConfigScreen reopened = new ComboConfigScreen(this.lastScreen);
            reopened.selectedPreset = selectedPreset;
            //? if >=26.2 {
            /*this.minecraft.gui.setScreen(reopened);
            *///? } else {
            this.minecraft.setScreen(reopened);
            //? }
        }).bounds(x, y, 150, 20).build();
    }

    /** A slider over a few named steps (Off / Low / Normal). */
    private static OptionInstance<Integer> labeledOption(String key, int current, Consumer<Integer> setter, String... labels) {
        return new OptionInstance<>(
                key,
                OptionInstance.cachedConstantTooltip(Component.translatable("tooltip." + key)),
                (optionText, value) -> Component.translatable("options.generic_value", optionText,
                        Component.translatable(labels[Math.max(0, Math.min(labels.length - 1, value))])),
                new OptionInstance.IntRange(0, labels.length - 1),
                Math.max(0, Math.min(labels.length - 1, current)),
                setter::accept
        );
    }

    private static OptionInstance<Double> doubleOption(String key, double min, double max, int steps,
                                                         double current, Consumer<Double> setter,
                                                         java.util.function.Function<Double, String> format) {
        return new OptionInstance<>(
                key,
                OptionInstance.cachedConstantTooltip(Component.translatable("tooltip." + key)),
                (optionText, value) -> genericValue(optionText, format.apply(value)),
                new OptionInstance.IntRange(0, steps).xmap(
                        sliderValue -> min + (max - min) * sliderValue / steps,
                        value -> (int) Math.round((value - min) / (max - min) * steps)
                        //? if >=26.1 {
                        , true
                        //? }
                ),
                Codec.doubleRange(min, max),
                current,
                setter::accept
        );
    }

    private static OptionInstance<Integer> intOption(String key, int min, int max, int current, Consumer<Integer> setter) {
        return new OptionInstance<>(
                key,
                OptionInstance.cachedConstantTooltip(Component.translatable("tooltip." + key)),
                (optionText, value) -> genericValue(optionText, String.valueOf(value)),
                new OptionInstance.IntRange(min, max),
                current,
                setter::accept
        );
    }

    private static OptionInstance<Boolean> booleanOption(String key, boolean current, Consumer<Boolean> setter) {
        return OptionInstance.createBoolean(
                key,
                OptionInstance.cachedConstantTooltip(Component.translatable("tooltip." + key)),
                current,
                setter::accept
        );
    }

    private static Component genericValue(Component prefix, String value) {
        return Component.translatable("options.generic_value", prefix, Component.literal(value));
    }
}
