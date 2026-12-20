package me.Beheld.smpUtils.auction.model;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Coarse item categories used by both the seller (to tag a listing) and the browser filter.
 *
 * <p>Matching is a best-effort heuristic over {@link Material} names so it works across versions
 * without hardcoding every item. {@link #ALL} matches everything and is the default.</p>
 */
public enum AuctionFilterCategory {
    ALL("All Items", Material.CHEST),
    BLOCKS("Blocks", Material.GRASS_BLOCK),
    TOOLS("Tools", Material.IRON_PICKAXE),
    COMBAT("Combat", Material.IRON_SWORD),
    FOOD("Food", Material.COOKED_BEEF),
    POTIONS("Potions", Material.POTION),
    BOOKS("Books", Material.ENCHANTED_BOOK),
    INGREDIENTS("Ingredients", Material.IRON_INGOT),
    UTILITIES("Utilities", Material.ENDER_PEARL);

    private final String displayName;
    private final Material icon;

    AuctionFilterCategory(String displayName, Material icon) {
        this.displayName = displayName;
        this.icon = icon;
    }

    public String displayName() {
        return displayName;
    }

    public Material icon() {
        return icon;
    }

    /** The next category in the cycle, wrapping back to the first. */
    public AuctionFilterCategory next() {
        AuctionFilterCategory[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public boolean matches(ItemStack item) {
        if (this == ALL) return true;
        if (item == null) return false;
        return categorize(item.getType()) == this;
    }

    /** Picks the single best-fit category for a material. */
    public static AuctionFilterCategory categorize(Material material) {
        String name = material.name();
        if (material.isEdible()) return FOOD;
        if (name.contains("POTION") || material == Material.DRAGON_BREATH || name.endsWith("_ARROW")) return POTIONS;
        if (name.endsWith("_SWORD")
                || name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE") || name.endsWith("_LEGGINGS")
                || name.endsWith("_BOOTS") || material == Material.BOW || material == Material.CROSSBOW
                || material == Material.SHIELD || material == Material.TRIDENT || material == Material.MACE
                || material == Material.TOTEM_OF_UNDYING || material == Material.ARROW) {
            return COMBAT;
        }
        if (name.endsWith("_PICKAXE") || name.endsWith("_SHOVEL") || name.endsWith("_HOE")
                || material == Material.SHEARS || material == Material.FLINT_AND_STEEL
                || material == Material.FISHING_ROD || name.endsWith("_AXE")) {
            return TOOLS;
        }
        if (material == Material.ENCHANTED_BOOK || material == Material.BOOK
                || material == Material.WRITABLE_BOOK || material == Material.WRITTEN_BOOK) {
            return BOOKS;
        }
        if (material == Material.ENDER_PEARL || material == Material.ENDER_EYE
                || material == Material.ELYTRA || material == Material.COMPASS
                || material == Material.CLOCK || material == Material.SHULKER_BOX
                || name.endsWith("_SHULKER_BOX") || material == Material.BUNDLE) {
            return UTILITIES;
        }
        if (material.isBlock()) return BLOCKS;
        return INGREDIENTS;
    }
}
