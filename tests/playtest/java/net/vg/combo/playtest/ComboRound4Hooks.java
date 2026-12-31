package net.vg.combo.playtest;

import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.vg.combo.combat.ComboBleed;
import net.vg.combo.combat.ComboBody;
import net.vg.combo.config.ComboConfig;
import net.vg.playtest.Playtest;

/** Round-four test helpers: setup (config, starting bleed) and state checks. The player acts with real input. */
public final class ComboRound4Hooks {
    private ComboRound4Hooks() {}

    private static ServerPlayer serverPlayer(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        return server == null || mc.player == null ? null : server.getPlayerList().getPlayer(mc.player.getUUID());
    }

    /** client ...#cfg KEY VALUE : sets a display/config field for the test. playtest-allow: setup: test configuration */
    public static void cfg(Minecraft mc, String args) {
        String[] a = args.trim().split("\\s+");
        try {
            var field = ComboConfig.class.getField(a[0]);
            Class<?> t = field.getType();
            if (t == boolean.class) field.setBoolean(null, Boolean.parseBoolean(a[1]));
            else if (t == int.class) field.setInt(null, Integer.parseInt(a[1]));
            else if (t == double.class) field.setDouble(null, Double.parseDouble(a[1]));
            Playtest.note("CFG " + a[0] + "=" + field.get(null));
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException(e);
        }
    }

    /** expect ...#cfgis KEY VALUE : a config field has this value (checks a preset was applied). */
    public static boolean cfgis(Minecraft mc, String args) {
        String[] a = args.trim().split("\\s+");
        try {
            Object v = ComboConfig.class.getField(a[0]).get(null);
            Playtest.note("CFGIS " + a[0] + "=" + v);
            return String.valueOf(v).equals(a[1]) || (v instanceof Double d && Math.abs(d - Double.parseDouble(a[1])) < 1e-6);
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException(e);
        }
    }

    /** client ...#subtitles : turns subtitles on so screenshots show them. playtest-allow: setup: video option */
    public static void subtitles(Minecraft mc, String args) {
        mc.options.showSubtitles().set(true);
    }

    /** client ...#openConfig : opens Combo's settings screen (ModMenu / mod list stand-in). playtest-allow: setup: opens the screen under test */
    public static void openConfig(Minecraft mc, String args) {
        Playtest.setScreen(mc, new net.vg.combo.client.ComboConfigScreen(null));
    }

    /** server ...#bleedme TICKS : the player starts bleeding (as if hit by a sword finisher). playtest-allow: setup: starting state */
    public static void bleedme(ServerPlayer player, String args) {
        ComboBleed.apply(player, (ServerLevel) player.level(), Integer.parseInt(args.trim()), 0, null);
        Playtest.note("BLEEDME " + ComboBleed.remainingTicks(player));
    }

    /** expect ...#bleeding yes|no : whether the player is bleeding. */
    public static boolean bleeding(Minecraft mc, String args) {
        ServerPlayer sp = serverPlayer(mc);
        boolean b = sp != null && ComboBleed.isBleeding(sp);
        Playtest.note("BLEEDING " + b);
        return b == args.trim().equals("yes");
    }

    /** server ...#body : logs armour weight, dodge ticks, regen multiplier and max stamina. */
    public static void body(ServerPlayer player, String args) {
        Playtest.note("BODY armor=" + player.getArmorValue() + " heaviness=" + String.format(java.util.Locale.ROOT, "%.2f", ComboBody.heaviness(player))
                + " dodgeTicks=" + ComboBody.dodgeTicks(player) + " regen=" + String.format(java.util.Locale.ROOT, "%.2f", ComboBody.regenMultiplier(player))
                + " max=" + ComboBody.maxStamina(player));
    }

    /** expect ...#dodgeTicks N : the player's dodge immunity after armour weight. */
    public static boolean dodgeTicks(Minecraft mc, String args) {
        ServerPlayer sp = serverPlayer(mc);
        int t = sp == null ? -1 : ComboBody.dodgeTicks(sp);
        Playtest.note("DODGETICKS " + t);
        return t == Integer.parseInt(args.trim());
    }

    /** expect ...#maxStamina MAX : the player's max stamina after food. */
    public static boolean maxStamina(Minecraft mc, String args) {
        ServerPlayer sp = serverPlayer(mc);
        float m = sp == null ? -1 : ComboBody.maxStamina(sp);
        Playtest.note("MAXSTAMINA " + m);
        return Math.abs(m - Float.parseFloat(args.trim())) < 0.01F;
    }

    /** server ...#food N : sets the food level. playtest-allow: setup: starting hunger */
    public static void food(ServerPlayer player, String args) {
        player.getFoodData().setFoodLevel(Integer.parseInt(args.trim()));
    }

    /** expect ...#swell TYPE : the nearest creeper is not swelling (a bash defused it). */
    public static boolean calm(Minecraft mc, String args) {
        ServerPlayer sp = serverPlayer(mc);
        if (sp == null) return false;
        for (Mob m : sp.level().getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(8))) {
            if (m instanceof net.minecraft.world.entity.monster.Creeper c) {
                Playtest.note("SWELLDIR " + c.getSwellDir());
                return c.getSwellDir() <= 0;
            }
        }
        return false;
    }

    /** server ...#ignite : the nearest creeper starts swelling. playtest-allow: setup: the enemy's attack */
    public static void ignite(ServerPlayer player, String args) {
        for (Mob m : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(8))) {
            if (m instanceof net.minecraft.world.entity.monster.Creeper c) {
                c.setSwellDir(1);
                Playtest.note("IGNITE");
            }
        }
    }

    /** expect ...#popped TYPE DY : some mob of TYPE other than the nearest is DY or more above the ground (shockwave pop). */
    public static boolean airborne(Minecraft mc, String args) {
        String[] a = args.trim().split("\\s+");
        ServerPlayer sp = serverPlayer(mc);
        if (sp == null) return false;
        int n = 0;
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(10),
                e -> e != sp && e.getType().toString().contains(a[0]))) {
            if (!e.onGround() && e.getDeltaMovement().y > -0.5D) n++;
        }
        Playtest.note("AIRBORNE " + a[0] + " " + n);
        return n >= Integer.parseInt(a[1]);
    }

    /** client ...#stage x : logs the client combo stage, ticks left and whether the last hit was a finisher. */
    public static void stage(Minecraft mc, String args) {
        Playtest.note("STAGE " + net.vg.combo.client.ComboClientState.stage() + " left=" + net.vg.combo.client.ComboClientState.remainingTicks()
                + " finisher=" + net.vg.combo.client.ComboClientState.finisher()
                + " fall=" + (mc.player == null ? 0 : mc.player.fallDistance) + " ground=" + (mc.player != null && mc.player.onGround()));
    }
}
