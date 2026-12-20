package me.Beheld.smpUtils.auction.gui;

import me.Beheld.smpUtils.auction.util.ShulkerSupport;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Read-only preview of a shulker box's contents, reached by right-clicking a listing. */
final class ShulkerPreviewGui extends AuctionGui {

    static final Component TITLE = Component.text("Shulker Contents", NamedTextColor.GOLD);

    private static final int SLOT_BACK = 31; // bottom-centre of a 36-slot inventory

    private final AuctionGuiManager manager;
    private final ItemStack shulker;
    private final AuctionGui back;

    ShulkerPreviewGui(AuctionGuiManager manager, ItemStack shulker, AuctionGui back) {
        this.manager = manager;
        this.shulker = shulker;
        this.back = back;
    }

    @Override
    Inventory render(Player player) {
        inventory = Bukkit.createInventory(this, 36, TITLE);
        ItemStack[] contents = ShulkerSupport.contents(shulker);
        if (contents != null) {
            for (int i = 0; i < Math.min(27, contents.length); i++) {
                if (contents[i] != null) {
                    inventory.setItem(i, contents[i].clone());
                }
            }
        }
        inventory.setItem(SLOT_BACK, Gui.item(Material.ARROW, "Back", NamedTextColor.WHITE,
                Gui.line("Return to the auction house", NamedTextColor.GRAY)));
        return inventory;
    }

    @Override
    void handleClick(Player player, InventoryClickEvent event) {
        if (event.getSlot() == SLOT_BACK) {
            manager.open(player, back);
        }
    }
}
