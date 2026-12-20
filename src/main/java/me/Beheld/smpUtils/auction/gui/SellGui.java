package me.Beheld.smpUtils.auction.gui;

import me.Beheld.smpUtils.auction.model.AuctionFilterCategory;
import me.Beheld.smpUtils.auction.model.PlayerPreference;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * Confirmation menu shown after {@code /ah sell <price>}: pick a listing duration and category, then
 * confirm. The item being sold has already been removed from the player's hand; if they close this
 * menu without confirming, {@link AuctionListener} hands it back.
 *
 * <p>Selection clicks rebuild this same inventory in place rather than reopening, so the close
 * handler never sees a spurious close while the player is still choosing.</p>
 */
final class SellGui extends AuctionGui {

    static final Component TITLE = Component.text("Sell Item", NamedTextColor.GOLD);

    private static final int[] DURATION_HOURS = {6, 12, 24, 48, 72, 168};
    private static final String[] DURATION_LABELS = {"6 Hours", "12 Hours", "1 Day", "2 Days", "3 Days", "1 Week"};
    private static final int DURATION_BASE = 19;
    private static final int CATEGORY_BASE = 28;
    private static final AuctionFilterCategory[] CATEGORIES = AuctionFilterCategory.values();
    private static final int SLOT_ITEM = 4;
    private static final int SLOT_SUMMARY = 13;
    private static final int SLOT_CONFIRM = 48;
    private static final int SLOT_CANCEL = 50;

    private final AuctionGuiManager manager;
    private final ItemStack item;
    private final double price;

    private int durationIndex = 3; // default 48h
    private AuctionFilterCategory category;
    private boolean resolved = false;

    SellGui(AuctionGuiManager manager, ItemStack item, double price, PlayerPreference preference) {
        this.manager = manager;
        this.item = item.clone();
        this.price = price;
        this.category = AuctionFilterCategory.categorize(item.getType());
        if (preference != null) {
            for (int i = 0; i < DURATION_HOURS.length; i++) {
                if (DURATION_HOURS[i] == preference.lastDurationHours()) {
                    durationIndex = i;
                    break;
                }
            }
            if (preference.lastCategory() != null) {
                category = preference.lastCategory();
            }
        }
    }

    @Override
    Inventory render(Player player) {
        inventory = Bukkit.createInventory(this, 54, TITLE);
        build();
        return inventory;
    }

    private void build() {
        inventory.clear();
        inventory.setItem(SLOT_ITEM, item.clone());
        inventory.setItem(SLOT_SUMMARY, Gui.item(Material.GOLD_INGOT,
                "Price: " + manager.service().formatPrice(price), NamedTextColor.GOLD,
                Gui.label("Duration: ", DURATION_LABELS[durationIndex]),
                Gui.label("Category: ", category.displayName())));

        for (int i = 0; i < DURATION_HOURS.length; i++) {
            boolean selected = i == durationIndex;
            inventory.setItem(DURATION_BASE + i, Gui.item(
                    selected ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE,
                    DURATION_LABELS[i], selected ? NamedTextColor.GREEN : NamedTextColor.WHITE,
                    Gui.line(selected ? "Selected" : "Click to select", selected ? NamedTextColor.GREEN : NamedTextColor.GRAY)));
        }

        for (int i = 0; i < CATEGORIES.length; i++) {
            AuctionFilterCategory cat = CATEGORIES[i];
            boolean selected = cat == category;
            inventory.setItem(CATEGORY_BASE + i, Gui.item(
                    selected ? Material.LIME_STAINED_GLASS_PANE : cat.icon(),
                    cat.displayName(), selected ? NamedTextColor.GREEN : NamedTextColor.WHITE,
                    Gui.line(selected ? "Selected" : "Click to select", selected ? NamedTextColor.GREEN : NamedTextColor.GRAY)));
        }

        inventory.setItem(SLOT_CONFIRM, Gui.item(Material.LIME_STAINED_GLASS_PANE, "Confirm Listing", NamedTextColor.GREEN,
                Gui.label("List for ", manager.service().formatPrice(price)),
                Gui.label("Duration: ", DURATION_LABELS[durationIndex])));
        inventory.setItem(SLOT_CANCEL, Gui.item(Material.RED_STAINED_GLASS_PANE, "Cancel", NamedTextColor.RED,
                Gui.line("Return the item and go back", NamedTextColor.GRAY)));
    }

    @Override
    void handleClick(Player player, InventoryClickEvent event) {
        int slot = event.getSlot();
        if (slot >= DURATION_BASE && slot < DURATION_BASE + DURATION_HOURS.length) {
            durationIndex = slot - DURATION_BASE;
            build();
            return;
        }
        if (slot >= CATEGORY_BASE && slot < CATEGORY_BASE + CATEGORIES.length) {
            category = CATEGORIES[slot - CATEGORY_BASE];
            build();
            return;
        }
        if (slot == SLOT_CONFIRM) {
            resolved = true;
            PlayerPreference pref = manager.service().store().preference(player.getUniqueId());
            pref.lastDurationHours(DURATION_HOURS[durationIndex]);
            pref.lastCategory(category);
            manager.service().store().savePreference(player.getUniqueId());

            var result = manager.service().createListing(player, item, price, DURATION_HOURS[durationIndex], category);
            player.sendMessage(result.message());
            if (result.success()) {
                manager.openYourItems(player);
            } else {
                manager.openBrowse(player);
            }
        } else if (slot == SLOT_CANCEL) {
            giveBack(player);
            manager.openBrowse(player);
        }
    }

    /**
     * Returns the pending item to the player if it hasn't already been resolved. Safe to call from
     * both the cancel button and the close handler — the {@code resolved} guard ensures the item is
     * handed back at most once.
     */
    void giveBack(Player player) {
        if (resolved) {
            return;
        }
        resolved = true;
        java.util.Map<Integer, ItemStack> leftover = player.getInventory().addItem(item.clone());
        leftover.values().forEach(extra -> player.getWorld().dropItemNaturally(player.getLocation(), extra));
    }
}
