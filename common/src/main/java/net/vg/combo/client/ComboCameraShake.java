package net.vg.combo.client;

import net.minecraft.client.Minecraft;

/**
 * Prototype: a short camera kick on a finisher or parry. Nudges the view a few degrees and back
 * over a few ticks; the offsets add up to zero, so aim ends where it was.
 */
public final class ComboCameraShake {
    private static final float[][] PATTERN = {{1.4F, -0.9F}, {-2.4F, 1.6F}, {1.6F, -1.1F}, {-0.6F, 0.4F}};
    private static int step = -1;
    private static float strength = 1.0F;

    private ComboCameraShake() {}

    public static void kick(float amount) {
        int setting = net.vg.combo.config.ComboConfig.cameraShake;
        if (setting <= 0) return;
        strength = amount * (setting == 1 ? 0.45F : 1.0F);
        step = 0;
    }

    public static void tick() {
        if (step < 0) return;
        var player = Minecraft.getInstance().player;
        if (player == null || step >= PATTERN.length) {
            step = -1;
            return;
        }
        player.setYRot(player.getYRot() + PATTERN[step][0] * strength);
        player.setXRot(player.getXRot() + PATTERN[step][1] * strength);
        step++;
    }
}
