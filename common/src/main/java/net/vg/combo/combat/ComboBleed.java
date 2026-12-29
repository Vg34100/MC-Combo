package net.vg.combo.combat;

import dev.architectury.event.events.common.TickEvent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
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

        Bleed(LivingEntity target, int ticks, float damage) {
            this.target = target;
            this.ticksLeft = ticks;
            this.damage = damage;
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

    public static void apply(LivingEntity target, ServerLevel level, int durationTicks, int amplifier) {
        BLEEDS.removeIf(b -> b.target == target);
        BLEEDS.add(new Bleed(target, durationTicks, 1.0F + amplifier));
        // The cut itself: a spray of blood and a sharp prick.
        ComboFeel.play(level, target, SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, 0.9F, 0.7F);
        spray(level, target, 18, 0.15D);
    }

    public static boolean isBleeding(LivingEntity target) {
        for (Bleed b : BLEEDS) {
            if (b.target == target) return true;
        }
        return false;
    }

    private static void spray(ServerLevel level, LivingEntity target, int count, double speed) {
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
            if (b.ticksLeft % 4 == 0) {
                level.sendParticles(BLOOD, b.target.getX(), b.target.getY() + b.target.getBbHeight() * 0.5D, b.target.getZ(),
                        1, 0.2D, 0.25D, 0.2D, 0.0D);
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
            //? if >=26.1 {
            t.hurtServer(level, level.damageSources().generic(), b.damage);
            //? } else {
            /*t.hurt(level.damageSources().generic(), b.damage);
            *///? }
            //? if >=26.3 {
            /*t.damageCooldownTime = immunity;
            *///? } else {
            t.invulnerableTime = immunity;
            //? }
            ComboFeel.play(level, t, SoundEvents.SLIME_SQUISH_SMALL, 0.6F, 0.6F);
            ComboFeel.play(level, t, SoundEvents.HONEY_BLOCK_SLIDE, 0.4F, 1.4F);
            spray(level, t, 10, 0.05D);
        }
    }
}
