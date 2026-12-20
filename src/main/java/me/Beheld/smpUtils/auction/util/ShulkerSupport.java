package me.Beheld.smpUtils.auction.util;

import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

/** Helpers for detecting and reading the contents of a shulker-box item. */
public final class ShulkerSupport {

    private ShulkerSupport() {
    }

    public static boolean isShulkerBox(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        return item.getType().name().endsWith("SHULKER_BOX")
                && item.getItemMeta() instanceof BlockStateMeta meta
                && meta.getBlockState() instanceof ShulkerBox;
    }

    /** Returns the stored contents, or null if the item is not a shulker box. */
    public static ItemStack[] contents(ItemStack item) {
        if (!isShulkerBox(item)) {
            return null;
        }
        BlockStateMeta meta = (BlockStateMeta) item.getItemMeta();
        ShulkerBox box = (ShulkerBox) meta.getBlockState();
        return box.getInventory().getContents();
    }
}
