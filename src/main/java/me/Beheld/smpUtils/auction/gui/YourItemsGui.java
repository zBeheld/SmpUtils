package me.Beheld.smpUtils.auction.gui;

import me.Beheld.smpUtils.auction.model.AuctionListing;
import me.Beheld.smpUtils.auction.model.AuctionStatus;
import me.Beheld.smpUtils.auction.model.PlayerPreference;
import me.Beheld.smpUtils.auction.util.TimeUtil;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * "Your Items" menu: a paginated view of the player's own listings. Active listings can be
 * cancelled (item returned); sold listings are acknowledged; expired/cancelled listings return the
 * unsold item. Also hosts the fast-buy / fast-sell preference toggles.
 */
final class YourItemsGui extends AuctionGui {

    static final Component TITLE = Component.text("Your Auctions", NamedTextColor.GOLD);

    private static final int PAGE_SIZE = 45;
    private static final int SLOT_PREV = 45;
    private static final int SLOT_FASTBUY = 47;
    private static final int SLOT_BACK = 49;
    private static final int SLOT_FASTSELL = 51;
    private static final int SLOT_NEXT = 53;

    private final AuctionGuiManager manager;
    private final Map<Integer, UUID> slotToAuction = new HashMap<>();
    private int page;

    YourItemsGui(AuctionGuiManager manager, int page) {
        this.manager = manager;
        this.page = Math.max(1, page);
    }

    @Override
    Inventory render(Player player) {
        inventory = Bukkit.createInventory(this, 54, TITLE);
        slotToAuction.clear();
        List<AuctionListing> listings = manager.service().playerListings(player.getUniqueId());
        int totalPages = Math.max(1, (int) Math.ceil(listings.size() / (double) PAGE_SIZE));
        page = Math.min(page, totalPages);
        manager.setYourItemsPage(player.getUniqueId(), page);

        int from = (page - 1) * PAGE_SIZE;
        int to = Math.min(listings.size(), from + PAGE_SIZE);
        long now = System.currentTimeMillis();
        for (int i = from; i < to; i++) {
            AuctionListing listing = listings.get(i);
            int slot = i - from;
            inventory.setItem(slot, buildIcon(listing, now));
            slotToAuction.put(slot, listing.auctionId());
        }

        PlayerPreference pref = manager.service().store().preference(player.getUniqueId());
        inventory.setItem(SLOT_PREV, Gui.item(Material.ARROW, "Previous Page", NamedTextColor.WHITE,
                Gui.line(page > 1 ? "Go back a page" : "No previous page", NamedTextColor.GRAY)));
        inventory.setItem(SLOT_FASTBUY, Gui.item(
                pref.fastBuy() ? Material.LIME_DYE : Material.GRAY_DYE, "Fast Buy", NamedTextColor.YELLOW,
                Gui.label("Status: ", pref.fastBuy() ? "ON" : "OFF"),
                Gui.line("Skip the buy confirmation screen", NamedTextColor.GRAY),
                Gui.line("Click to toggle", NamedTextColor.DARK_GRAY)));
        inventory.setItem(SLOT_BACK, Gui.item(Material.CHEST, "Back to Auction", NamedTextColor.GREEN,
                Gui.line("Return to the auction browser", NamedTextColor.GRAY)));
        inventory.setItem(SLOT_FASTSELL, Gui.item(
                pref.fastSell() ? Material.LIME_DYE : Material.GRAY_DYE, "Fast Sell", NamedTextColor.YELLOW,
                Gui.label("Status: ", pref.fastSell() ? "ON" : "OFF"),
                Gui.line("List instantly without the sell menu", NamedTextColor.GRAY),
                Gui.line("Click to toggle", NamedTextColor.DARK_GRAY)));
        inventory.setItem(SLOT_NEXT, Gui.item(Material.ARROW, "Next Page", NamedTextColor.WHITE,
                Gui.line(page < totalPages ? "Go forward a page" : "No more listings", NamedTextColor.GRAY)));
        return inventory;
    }

    private ItemStack buildIcon(AuctionListing listing, long now) {
        ItemStack icon = listing.item();
        ItemMeta meta = icon.getItemMeta();
        List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();
        lore.add(Component.empty());
        lore.add(Gui.label("Price: ", manager.service().formatPrice(listing.price())));
        lore.add(Gui.line("Status: " + humanStatus(listing.status()), statusColor(listing.status())));
        if (listing.status() == AuctionStatus.ACTIVE) {
            lore.add(Gui.label("Time left: ", TimeUtil.formatDuration(listing.expirationTime() - now)));
        }
        lore.add(Gui.line(actionLine(listing), NamedTextColor.YELLOW));
        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private String humanStatus(AuctionStatus status) {
        return switch (status) {
            case ACTIVE -> "Active";
            case SOLD -> "Sold";
            case EXPIRED -> "Expired";
            case CANCELLED -> "Cancelled";
        };
    }

    private NamedTextColor statusColor(AuctionStatus status) {
        return switch (status) {
            case ACTIVE -> NamedTextColor.WHITE;
            case SOLD -> NamedTextColor.GREEN;
            case EXPIRED, CANCELLED -> NamedTextColor.RED;
        };
    }

    private String actionLine(AuctionListing listing) {
        return switch (listing.status()) {
            case ACTIVE -> "Click to cancel and reclaim";
            case SOLD -> "Click to collect proceeds";
            case EXPIRED, CANCELLED -> "Click to reclaim item";
        };
    }

    @Override
    void handleClick(Player player, InventoryClickEvent event) {
        int slot = event.getSlot();
        if (slotToAuction.containsKey(slot)) {
            UUID auctionId = slotToAuction.get(slot);
            AuctionListing listing = manager.service().findListing(auctionId);
            if (listing == null) {
                manager.openYourItems(player);
                return;
            }
            if (listing.status() == AuctionStatus.ACTIVE) {
                player.sendMessage(manager.service().cancel(player, auctionId).message());
            } else {
                player.sendMessage(manager.service().collect(player, auctionId).message());
            }
            manager.openYourItems(player);
            return;
        }

        PlayerPreference pref = manager.service().store().preference(player.getUniqueId());
        switch (slot) {
            case SLOT_FASTBUY -> {
                pref.fastBuy(!pref.fastBuy());
                manager.service().store().savePreference(player.getUniqueId());
                manager.openYourItems(player);
            }
            case SLOT_FASTSELL -> {
                pref.fastSell(!pref.fastSell());
                manager.service().store().savePreference(player.getUniqueId());
                manager.openYourItems(player);
            }
            case SLOT_BACK -> manager.openBrowse(player);
            case SLOT_PREV -> {
                if (page > 1) {
                    page--;
                    manager.setYourItemsPage(player.getUniqueId(), page);
                    manager.openYourItems(player);
                }
            }
            case SLOT_NEXT -> {
                int total = manager.service().playerListings(player.getUniqueId()).size();
                if (page * PAGE_SIZE < total) {
                    page++;
                    manager.setYourItemsPage(player.getUniqueId(), page);
                    manager.openYourItems(player);
                }
            }
            default -> { /* empty */ }
        }
    }
}
