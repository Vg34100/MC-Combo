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
        //#if <26.3
        mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        //#endif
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
            //#if <26.3
            shooter.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            //#endif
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
                //if (m.damageCooldownTime > 9) return false;
                //#else
                if (m.invulnerableTime > 9) return false;
                //#endif
            }
        }
        return true;
    }

    // ---- round three: version-neutral setup and checks (one scenario runs on 1.20.1 .. 26.3) ----

    private static final java.util.Map<java.util.UUID, Vec3> SPAWNS = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile float markedHp = -1.0F;

    /**
     * server ...#spawn TYPE X Y Z HP [ai] [yaw=F] [main=ID] [off=ID] [head=ID] [chest=ID] : a test mob
     * (no AI unless "ai", can't walk, no knockback resistance), the same on every version.
     * playtest-allow: setup: the enemy
     */
    public static void spawn(ServerPlayer player, String args) {
        String[] a = args.trim().split("\\s+");
        ServerLevel level = (ServerLevel) player.level();
        String id = a[0].contains(":") ? a[0] : "minecraft:" + a[0];
        net.minecraft.world.entity.EntityType<?> type = null;
        for (var t : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
            if (String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(t)).equals(id)) type = t;
        }
        if (type == null) throw new IllegalArgumentException("no entity " + id);
        //#if >=26.1
        var entity = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        //#else
        //var entity = type.create(level);
        //#endif
        if (!(entity instanceof Mob mob)) throw new IllegalArgumentException(id + " is not a mob");
        double x = Double.parseDouble(a[1]), y = Double.parseDouble(a[2]), z = Double.parseDouble(a[3]);
        float hp = Float.parseFloat(a[4]);
        float yaw = 180.0F;
        boolean ai = false;
        for (int i = 5; i < a.length; i++) {
            String opt = a[i];
            if (opt.equals("ai")) { ai = true; continue; }
            int eq = opt.indexOf('=');
            if (eq < 0) continue;
            String key = opt.substring(0, eq), value = opt.substring(eq + 1);
            if (key.equals("yaw")) { yaw = Float.parseFloat(value); continue; }
            net.minecraft.world.entity.EquipmentSlot slot = switch (key) {
                case "main" -> net.minecraft.world.entity.EquipmentSlot.MAINHAND;
                case "off" -> net.minecraft.world.entity.EquipmentSlot.OFFHAND;
                case "head" -> net.minecraft.world.entity.EquipmentSlot.HEAD;
                case "chest" -> net.minecraft.world.entity.EquipmentSlot.CHEST;
                default -> throw new IllegalArgumentException("unknown option " + opt);
            };
            mob.setItemSlot(slot, new net.minecraft.world.item.ItemStack(item(value)));
        }
        mob.setPos(x, y, z);
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setNoAi(!ai);
        mob.setPersistenceRequired();
        var maxHealth = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (maxHealth != null) maxHealth.setBaseValue(hp);
        var kbRes = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        if (kbRes != null) kbRes.setBaseValue(0.0D);
        var speed = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(0.0D);
        mob.setHealth(hp);
        level.addFreshEntity(mob);
        SPAWNS.put(mob.getUUID(), new Vec3(x, y, z));
        Playtest.note("SPAWN " + mob.getType() + " at " + x + " " + y + " " + z + " hp=" + mob.getHealth() + " ai=" + ai);
    }

    private static net.minecraft.world.item.Item item(String name) {
        String id = name.contains(":") ? name : "minecraft:" + name;
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item)).equals(id)) return item;
        }
        throw new IllegalArgumentException("no item " + id);
    }

    /** server ...#anger : the nearest Warden targets the player (its sonic boom is then fully vanilla). playtest-allow: setup: the enemy's target, odds: skips the boom cooldown */
    public static void anger(ServerPlayer player, String args) {
        Mob mob = nearest(player, "warden", 24);
        if (!(mob instanceof net.minecraft.world.entity.monster.warden.Warden warden)) { Playtest.note("ANGER no warden"); return; }
        warden.increaseAngerAt(player, 150, false);
        warden.setAttackTarget(player);
        // setAttackTarget puts the boom on a 200-tick cooldown, longer than the anger lasts without
        // anything to hear; skip that wait so the Warden's own sonic boom starts now.
        warden.getBrain().eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.SONIC_BOOM_COOLDOWN);
        Playtest.note("ANGER warden targets " + player.getName().getString());
    }

    private static ServerPlayer serverPlayer(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        if (mc.player == null || server == null) return null;
        return server.getPlayerList().getPlayer(mc.player.getUUID());
    }

    private static java.util.List<Mob> mobs(ServerPlayer sp, String type) {
        return sp.level().getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(24),
                m -> m.getType().toString().contains(type));
    }

    /** waitfor N ...#boomSoon TICKS : true when the nearest Warden's charged sonic boom fires within TICKS. */
    public static boolean boomSoon(Minecraft mc, String args) {
        ServerPlayer sp = serverPlayer(mc);
        if (sp == null) return false;
        for (Mob m : mobs(sp, "warden")) {
            var brain = m.getBrain();
            var delay = net.minecraft.world.entity.ai.memory.MemoryModuleType.SONIC_BOOM_SOUND_DELAY;
            if (brain.hasMemoryValue(delay) && brain.getTimeUntilExpiry(delay) <= Long.parseLong(args.trim())) {
                Playtest.note("BOOM due in " + brain.getTimeUntilExpiry(delay) + " ticks");
                return true;
            }
        }
        return false;
    }

    /** waitfor N ...#blocking x : true once the server sees the player's shield up. */
    public static boolean blocking(Minecraft mc, String args) {
        ServerPlayer sp = serverPlayer(mc);
        return sp != null && sp.isBlocking();
    }

    /** expect ...#advLoaded x : all five Combo advancements were loaded by the server. */
    public static boolean advLoaded(Minecraft mc, String args) {
        var server = mc.getSingleplayerServer();
        if (server == null) return false;
        StringBuilder sb = new StringBuilder("ADVLOADED");
        boolean all = true;
        for (String name : new String[]{ComboAdvancements.RIPOSTE, ComboAdvancements.CLANG, ComboAdvancements.NOT_TODAY,
                ComboAdvancements.BEHIND_YOU, ComboAdvancements.RETURN_TO_SENDER}) {
            //#if >=1.21
            boolean ok = server.getAdvancements().get(net.vg.combo.util.ComboIds.id(name)) != null;
            //#else
            //boolean ok = server.getAdvancements().getAdvancement(net.vg.combo.util.ComboIds.id(name)) != null;
            //#endif
            sb.append(' ').append(name).append('=').append(ok);
            all &= ok;
        }
        Playtest.note(sb.toString());
        return all;
    }

    /** expect ...#has NAME : the player has that Combo advancement. */
    public static boolean has(Minecraft mc, String args) {
        ServerPlayer sp = serverPlayer(mc);
        boolean ok = sp != null && ComboAdvancements.has(sp, args.trim());
        Playtest.note("HAS " + args.trim() + "=" + ok);
        return ok;
    }

    /** expect ...#hurt TYPE MAXHP COUNT : at least COUNT mobs of TYPE are below MAXHP. */
    public static boolean hurt(Minecraft mc, String args) {
        String[] a = args.trim().split("\\s+");
        ServerPlayer sp = serverPlayer(mc);
        if (sp == null) return false;
        StringBuilder sb = new StringBuilder("HURT " + a[0] + ":");
        int n = 0;
        for (Mob m : mobs(sp, a[0])) {
            sb.append(' ').append(String.format(java.util.Locale.ROOT, "%.1f", m.getHealth()));
            if (m.getHealth() < Float.parseFloat(a[1]) - 0.01F) n++;
        }
        Playtest.note(sb.toString());
        return n >= Integer.parseInt(a[2]);
    }

    /** expect ...#fire TYPE TICKS : the nearest mob of TYPE burns for at least TICKS more. */
    public static boolean fire(Minecraft mc, String args) {
        String[] a = args.trim().split("\\s+");
        ServerPlayer sp = serverPlayer(mc);
        if (sp == null) return false;
        int best = 0;
        for (Mob m : mobs(sp, a[0])) best = Math.max(best, m.getRemainingFireTicks());
        Playtest.note("FIRE " + a[0] + " " + best);
        return best >= Integer.parseInt(a[1]);
    }

    /** waitfor N ...#rose TYPE DY : some spawned mob of TYPE is at least DY above where it was spawned. */
    public static boolean rose(Minecraft mc, String args) {
        String[] a = args.trim().split("\\s+");
        ServerPlayer sp = serverPlayer(mc);
        if (sp == null) return false;
        for (Mob m : mobs(sp, a[0])) {
            Vec3 from = SPAWNS.get(m.getUUID());
            if (from != null && m.getY() - from.y >= Double.parseDouble(a[1])) {
                Playtest.note("ROSE " + m.getType() + " +" + String.format(java.util.Locale.ROOT, "%.2f", m.getY() - from.y));
                return true;
            }
        }
        return false;
    }

    /** expect ...#pushed TYPE DIST : some spawned mob of TYPE ended at least DIST blocks (flat) from its spawn. */
    public static boolean pushed(Minecraft mc, String args) {
        String[] a = args.trim().split("\\s+");
        ServerPlayer sp = serverPlayer(mc);
        if (sp == null) return false;
        double best = 0;
        for (Mob m : mobs(sp, a[0])) {
            Vec3 from = SPAWNS.get(m.getUUID());
            if (from == null) continue;
            double dx = m.getX() - from.x, dz = m.getZ() - from.z;
            best = Math.max(best, Math.sqrt(dx * dx + dz * dz));
        }
        Playtest.note("PUSHED " + a[0] + " " + String.format(java.util.Locale.ROOT, "%.2f", best));
        return best >= Double.parseDouble(a[1]);
    }

    /** server ...#markhp TYPE : remembers the nearest mob's health (for the bleed check). */
    public static void markhp(ServerPlayer player, String args) {
        Mob mob = nearest(player, args.trim(), 16);
        markedHp = mob == null ? -1.0F : mob.getHealth();
        Playtest.note("MARKHP " + markedHp);
    }

    /** expect ...#bled TYPE : the nearest mob of TYPE lost health since markhp (bleed pulses). */
    public static boolean bled(Minecraft mc, String args) {
        ServerPlayer sp = serverPlayer(mc);
        if (sp == null) return false;
        Mob mob = nearest(sp, args.trim(), 16);
        float now = mob == null ? -1.0F : mob.getHealth();
        Playtest.note("BLED " + markedHp + " -> " + now);
        return mob != null && now < markedHp - 0.5F;
    }

    private static volatile double maxRise;
    private static volatile int riseCalls;

    /** waitfor N ...#watchRise TYPE TICKS [keep] : follows how high spawned mobs of TYPE get; true after TICKS calls. */
    public static boolean watchRise(Minecraft mc, String args) {
        String[] a = args.trim().split("\\s+");
        ServerPlayer sp = serverPlayer(mc);
        if (sp == null) return false;
        if (riseCalls == 0 && !(a.length > 2 && a[2].equals("keep"))) maxRise = 0;
        for (Mob m : mobs(sp, a[0])) {
            Vec3 from = SPAWNS.get(m.getUUID());
            if (from != null) maxRise = Math.max(maxRise, m.getY() - from.y);
        }
        if (++riseCalls >= Integer.parseInt(a[1])) { riseCalls = 0; return true; }
        return false;
    }

    /** expect ...#roseAtLeast DY : the last watchRise saw a mob get at least DY above its spawn. */
    public static boolean roseAtLeast(Minecraft mc, String args) {
        Playtest.note("MAXRISE " + String.format(java.util.Locale.ROOT, "%.2f", maxRise));
        return maxRise >= Double.parseDouble(args.trim());
    }

    /** server ...#wstate : logs the nearest Warden's brain state (debug for the sonic boom test). */
    public static void wstate(ServerPlayer player, String args) {
        Mob mob = nearest(player, "warden", 24);
        if (!(mob instanceof net.minecraft.world.entity.monster.warden.Warden w)) { Playtest.note("WSTATE no warden"); return; }
        var b = w.getBrain();
        var M = net.minecraft.world.entity.ai.memory.MemoryModuleType.class;
        Playtest.note("WSTATE noai=" + w.isNoAi() + " anger=" + w.getAngerLevel() + " active=" + b.getActiveNonCoreActivity()
                + " target=" + b.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET).map(e -> e.getType().toString()).orElse("none")
                + " boomCd=" + b.hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.SONIC_BOOM_COOLDOWN)
                + " delay=" + b.hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.SONIC_BOOM_SOUND_DELAY)
                + " roar=" + b.hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.ROAR_TARGET)
                + " pose=" + w.getPose() + " dist=" + String.format(java.util.Locale.ROOT, "%.1f", w.distanceTo(player))
                + " player=" + player.gameMode.getGameModeForPlayer() + " inv=" + player.isInvulnerable()
                + " canTarget=" + w.canTargetEntity(player) + " dodging=" + net.vg.combo.combat.ComboDodge.isDodging(player)
                + " delayTtl=" + (b.hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.SONIC_BOOM_SOUND_DELAY) ? b.getTimeUntilExpiry(net.minecraft.world.entity.ai.memory.MemoryModuleType.SONIC_BOOM_SOUND_DELAY) : -1));
    }

    /** server ...#iframes TYPE : logs the nearest mob's hurt immunity and health, and the player's swing charge. */
    public static void iframes(ServerPlayer player, String args) {
        Mob mob = nearest(player, args.trim(), 8);
        if (mob == null) { Playtest.note("IFRAMES none"); return; }
        //#if >=26.3
        //int inv = mob.damageCooldownTime;
        //#else
        int inv = mob.invulnerableTime;
        //#endif
        Playtest.note("IFRAMES t=" + player.level().getGameTime() + " inv=" + inv + " hp=" + mob.getHealth()
                + " s=" + player.getAttackStrengthScale(0.5F));
    }
}
