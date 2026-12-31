package net.vg.combo.client;

import net.minecraft.client.Minecraft;
//? if >=26.1 {
import net.minecraft.gizmos.Gizmos;
//? }
import net.minecraft.world.entity.Entity;
import net.vg.combo.config.ComboConfig;
import net.vg.combo.network.ComboDamagePopupPayload;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Queues damage numbers received over the network and spawns them as world-space gizmo text
 * the next time a gizmo-collection frame runs. {@code Gizmos.*} calls are only valid inside an
 * active gizmo collector (set up by the frame that invokes {@link #drainAndSpawn()}), so the
 * network receiver can't call them directly.
 */
public final class ComboDamagePopups {
    // Vanilla chat colours, so the numbers read like the game's own text.
    private static final int WHITE = 0xFFFFFFFF;        // normal hit
    private static final int YELLOW = 0xFFFFFF55;       // finisher
    private static final int DARK_RED = 0xFFAA0000;     // bleed
    private static final int GOLD = 0xFFFFAA00;         // fire
    private static final int LIGHT_PURPLE = 0xFFFF55FF; // backstab
    private static final int GRAY = 0xFFAAAAAA;         // sweep / reap / skewer / mace splash
    private static final float NORMAL_SCALE = 0.5F;
    private static final float FINISHER_SCALE = 0.7F;
    private static final int PERSIST_MILLIS = 700;
    private static final int MAX_STACK_LINES = 4;

    private static final Deque<Pending> QUEUE = new ArrayDeque<>();
    // Expiry timestamps of popups still visible per entity, so a flurry of hits stacks
    // vertically instead of every number landing in the exact same spot.
    private static final Map<Integer, List<Long>> ACTIVE_BY_ENTITY = new HashMap<>();

    private ComboDamagePopups() {
    }

    public static void enqueue(int entityId, float damage, int kind, boolean killed) {
        boolean important = kind == ComboDamagePopupPayload.FINISHER || kind == ComboDamagePopupPayload.BACKSTAB || killed;
        if (!important && !ComboConfig.damagePopupAllHits) {
            return;
        }
        int color = switch (kind) {
            case ComboDamagePopupPayload.FINISHER -> YELLOW;
            case ComboDamagePopupPayload.BLEED -> DARK_RED;
            case ComboDamagePopupPayload.FIRE -> GOLD;
            case ComboDamagePopupPayload.BACKSTAB -> LIGHT_PURPLE;
            case ComboDamagePopupPayload.SPLASH -> GRAY;
            default -> WHITE;
        };
        String number = damage >= 10.0F || damage == Math.floor(damage)
                ? String.valueOf(Math.round(damage)) : String.format(java.util.Locale.ROOT, "%.1f", damage);
        String text = killed ? "\u2620 " + number : number;
        float scale = kind == ComboDamagePopupPayload.FINISHER || killed ? FINISHER_SCALE : NORMAL_SCALE;
        QUEUE.add(new Pending(entityId, text, color, scale));
    }

    public static void drainAndSpawn() {
        if (QUEUE.isEmpty()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            QUEUE.clear();
            return;
        }

        long now = System.currentTimeMillis();
        Pending pending;
        while ((pending = QUEUE.poll()) != null) {
            Entity entity = minecraft.level.getEntity(pending.entityId());
            if (entity == null) {
                continue;
            }

            List<Long> active = ACTIVE_BY_ENTITY.computeIfAbsent(pending.entityId(), id -> new ArrayList<>());
            active.removeIf(expiry -> expiry <= now);
            int line = Math.min(active.size(), MAX_STACK_LINES);
            active.add(now + PERSIST_MILLIS);

            //? if >=26.1 {
            Gizmos.billboardTextOverMob(entity, line, pending.text(), pending.color(), pending.scale())
                    .persistForMillis(PERSIST_MILLIS)
                    .fadeOut();
            //? } else {
            /*ComboWorldText.addPopup(entity, line, pending.text(), pending.color(), pending.scale(), PERSIST_MILLIS);
            *///? }
        }
    }

    private record Pending(int entityId, String text, int color, float scale) {
    }
}
