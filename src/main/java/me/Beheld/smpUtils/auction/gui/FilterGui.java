package me.Beheld.smpUtils.auction.gui;

import me.Beheld.smpUtils.auction.model.AuctionBrowseRequest;
import me.Beheld.smpUtils.auction.model.AuctionFilterCategory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.HashMap;
import java.util.Map;

/** Category picker for the browser filter. Selecting a category returns to the browser. */
final class FilterGui extends AuctionGui {

    static final Component TITLE = Component.text("Filter by Category", NamedTextColor.GOLD);

    private static final int CATEGORY_BASE = 10;
    private static final int SLOT_BACK = 49;

    private final AuctionGuiManager manager;
    private final AuctionBrowseRequest request;
    private final Map<Integer, AuctionFilterCategory> slotToCategory = new HashMap<>();

    FilterGui(AuctionGuiManager manager, AuctionBrowseRequest request) {
        this.manager = manager;
        this.request = request;
    }

    @Override
    Inventory render(Player player) {
        inventory = Bukkit.createInventory(this, 54, TITLE);
        slotToCategory.clear();
        AuctionFilterCategory[] categories = AuctionFilterCategory.values();
        for (int i = 0; i < categories.length; i++) {
            AuctionFilterCategory cat = categories[i];
            boolean selected = cat == request.filterCategory();
            int slot = CATEGORY_BASE + i;
            inventory.setItem(slot, Gui.item(
                    selected ? Material.LIME_STAINED_GLASS_PANE : cat.icon(),
                    cat.displayName(), selected ? NamedTextColor.GREEN : NamedTextColor.WHITE,
                    Gui.line(selected ? "Currently selected" : "Click to filter", selected ? NamedTextColor.GREEN : NamedTextColor.GRAY)));
            slotToCategory.put(slot, cat);
        }
        inventory.setItem(SLOT_BACK, Gui.item(Material.ARROW, "Back", NamedTextColor.WHITE,
                Gui.line("Return to the auction house", NamedTextColor.GRAY)));
        return inventory;
    }

    @Override
    void handleClick(Player player, InventoryClickEvent event) {
        int slot = event.getSlot();
        if (slotToCategory.containsKey(slot)) {
            manager.setSession(player.getUniqueId(), request.withFilterCategory(slotToCategory.get(slot)));
            manager.openBrowse(player);
        } else if (slot == SLOT_BACK) {
            manager.openBrowse(player);
        }
    }
}
