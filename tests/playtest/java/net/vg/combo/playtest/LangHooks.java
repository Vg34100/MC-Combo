package net.vg.combo.playtest;

import net.minecraft.client.Minecraft;
import net.vg.playtest.Playtest;

/** Language switching for translation screenshots (test only). */
public final class LangHooks {
    private LangHooks() {}

    private static java.util.concurrent.CompletableFuture<?> reload;

    /** client ...#set CODE : select a game language and reload resources, like the language screen does. */
    public static void set(Minecraft mc, String args) { // playtest-allow: setup: pick the game language for translation screenshots
        String code = args.trim();
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        reload = mc.reloadResourcePacks();
        Playtest.note("language -> " + code);
    }

    /** expect ...#ready CODE : true once CODE is selected and the resource reload finished (no getOverlay() on 26.3). */
    public static boolean ready(Minecraft mc, String args) {
        return reload != null && reload.isDone() && args.trim().equals(mc.getLanguageManager().getSelected());
    }
}
