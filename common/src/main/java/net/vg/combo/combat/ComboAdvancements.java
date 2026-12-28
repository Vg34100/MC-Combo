package net.vg.combo.combat;

import net.minecraft.server.level.ServerPlayer;
import net.vg.combo.util.ComboIds;
//? if >=1.21 {
import net.minecraft.advancements.AdvancementHolder;
//? } else {
/*import net.minecraft.advancements.Advancement;
*///? }

/**
 * Combo's advancements (Adventure tab) all use the {@code minecraft:impossible} trigger and are
 * granted from the combat code the moment the move happens.
 */
public final class ComboAdvancements {
    public static final String RIPOSTE = "riposte";
    public static final String CLANG = "clang";
    public static final String NOT_TODAY = "not_today";
    public static final String BEHIND_YOU = "behind_you";
    public static final String RETURN_TO_SENDER = "return_to_sender";

    private ComboAdvancements() {}

    public static void award(ServerPlayer player, String name) {
        var server = ((net.minecraft.server.level.ServerLevel) player.level()).getServer();
        if (server == null) return;
        //? if >=1.21 {
        AdvancementHolder advancement = server.getAdvancements().get(ComboIds.id(name));
        //? } else {
        /*Advancement advancement = server.getAdvancements().getAdvancement(ComboIds.id(name));
        *///? }
        if (advancement != null) {
            player.getAdvancements().award(advancement, "done");
        }
    }

    /** Whether the player has this advancement (for playtest checks). */
    public static boolean has(ServerPlayer player, String name) {
        var server = ((net.minecraft.server.level.ServerLevel) player.level()).getServer();
        if (server == null) return false;
        //? if >=1.21 {
        AdvancementHolder advancement = server.getAdvancements().get(ComboIds.id(name));
        //? } else {
        /*Advancement advancement = server.getAdvancements().getAdvancement(ComboIds.id(name));
        *///? }
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }
}
