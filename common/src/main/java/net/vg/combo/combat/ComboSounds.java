package net.vg.combo.combat;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.vg.combo.Combo;
import net.vg.combo.util.ComboIds;

/**
 * Combo's own sound events. Each one points at vanilla sounds in assets/combo/sounds.json (re-pitched
 * there), so subtitles read "Parry" or "Bleeding" instead of "Anvil lands", and resource packs can swap
 * them. A sound made of several vanilla sounds is one subtitled event plus silent ".layerN" events
 * played together.
 */
public final class ComboSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Combo.MOD_ID, Registries.SOUND_EVENT);

    public static final class ComboSound {
        private final List<RegistrySupplier<SoundEvent>> events = new ArrayList<>();
        private final String name;

        private ComboSound(String name, int extraLayers) {
            this.name = name;
            events.add(register(name));
            for (int i = 1; i <= extraLayers; i++) {
                events.add(register(name + ".layer" + i));
            }
        }

        public String name() {
            return name;
        }

        /** The subtitled base event. */
        public SoundEvent base() {
            return events.get(0).get();
        }
    }

    public static final ComboSound COMBO_SWING = sound("combat.combo_swing", 0);
    public static final ComboSound HEAVY_SWING = sound("combat.heavy_swing", 0);
    public static final ComboSound HIT_SWORD = sound("combat.hit.sword", 0);
    public static final ComboSound HIT_AXE = sound("combat.hit.axe", 1);
    public static final ComboSound HIT_MACE = sound("combat.hit.mace", 0);
    public static final ComboSound HIT_TRIDENT = sound("combat.hit.trident", 0);
    public static final ComboSound HIT_SPEAR = sound("combat.hit.spear", 0);
    public static final ComboSound HIT_PICKAXE = sound("combat.hit.pickaxe", 0);
    public static final ComboSound HIT_SHOVEL = sound("combat.hit.shovel", 0);
    public static final ComboSound HIT_HOE = sound("combat.hit.hoe", 0);
    public static final ComboSound HIT_FIST = sound("combat.hit.fist", 0);
    public static final ComboSound HIT_OTHER = sound("combat.hit.other", 0);
    public static final ComboSound FINISHER_READY = sound("combat.finisher_ready", 0);
    public static final ComboSound FINISHER = sound("combat.finisher", 1);
    public static final ComboSound FINISHER_SWORD = sound("combat.finisher.sword", 0);
    public static final ComboSound FINISHER_AXE = sound("combat.finisher.axe", 1);
    public static final ComboSound FINISHER_MACE = sound("combat.finisher.mace", 0);
    public static final ComboSound FINISHER_OTHER = sound("combat.finisher.other", 0);
    public static final ComboSound FINISHER_KILL = sound("combat.finisher_kill", 1);
    public static final ComboSound STAGGER = sound("combat.stagger", 0);
    public static final ComboSound BACKSTAB = sound("combat.backstab", 1);
    public static final ComboSound PARRY = sound("combat.parry", 1);
    public static final ComboSound PROJECTILE_PARRY = sound("combat.projectile_parry", 2);
    public static final ComboSound SHIELD_READY = sound("combat.shield_ready", 0);
    public static final ComboSound DODGE = sound("combat.dodge", 1);
    public static final ComboSound PERFECT_DODGE = sound("combat.perfect_dodge", 1);
    public static final ComboSound OUT_OF_BREATH = sound("combat.out_of_breath", 0);
    public static final ComboSound HEARTBEAT = sound("combat.heartbeat", 0);
    public static final ComboSound CATCH_BREATH = sound("combat.catch_breath", 0);
    public static final ComboSound BLEED_CUT = sound("combat.bleed_cut", 0);
    public static final ComboSound BLEED = sound("combat.bleed", 1);
    public static final ComboSound BLEED_STOP = sound("combat.bleed_stop", 0);
    public static final ComboSound FINISHER_FIRE = sound("combat.finisher.fire", 0);
    public static final ComboSound FINISHER_TRIDENT = sound("combat.finisher.trident", 1);
    public static final ComboSound FINISHER_TRIDENT_STORM = sound("combat.finisher.trident_storm", 0);
    public static final ComboSound FINISHER_SPEAR = sound("combat.finisher.spear", 0);
    public static final ComboSound FINISHER_PICKAXE = sound("combat.finisher.pickaxe", 1);
    public static final ComboSound FINISHER_SHOVEL = sound("combat.finisher.shovel", 1);
    public static final ComboSound FINISHER_HOE = sound("combat.finisher.hoe", 2);
    public static final ComboSound FINISHER_FIST = sound("combat.finisher.fist", 1);
    public static final ComboSound SHIELD_BASH = sound("combat.shield_bash", 2);
    public static final ComboSound MACE_SHOCKWAVE = sound("combat.mace_shockwave", 1);
    public static final ComboSound ARMOR_CLANK = sound("combat.armor_clank", 0);

    private ComboSounds() {}

    private static ComboSound sound(String name, int extraLayers) {
        return new ComboSound(name, extraLayers);
    }

    private static RegistrySupplier<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ComboIds.id(name)));
    }

    public static void register() {
        SOUNDS.register();
    }

    /** Plays every layer at the entity, heard by everyone nearby. Volume and pitch multiply the values in sounds.json. */
    public static void play(ServerLevel level, Entity at, ComboSound sound, float volume, float pitch) {
        for (RegistrySupplier<SoundEvent> event : sound.events) {
            level.playSound(null, at.getX(), at.getY(), at.getZ(), event.get(), SoundSource.PLAYERS, volume, pitch);
        }
    }

    /** Plays every layer only for this player (heartbeat, finisher-ready chime). */
    public static void playTo(ServerPlayer player, ComboSound sound, float volume, float pitch) {
        for (RegistrySupplier<SoundEvent> event : sound.events) {
            player.connection.send(new ClientboundSoundPacket(Holder.direct(event.get()), SoundSource.PLAYERS,
                    player.getX(), player.getEyeY(), player.getZ(), volume, pitch, player.getRandom().nextLong()));
        }
    }
}
