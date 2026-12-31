package net.vg.combo.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.vg.combo.config.ComboConfig;
import net.vg.combo.util.ComboIds;

/**
 * Sneaking darkens the screen edges with vanilla's own vignette shape (textures/misc/vignette.png,
 * turned into an alpha mask), fading in and out the way the powder snow and pumpkin overlays are
 * drawn. A successful backstab flashes the same vignette red for a moment.
 */
public final class ComboVignetteEffects {
    private static final Identifier VIGNETTE = ComboIds.id("textures/misc/stealth_vignette.png");
    private static final int TEXTURE_SIZE = 256;
    private static final float SNEAK_MAX_ALPHA = 0.8F;
    private static final float FADE_PER_SECOND = 4.0F;

    private static final long FLASH_DURATION_MILLIS = 450L;
    private static final float FLASH_MAX_ALPHA = 0.75F;
    private static final int FLASH_RGB = 0xA01010;

    private static long flashTriggeredAtMillis = -1L;
    private static float sneakAmount;
    private static long lastFrameMillis = -1L;

    private ComboVignetteEffects() {
    }

    public static void trigger() {
        flashTriggeredAtMillis = System.currentTimeMillis();
    }

    public static void render(GuiGraphicsExtractor guiGraphics) {
        long now = System.currentTimeMillis();
        float dt = lastFrameMillis < 0L ? 0.0F : Math.min(0.25F, (now - lastFrameMillis) / 1000.0F);
        lastFrameMillis = now;
        if (!ComboConfig.backstabVignetteEnabled) {
            sneakAmount = 0.0F;
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        boolean sneaking = minecraft.player != null && minecraft.player.isCrouching();
        sneakAmount = sneaking ? Math.min(1.0F, sneakAmount + dt * FADE_PER_SECOND) : Math.max(0.0F, sneakAmount - dt * FADE_PER_SECOND);
        int width = guiGraphics.guiWidth();
        int height = guiGraphics.guiHeight();

        if (sneakAmount > 0.0F) {
            int alpha = Math.round(255.0F * SNEAK_MAX_ALPHA * sneakAmount);
            ComboHudDraw.overlay(guiGraphics, VIGNETTE, width, height, TEXTURE_SIZE, alpha << 24);
        }

        if (flashTriggeredAtMillis < 0L) {
            return;
        }
        long elapsed = now - flashTriggeredAtMillis;
        if (elapsed >= FLASH_DURATION_MILLIS) {
            flashTriggeredAtMillis = -1L;
            return;
        }
        float fade = 1.0F - (float) elapsed / FLASH_DURATION_MILLIS;
        int alpha = Math.max(0, Math.min(255, Math.round(255.0F * FLASH_MAX_ALPHA * fade)));
        ComboHudDraw.overlay(guiGraphics, VIGNETTE, width, height, TEXTURE_SIZE, (alpha << 24) | FLASH_RGB);
    }
}
