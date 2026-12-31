package net.vg.combo.combat;

import dev.architectury.event.events.common.TickEvent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.vg.combo.config.ComboConfig;
//? if <26.1 {
/*import org.joml.Vector3f;
*///? }

/**
 * Sword finisher bleed: a short damage-over-time with dark red drops and a wet squelch on every
 * pulse. Pulses don't leave the target in hurt-immunity, so they never eat the player's next hit.
 */
public final class ComboBleed {
    public static final int PULSE_TICKS = 15;

    private static final class Bleed {
        final LivingEntity target;
        int ticksLeft;
        final float damage;
        final net.minecraft.server.level.ServerPlayer attacker;

        Bleed(LivingEntity target, int ticks, float damage, net.minecraft.server.level.ServerPlayer attacker) {
            this.target = target;
            this.ticksLeft = ticks;
            this.damage = damage;
            this.attacker = attacker;
        }
    }

    private static final List<Bleed> BLEEDS = new ArrayList<>();

    //? if >=26.1 {
    private static final DustParticleOptions BLOOD = new DustParticleOptions(0x8A0303, 1.3F);
    //? } else {
    /*private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.54F, 0.01F, 0.01F), 1.3F);
    *///? }

    private ComboBleed() {}

    public static void init() {
        TickEvent.SERVER_POST.register(server -> tick());
    }

    public static void apply(LivingEntity target, ServerLevel level, int durationTicks, int amplifier,
                             net.minecraft.server.level.ServerPlayer attacker) {
        BLEEDS.removeIf(b -> b.target == target);
        BLEEDS.add(new Bleed(target, durationTicks, 1.0F + amplifier, attacker));
        // The cut itself: a spray of blood and a sharp prick.
        ComboSounds.play(level, target, ComboSounds.BLEED_CUT, 1.0F, 1.0F);
        spray(level, target, 18, 0.15D);
    }

    public static boolean isBleeding(LivingEntity target) {
        return remainingTicks(target) > 0;
    }

    /** Ticks of bleeding left on this target, 0 if it is not bleeding. */
    public static int remainingTicks(LivingEntity target) {
        for (Bleed b : BLEEDS) {
            if (b.target == target) return b.ticksLeft;
        }
        return 0;
    }

    /** Honey or milk: the bleed stops, the way honey cures poison. */
    public static void cure(LivingEntity target) {
        if (!ComboConfig.bleedCuredByHoneyAndMilk || !BLEEDS.removeIf(b -> b.target == target)) return;
        if (target.level() instanceof ServerLevel level) {
            ComboSounds.play(level, target, ComboSounds.BLEED_STOP, 1.0F, 1.0F);
        }
    }

    private static void spray(ServerLevel level, LivingEntity target, int count, double speed) {
        if (!ComboConfig.bloodParticlesEnabled) return;
        if (target instanceof net.minecraft.world.entity.player.Player) {
            // Low and tight around the legs, so a bleeding player's own view stays clear. No chunks.
            level.sendParticles(BLOOD, target.getX(), target.getY() + 0.35D, target.getZ(), Math.max(1, count / 2), 0.15D, 0.12D, 0.15D, speed * 0.5D);
            return;
        }
        double y = target.getY() + target.getBbHeight() * 0.6D;
        level.sendParticles(BLOOD, target.getX(), y, target.getZ(), count, 0.25D, 0.3D, 0.25D, speed);
        level.sendParticles(ComboFeel.block(Blocks.REDSTONE_BLOCK.defaultBlockState()), target.getX(), y, target.getZ(),
                count / 2, 0.2D, 0.25D, 0.2D, 0.1D);
    }

    private static void tick() {
        List<Bleed> pulse = new ArrayList<>();
        for (int i = 0; i < BLEEDS.size(); i++) {
            Bleed b = BLEEDS.get(i);
            if (!b.target.isAlive() || b.target.isRemoved() || b.ticksLeft <= 0) {
                BLEEDS.remove(i--);
                continue;
            }
            b.ticksLeft--;
            ServerLevel level = (ServerLevel) b.target.level();
            // Between pulses: a slow drip.
            if (b.ticksLeft % 4 == 0 && ComboConfig.bloodParticlesEnabled) {
                boolean player = b.target instanceof net.minecraft.world.entity.player.Player;
                level.sendParticles(BLOOD, b.target.getX(), b.target.getY() + (player ? 0.35D : b.target.getBbHeight() * 0.5D), b.target.getZ(),
                        1, player ? 0.15D : 0.2D, player ? 0.12D : 0.25D, player ? 0.15D : 0.2D, 0.0D);
            }
            if (b.ticksLeft % PULSE_TICKS == 0) {
                pulse.add(b);
            }
        }
        for (Bleed b : pulse) {
            LivingEntity t = b.target;
            ServerLevel level = (ServerLevel) t.level();
            // 26.3 moved hurt immunity to damageCooldownTime (invulnerableTime is something else there).
            //? if >=26.3 {
            /*int immunity = t.damageCooldownTime;
            t.damageCooldownTime = 0;
            *///? } else {
            int immunity = t.invulnerableTime;
            t.invulnerableTime = 0;
            //? }
            float healthBefore = t.getHealth();
            //? if >=26.1 {
            t.hurtServer(level, level.damageSources().generic(), b.damage);
            //? } else {
            /*t.hurt(level.damageSources().generic(), b.damage);
            *///? }
            float dealt = healthBefore - t.getHealth();
            if (dealt > 0.0F && b.attacker != null && !b.attacker.isRemoved()) {
                net.vg.combo.network.ComboNetworking.sendToPlayer(b.attacker, new net.vg.combo.network.ComboDamagePopupPayload(
                        t.getId(), dealt, net.vg.combo.network.ComboDamagePopupPayload.BLEED, t.isDeadOrDying()));
            }
            //? if >=26.3 {
            /*t.damageCooldownTime = immunity;
            *///? } else {
            t.invulnerableTime = immunity;
            //? }
            ComboSounds.play(level, t, ComboSounds.BLEED, 1.0F, 1.0F);
            spray(level, t, 10, 0.05D);
        }
    }
}
