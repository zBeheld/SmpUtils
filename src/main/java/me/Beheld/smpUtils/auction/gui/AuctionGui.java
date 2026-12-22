package me.Beheld.smpUtils.auction.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * Base for every auction menu. Each menu is its own {@link InventoryHolder}, so the
 * {@link AuctionListener} can identify auction inventories by holder type - completely separate from
 * the OP-gated admin GUI, which keys off window titles. That keeps the player-facing auction house
 * usable by non-ops without ever touching the admin menu's permission checks.
 */
abstract class AuctionGui implements InventoryHolder {

    protected Inventory inventory;

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /** Builds (or rebuilds) and returns this menu's inventory for the given viewer. */
    abstract Inventory render(Player player);

    /** Handles a click already cancelled and confirmed to be within the top inventory. */
    abstract void handleClick(Player player, InventoryClickEvent event);
}
