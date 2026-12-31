package net.vg.combo.client;

//? if >=26.1 {
import net.minecraft.client.renderer.RenderPipelines;
//? } else {
/*import com.mojang.blaze3d.systems.RenderSystem;
*///? }
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** The two texture draws the HUD needs, written once per rendering generation. */
final class ComboHudDraw {
    private ComboHudDraw() {}

    /** One w x h cell of a texture sheet, drawn 1:1. */
    static void sprite(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int u, int v, int w, int h,
                       int textureWidth, int textureHeight) {
        //? if >=26.1 {
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, (float) u, (float) v, w, h, textureWidth, textureHeight);
        //? } else {
        /*RenderSystem.enableBlend();
        graphics.blit(texture, x, y, (float) u, (float) v, w, h, textureWidth, textureHeight);
        *///? }
    }

    /** A whole texture stretched over the screen, tinted and faded by an ARGB colour (vanilla's overlay draw). */
    static void overlay(GuiGraphicsExtractor graphics, Identifier texture, int width, int height, int textureSize, int argb) {
        //? if >=26.1 {
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0F, 0.0F, width, height,
                textureSize, textureSize, textureSize, textureSize, argb);
        //? } else {
        /*RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(((argb >> 16) & 0xFF) / 255.0F, ((argb >> 8) & 0xFF) / 255.0F,
                (argb & 0xFF) / 255.0F, ((argb >>> 24) & 0xFF) / 255.0F);
        graphics.blit(texture, 0, 0, width, height, 0.0F, 0.0F, textureSize, textureSize, textureSize, textureSize);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        *///? }
    }
}
