package me.Beheld.smpUtils.auction.gui;

import me.Beheld.smpUtils.auction.model.AuctionListing;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** A small confirm/cancel step shown before a purchase completes (unless fast-buy is on). */
final class ConfirmPurchaseGui extends AuctionGui {

    static final Component TITLE = Component.text("Confirm Purchase", NamedTextColor.GOLD);

    private static final int SLOT_ITEM = 11;
    private static final int SLOT_CONFIRM = 15;
    private static final int SLOT_CANCEL = 22;

    private final AuctionGuiManager manager;
    private final AuctionListing listing;

    ConfirmPurchaseGui(AuctionGuiManager manager, AuctionListing listing) {
        this.manager = manager;
        this.listing = listing;
    }

    @Override
    Inventory render(Player player) {
        inventory = Bukkit.createInventory(this, 27, TITLE);

        ItemStack display = listing.item();
        ItemMeta meta = display.getItemMeta();
        List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();
        lore.add(Component.empty());
        lore.add(Gui.label("Price: ", manager.service().formatPrice(listing.price())));
        lore.add(Gui.label("Your balance: ", manager.economy().format(manager.economy().getBalance(player.getUniqueId()))));
        meta.lore(lore);
        display.setItemMeta(meta);
        inventory.setItem(SLOT_ITEM, display);

        inventory.setItem(SLOT_CONFIRM, Gui.item(Material.LIME_STAINED_GLASS_PANE, "Confirm Purchase", NamedTextColor.GREEN,
                Gui.label("Buy for ", manager.service().formatPrice(listing.price())),
                Gui.line("Click to buy", NamedTextColor.GRAY)));
        inventory.setItem(SLOT_CANCEL, Gui.item(Material.RED_STAINED_GLASS_PANE, "Cancel", NamedTextColor.RED,
                Gui.line("Back to the auction house", NamedTextColor.GRAY)));
        return inventory;
    }

    @Override
    void handleClick(Player player, InventoryClickEvent event) {
        int slot = event.getSlot();
        if (slot == SLOT_CONFIRM) {
            player.sendMessage(manager.service().purchase(player, listing.auctionId()).message());
            manager.refreshBrowse(player);
        } else if (slot == SLOT_CANCEL) {
            manager.refreshBrowse(player);
        }
    }
}
