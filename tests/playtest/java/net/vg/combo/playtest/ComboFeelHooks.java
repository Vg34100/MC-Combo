package net.vg.combo.playtest;

import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.vg.combo.combat.ComboAdvancements;
import net.vg.combo.combat.ComboStamina;
import net.vg.playtest.Playtest;

/** Feel-prototype test helpers. They only set up the other side of a fight and check results. */
public final class ComboFeelHooks {
    private ComboFeelHooks() {}

    private static Mob nearest(ServerPlayer player, String type, double range) {
        ServerLevel level = (ServerLevel) player.level();
        return level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(range),
                        m -> type.isEmpty() || m.getType().toString().contains(type)).stream()
                .min(Comparator.comparingDouble(m -> m.distanceToSqr(player))).orElse(null);
    }

    /** server ...#strike : the nearest mob swings at the player right now (for a timed parry). playtest-allow: setup: the enemy's swing */
    public static void strike(ServerPlayer player, String args) {
        ServerLevel level = (ServerLevel) player.level();
        Mob mob = nearest(player, args == null ? "" : args.trim(), 5);
        if (mob == null) { Playtest.note("STRIKE no mob"); return; }
        mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        //#if >=26.1
        boolean hit = mob.doHurtTarget(level, player);
        //#else
        //boolean hit = mob.doHurtTarget(player);
        //#endif
        Playtest.note("STRIKE " + mob.getType() + " hit=" + hit + " blocking=" + player.isBlocking());
    }

    /**
     * server ...#aim SHOOTER SPEED : the projectile nearest the shooter mob becomes that mob's shot and
     * flies straight at the player's chest. playtest-allow: setup: the enemy's shot
     */
    public static void aim(ServerPlayer player, String args) {
        String[] a = args.trim().split(" ");
        Mob shooter = nearest(player, a[0], 24);
        double speed = a.length > 1 ? Double.parseDouble(a[1]) : 1.6D;
        ServerLevel level = (ServerLevel) player.level();
        Projectile p = level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(24)).stream()
                .min(Comparator.comparingDouble(e -> shooter == null ? e.distanceToSqr(player) : e.distanceToSqr(shooter)))
                .orElse(null);
        if (p == null) { Playtest.note("AIM no projectile"); return; }
        if (shooter != null) {
            p.setOwner(shooter);
            shooter.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        }
        Vec3 dir = player.position().add(0, 1.2, 0).subtract(p.position()).normalize();
        p.setDeltaMovement(dir.scale(speed));
        Playtest.note("AIM " + p.getType() + " from " + (shooter == null ? "none" : shooter.getType()) + " v=" + p.getDeltaMovement());
    }

    /**
     * server ...#sonic : the nearest Warden's sonic boom lands on the player now (the same damage
     * source the Warden's own attack uses). playtest-allow: setup: the enemy's attack
     */
    public static void sonic(ServerPlayer player, String args) {
        ServerLevel level = (ServerLevel) player.level();
        Mob warden = nearest(player, "warden", 20);
        if (warden == null) { Playtest.note("SONIC no warden"); return; }
        Vec3 from = warden.position().add(0, 1.6, 0);
        Vec3 to = player.position().add(0, 1.0, 0);
        Vec3 step = to.subtract(from);
        int n = (int) Math.ceil(step.length());
        for (int i = 1; i <= n; i++) {
            Vec3 at = from.add(step.scale(i / (double) n));
            level.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, warden.getX(), warden.getY(), warden.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 3.0F, 1.0F);
        float before = player.getHealth();
        //#if >=26.1
        player.hurtServer(level, level.damageSources().sonicBoom(warden), 10.0F);
        //#else
        //player.hurt(level.damageSources().sonicBoom(warden), 10.0F);
        //#endif
        Playtest.note("SONIC hp " + before + " -> " + player.getHealth());
    }

    /** server ...#tire AMOUNT : spends stamina (to hear the low-stamina heartbeat). playtest-allow: setup: starting stamina */
    public static void tire(ServerPlayer player, String args) {
        ComboStamina.drainSpike(player, Float.parseFloat(args.trim()));
        Playtest.note("TIRE " + args);
    }

    /** server ...#adv : logs which Combo advancements the player has. */
    public static void adv(ServerPlayer player, String args) {
        StringBuilder sb = new StringBuilder("ADV");
        for (String name : new String[]{ComboAdvancements.RIPOSTE, ComboAdvancements.CLANG, ComboAdvancements.NOT_TODAY,
                ComboAdvancements.BEHIND_YOU, ComboAdvancements.RETURN_TO_SENDER}) {
            sb.append(' ').append(name).append('=').append(ComboAdvancements.has(player, name));
        }
        Playtest.note(sb.toString());
    }

    /** server ...#hp TYPE : logs the nearest mob's health and fire (to check bleed / fire aspect). */
    public static void hp(ServerPlayer player, String args) {
        Mob mob = nearest(player, args == null ? "" : args.trim(), 16);
        if (mob == null) { Playtest.note("HP none"); return; }
        Playtest.note("HP " + mob.getType() + " " + mob.getHealth() + " fire=" + mob.getRemainingFireTicks());
    }

    /** server ...#strength : logs the server-side swing charge and game time. */
    public static void strength(ServerPlayer player, String args) {
        Playtest.note("STRENGTH t=" + player.level().getGameTime() + " s=" + player.getAttackStrengthScale(0.5F)
                + " delay=" + player.getCurrentItemAttackStrengthDelay());
    }

    /** waitfor N ...#charged x : true once the player's swing is fully recharged. */
    public static boolean charged(Minecraft mc, String args) {
        // The server's own charge decides whether a hit counts; in film mode it can lag the client.
        var server = mc.getSingleplayerServer();
        if (mc.player == null || server == null) return false;
        ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
        if (sp == null || sp.getAttackStrengthScale(0.5F) < 1.0F || mc.player.getAttackStrengthScale(0.0F) < 1.0F) return false;
        if (args != null && args.contains("iframes")) {
            // Fast weapons: also wait until the target can be hurt again (vanilla hurt immunity).
            for (Mob m : sp.level().getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(6))) {
                //#if >=26.3
                //if (m.getInvulnerableTime() > 9) return false;
                //#else
                if (m.invulnerableTime > 9) return false;
                //#endif
            }
        }
        return true;
    }
}
