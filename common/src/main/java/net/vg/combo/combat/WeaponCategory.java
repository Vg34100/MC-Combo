package net.vg.combo.combat;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
//? if >=1.21 {
import net.minecraft.world.item.MaceItem;
//? }

/**
 * Broad weapon grouping used to vary finisher feedback. Resolved from vanilla's own item tags
 * plus the shared {@code c:} convention tags ({@code #c:tools/trident}, {@code #c:tools/spear},
 * {@code #c:tools/mace}, ...), so modded weapons that use those tags sort themselves.
 */
public enum WeaponCategory {
    SWORD,
    AXE,
    MACE,
    TRIDENT,
    /** Only reachable on versions that have spears (26.x), or through a modded {@code #c:tools/spear}. */
    SPEAR,
    PICKAXE,
    SHOVEL,
    HOE,
    FIST,
    OTHER;

    private static final TagKey<Item> C_TRIDENT = common("tools/trident");
    private static final TagKey<Item> C_SPEAR = common("tools/spear");
    private static final TagKey<Item> C_MACE = common("tools/mace");
    private static final TagKey<Item> C_MELEE = common("tools/melee_weapon");

    private static TagKey<Item> common(String path) {
        //? if >=1.21 {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", path));
        //? } else {
        /*return TagKey.create(Registries.ITEM, new Identifier("c", path));
        *///? }
    }

    public static WeaponCategory resolve(ItemStack weapon) {
        if (weapon.isEmpty()) {
            return FIST;
        }
        //? if >=1.21 {
        if (weapon.getItem() instanceof MaceItem) {
            return MACE;
        }
        //? }
        if (weapon.is(C_MACE)) {
            return MACE;
        }
        if (weapon.is(Items.TRIDENT) || weapon.is(C_TRIDENT)) {
            return TRIDENT;
        }
        //? if >=26.1 {
        if (weapon.is(ItemTags.SPEARS)) {
            return SPEAR;
        }
        //? }
        if (weapon.is(C_SPEAR)) {
            return SPEAR;
        }
        if (weapon.is(ItemTags.AXES)) {
            return AXE;
        }
        if (weapon.is(ItemTags.SWORDS) || weapon.is(C_MELEE)) {
            return SWORD;
        }
        if (weapon.is(ItemTags.PICKAXES)) {
            return PICKAXE;
        }
        if (weapon.is(ItemTags.SHOVELS)) {
            return SHOVEL;
        }
        if (weapon.is(ItemTags.HOES)) {
            return HOE;
        }
        return OTHER;
    }

    /** Heavy, slow weapons get a deeper whoosh on every combo hit. */
    public boolean heavy() {
        return this == AXE || this == MACE || this == TRIDENT || this == SPEAR || this == PICKAXE;
    }
}
