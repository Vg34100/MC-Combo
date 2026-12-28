package net.vg.combo.combat;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
//? if >=1.21 {
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;
//? } else {
/*import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
*///? }

/**
 * Per-weapon finisher flavour and enchantment payoffs, layered on top of the shared finisher in
 * {@link ComboCombat#applyFinisherFeedback}.
 */
public final class ComboFinishers {
    private ComboFinishers() {}

    //? if >=1.21 {
    public static int enchantLevel(ItemStack stack, ResourceKey<Enchantment> key) {
        for (var entry : stack.getEnchantments().entrySet()) {
            if (entry.getKey().is(key)) return entry.getIntValue();
        }
        return 0;
    }
    //? } else {
    /*public static int enchantLevel(ItemStack stack, Enchantment enchantment) {
        return EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
    }
    *///? }

    /** Trident finishers hit harder when the wielder stands in water or rain. */
    public static boolean tridentEmpowered(ServerPlayer player) {
        return player.isInWaterOrRain();
    }

    /**
     * Extra damage factor for the finisher hit itself (applied before the hit lands): a wet trident
     * (more with Impaling), and a pickaxe cracking armour (scales with the target's armour).
     */
    public static float damageBonus(ServerPlayer player, Entity target, WeaponCategory category) {
        if (category == WeaponCategory.TRIDENT && tridentEmpowered(player)) {
            return 1.5F + 0.1F * enchantLevel(player.getMainHandItem(), Enchantments.IMPALING);
        }
        if (category == WeaponCategory.PICKAXE && target instanceof LivingEntity living) {
            return 1.0F + Math.min(20, living.getArmorValue()) * 0.025F;
        }
        return 1.0F;
    }

    /** Knockback factor from the weapon type and the Knockback enchantment. */
    public static double knockbackFactor(ServerPlayer player, WeaponCategory category) {
        int kb = enchantLevel(player.getMainHandItem(), Enchantments.KNOCKBACK);
        double factor = 1.0D + 0.6D * kb;
        if (category == WeaponCategory.TRIDENT && tridentEmpowered(player)) factor *= 1.4D;
        if (category == WeaponCategory.HOE) factor *= 0.6D;
        return factor;
    }

    /** Upward pop added to the finisher knockback (shovel scoop, bare-hand uppercut). */
    public static double lift(WeaponCategory category) {
        return switch (category) {
            case SHOVEL -> 0.55D;
            case FIST -> 0.4D;
            default -> 0.0D;
        };
    }

