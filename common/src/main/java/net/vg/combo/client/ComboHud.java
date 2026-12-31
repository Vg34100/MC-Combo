package net.vg.combo.client;

//? if >=1.21 {
import net.minecraft.client.DeltaTracker;
//? }
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.vg.combo.combat.ComboCombat;
import net.vg.combo.config.ComboConfig;
import net.vg.combo.util.ComboIds;

/**
 * Shared HUD renderer. Matches both Fabric's {@code HudElement.extractRenderState} and
 * NeoForge's {@code GuiLayer.render} functional interface shape ({@code (GuiGraphicsExtractor, DeltaTracker) -> void}),
 * so both loaders wire this same method in directly with no per-loader drawing code.
 *
 * <p>Stamina is a row of ten icons drawn like vanilla's air bubbles (same 8 px spacing, right to left),
 * in the next free row above the hunger bar: above the mount's hearts when riding and above the air
 * bubbles when they show. It hides while stamina is full, and the last icon pops when it empties.
 * The combo counter is three pips above the hotbar. Sprites come from textures/gui/hud.png.
 */
public final class ComboHud {
    private static final Identifier HUD = ComboIds.id("textures/gui/hud.png");
    private static final int SHEET_W = 64;
    private static final int SHEET_H = 16;
    private static final int ICON = 9;
    private static final int U_STAMINA_FULL = 0;
    private static final int U_STAMINA_HALF = 9;
    private static final int U_STAMINA_EMPTY = 18;
    private static final int U_STAMINA_POP = 27;
    private static final int U_PIP_FULL = 36;
    private static final int U_PIP_FINISHER = 45;
    private static final int U_PIP_EMPTY = 54;

    private static final int PIP_GAP = 10;
    private static final int PIP_Y_OFFSET = 78;
    /** How long the row stays up after stamina refills, like vanilla's air row lingering. */
    private static final long LINGER_MILLIS = 1000L;
    private static final long POP_MILLIS = 250L;

    private static long fullSinceMillis = -1L;
    private static int lastFilledIcons = -1;
    private static int poppedIcon = -1;
    private static long poppedAtMillis;

    private ComboHud() {
    }

    public static void render(GuiGraphicsExtractor guiGraphics,
            //? if >=1.21 {
            DeltaTracker deltaTracker
            //? } else {
            /*float partialTick
            *///? }
    ) {
        ComboVignetteEffects.render(guiGraphics);
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null) {
            return;
        }
        if (ComboConfig.staminaHudEnabled && minecraft.gameMode != null && minecraft.gameMode.canHurtPlayer()) {
            renderStamina(guiGraphics, player);
        }
        if (ComboConfig.comboCounterEnabled) {
            renderComboCounter(guiGraphics);
        }
    }

    private static void renderStamina(GuiGraphicsExtractor graphics, Player player) {
        float max = ComboStaminaClient.max();
        float current = Math.max(0.0F, Math.min(max, ComboStaminaClient.current()));
        long now = System.currentTimeMillis();
        if (max <= 0.0F) {
            return;
        }
        if (current >= max - 0.01F) {
            if (fullSinceMillis < 0L) fullSinceMillis = now;
            if (now - fullSinceMillis > LINGER_MILLIS) {
                lastFilledIcons = -1;
                return;
            }
        } else {
            fullSinceMillis = -1L;
        }

        // Ten icons, two halves each, like hearts and hunger. Any stamina left shows at least half an icon.
        // Scaled to the full max, so stamina lost to low food or armour shows as empty icons.
        float full = Math.max(max, (float) ComboConfig.staminaMax);
        int halves = current <= 0.0F ? 0 : Math.max(1, (int) Math.ceil(current / full * 20.0F));
        int filledIcons = (halves + 1) / 2;
        if (lastFilledIcons >= 0 && filledIcons < lastFilledIcons) {
            poppedIcon = lastFilledIcons - 1;
            poppedAtMillis = now;
        }
        lastFilledIcons = filledIcons;

        int right = graphics.guiWidth() / 2 + 91 + ComboConfig.staminaHudOffsetX;
        int y = staminaRowY(graphics.guiHeight(), player) + ComboConfig.staminaHudOffsetY;
        for (int i = 0; i < 10; i++) {
            int x = right - i * 8 - ICON;
            int u;
            if (halves >= i * 2 + 2) {
                u = U_STAMINA_FULL;
            } else if (halves == i * 2 + 1) {
                u = U_STAMINA_HALF;
            } else if (i == poppedIcon && now - poppedAtMillis < POP_MILLIS) {
                u = U_STAMINA_POP;
            } else {
                u = U_STAMINA_EMPTY;
            }
            ComboHudDraw.sprite(graphics, HUD, x, y, u, 0, ICON, ICON, SHEET_W, SHEET_H);
        }
    }

    /** The first free row above vanilla's right-hand bars (hunger or mount hearts, then air). */
    static int staminaRowY(int screenHeight, Player player) {
        int base = screenHeight - 39;
        int vehicleRows = 0;
        if (player.getVehicle() instanceof LivingEntity vehicle && vehicle.showVehicleHealth()) {
            int hearts = Math.min(30, (int) (vehicle.getMaxHealth() + 0.5F) / 2);
            vehicleRows = (int) Math.ceil(hearts / 10.0D);
        }
        int y = base - 10 * Math.max(1, vehicleRows);
        boolean airShowing = player.isEyeInFluid(FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply();
        if (airShowing) {
            y -= 10;
        }
        return y;
    }

    private static void renderComboCounter(GuiGraphicsExtractor graphics) {
        int stage = ComboClientState.stage();
        if (stage <= 0) {
            return;
        }
        int length = ComboCombat.COMBO_LENGTH;
        int totalWidth = (length - 1) * PIP_GAP + ICON;
        int startX = graphics.guiWidth() / 2 - totalWidth / 2 + ComboConfig.comboCounterOffsetX;
        int y = graphics.guiHeight() - PIP_Y_OFFSET + ComboConfig.comboCounterOffsetY;
        boolean finisher = ComboClientState.finisher();
        for (int i = 0; i < length; i++) {
            int u = i < stage ? (finisher ? U_PIP_FINISHER : U_PIP_FULL) : U_PIP_EMPTY;
            ComboHudDraw.sprite(graphics, HUD, startX + i * PIP_GAP, y, u, 0, ICON, ICON, SHEET_W, SHEET_H);
        }
    }
}