    /** Everything a finisher does beyond the shared hit: weapon flavour and enchantment payoffs. */
    public static void apply(ServerPlayer player, Entity target, ServerLevel level, WeaponCategory category) {
        ItemStack weapon = player.getMainHandItem();
        switch (category) {
            case TRIDENT -> trident(player, target, level);
            case SPEAR -> spear(player, target, level);
            case PICKAXE -> pickaxe(target, level);
            case SHOVEL -> shovel(target, level);
            case HOE -> hoe(player, target, level);
            case FIST -> fist(target, level);
            default -> { }
        }

        int knockback = enchantLevel(weapon, Enchantments.KNOCKBACK);
        if (knockback > 0) {
            ComboFeel.play(level, target, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.5F);
            ComboFeel.burst(level, ParticleTypes.POOF, target, 0.5D, 6 + 4 * knockback, 0.3D, 0.08D);
        }

        int fire = enchantLevel(weapon, Enchantments.FIRE_ASPECT);
        if (fire > 0 && target instanceof LivingEntity) {
            // Vanilla Fire Aspect burns 4s per level; a finisher doubles it.
            int ticks = 20 * 8 * fire;
            target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(), ticks));
            ComboFeel.play(level, target, SoundEvents.FIRECHARGE_USE, 0.8F, 0.8F);
            ComboFeel.burst(level, ParticleTypes.FLAME, target, 0.5D, 20, 0.3D, 0.06D);
        }

        int sweep = enchantLevel(weapon, Enchantments.SWEEPING_EDGE);
        if (sweep > 0 && category == WeaponCategory.SWORD) {
            sweep(player, target, level, sweep);
        }
    }

    private static float attackDamage(ServerPlayer player) {
        return (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    private static void hurtExtra(ServerPlayer player, LivingEntity victim, float damage) {
        ServerLevel level = (ServerLevel) victim.level();
        //? if >=26.1 {
        victim.hurtServer(level, player.damageSources().playerAttack(player), damage);
        //? } else {
        /*victim.hurt(player.damageSources().playerAttack(player), damage);
        *///? }
    }

    /** Sweeping Edge: the sword finisher's slash carries on into everything around the target. */
    private static void sweep(ServerPlayer player, Entity target, ServerLevel level, int sweepLevel) {
        float damage = 1.0F + attackDamage(player) * (sweepLevel / (sweepLevel + 1.0F));
        AABB area = target.getBoundingBox().inflate(2.5D, 0.5D, 2.5D);
        ComboFeel.play(level, target, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.6F);
        for (LivingEntity nearby : level.getEntities(EntityTypeTest.forClass(LivingEntity.class), area,
                e -> e != target && e != player && e.isAlive() && !e.isAlliedTo(player))) {
            hurtExtra(player, nearby, damage);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, nearby.getX(), nearby.getY() + nearby.getBbHeight() * 0.5D,
                    nearby.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    /** Trident: a short lunge in behind the thrust, a riptide roar, and a splash when it's wet. */
    private static void trident(ServerPlayer player, Entity target, ServerLevel level) {
        Vec3 toward = target.position().subtract(player.position());
        Vec3 flat = new Vec3(toward.x, 0.0D, toward.z);
        if (flat.lengthSqr() > 1.0E-4) {
            flat = flat.normalize();
            player.push(flat.x * 0.55D, 0.05D, flat.z * 0.55D);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
        ComboFeel.play(level, player, SoundEvents.TRIDENT_RIPTIDE_1, 0.7F, 1.3F);
        ComboFeel.play(level, target, SoundEvents.TRIDENT_HIT, 1.0F, 0.8F);
        if (tridentEmpowered(player)) {
            ComboFeel.play(level, target, SoundEvents.TRIDENT_THUNDER, 0.35F, 1.6F);
            ComboFeel.burst(level, ParticleTypes.SPLASH, target, 0.6D, 40, 0.4D, 0.3D);
            ComboFeel.burst(level, ParticleTypes.BUBBLE_POP, target, 0.6D, 20, 0.4D, 0.1D);
            ComboFeel.burst(level, ParticleTypes.ELECTRIC_SPARK, target, 0.6D, 12, 0.3D, 0.3D);
        } else {
            ComboFeel.burst(level, ParticleTypes.SPLASH, target, 0.6D, 12, 0.3D, 0.2D);
        }
    }

    /** Spear: skewers through, also hitting whatever stands right behind the target. */
    private static void spear(ServerPlayer player, Entity target, ServerLevel level) {
        //? if >=26.1 {
        ComboFeel.play(level, player, SoundEvents.SPEAR_ATTACK, 1.0F, 0.8F);
        //? } else {
        /*ComboFeel.play(level, player, SoundEvents.TRIDENT_THROW, 1.0F, 0.8F);
        *///? }
        Vec3 dir = target.position().subtract(player.position());
        dir = new Vec3(dir.x, 0.0D, dir.z);
        if (dir.lengthSqr() < 1.0E-4) return;
        dir = dir.normalize();
        Vec3 from = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        for (int i = 1; i <= 6; i++) {
            Vec3 p = from.add(dir.scale(i * 0.5D));
            level.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 2, 0.05D, 0.05D, 0.05D, 0.02D);
        }
        AABB line = new AABB(from, from.add(dir.scale(3.0D))).inflate(0.6D);
        float damage = attackDamage(player) * 0.6F;
        for (LivingEntity behind : level.getEntities(EntityTypeTest.forClass(LivingEntity.class), line,
                e -> e != target && e != player && e.isAlive() && !e.isAlliedTo(player))) {
            hurtExtra(player, behind, damage);
            ComboFeel.burst(level, ParticleTypes.CRIT, behind, 0.5D, 10, 0.2D, 0.2D);
        }
    }

    /** Pickaxe: cracks armour, with stone chips and a hard clank. */
    private static void pickaxe(Entity target, ServerLevel level) {
        ComboFeel.play(level, target, SoundEvents.STONE_BREAK, 1.0F, 0.7F);
        ComboFeel.play(level, target, SoundEvents.ANVIL_LAND, 0.25F, 1.4F);
        ComboFeel.burst(level, ComboFeel.block(Blocks.STONE.defaultBlockState()), target, 0.6D, 24, 0.3D, 0.15D);
        if (target instanceof LivingEntity living && living.getArmorValue() > 0) {
            ComboFeel.burst(level, ComboFeel.block(Blocks.IRON_BLOCK.defaultBlockState()), target, 0.7D, 16, 0.3D, 0.15D);
        }
    }

    /** Shovel: scoops the target up off its feet in a cloud of dirt. */
    private static void shovel(Entity target, ServerLevel level) {
        ComboFeel.play(level, target, SoundEvents.SHOVEL_FLATTEN, 1.0F, 0.7F);
        ComboFeel.play(level, target, SoundEvents.GRAVEL_BREAK, 1.0F, 0.8F);
        level.sendParticles(ComboFeel.block(Blocks.DIRT.defaultBlockState()), target.getX(), target.getY() + 0.2D, target.getZ(),
                30, 0.4D, 0.2D, 0.4D, 0.2D);
    }

    /** Hoe: a scythe reap that cuts everything in a wide arc in front of you. */
    private static void hoe(ServerPlayer player, Entity target, ServerLevel level) {
        ComboFeel.play(level, player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.5F);
        ComboFeel.play(level, player, SoundEvents.HOE_TILL, 1.0F, 0.6F);
        ComboFeel.play(level, target, SoundEvents.CROP_BREAK, 1.0F, 0.7F);
        Vec3 look = player.getLookAngle();
        Vec3 flatLook = new Vec3(look.x, 0.0D, look.z).normalize();
        for (int i = -3; i <= 3; i++) {
            Vec3 d = flatLook.yRot((float) Math.toRadians(i * 20.0D)).scale(2.0D);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, player.getX() + d.x, player.getY() + 1.0D, player.getZ() + d.z,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        float damage = attackDamage(player) * 0.7F;
        AABB area = player.getBoundingBox().inflate(3.0D, 0.5D, 3.0D);
        for (LivingEntity nearby : level.getEntities(EntityTypeTest.forClass(LivingEntity.class), area,
                e -> e != target && e != player && e.isAlive() && !e.isAlliedTo(player))) {
            Vec3 to = nearby.position().subtract(player.position());
            Vec3 flatTo = new Vec3(to.x, 0.0D, to.z);
            if (flatTo.lengthSqr() < 1.0E-4 || flatTo.normalize().dot(flatLook) < 0.5D) continue;
            hurtExtra(player, nearby, damage);
            ComboFeel.burst(level, ComboFeel.block(Blocks.WHEAT.defaultBlockState()), nearby, 0.5D, 10, 0.2D, 0.1D);
        }
    }

    /** Bare hand: an uppercut that pops the target up. */
    private static void fist(Entity target, ServerLevel level) {
        ComboFeel.play(level, target, SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 0.5F);
        ComboFeel.play(level, target, SoundEvents.GENERIC_BIG_FALL, 0.6F, 1.4F);
        ComboFeel.burst(level, ParticleTypes.POOF, target, 0.3D, 10, 0.25D, 0.05D);
    }
}
