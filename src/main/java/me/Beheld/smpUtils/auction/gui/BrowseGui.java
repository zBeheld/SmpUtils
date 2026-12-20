package me.Beheld.smpUtils.auction.gui;

import me.Beheld.smpUtils.auction.AuctionService;
import me.Beheld.smpUtils.auction.model.AuctionBrowseRequest;
import me.Beheld.smpUtils.auction.model.AuctionListing;
import me.Beheld.smpUtils.auction.model.AuctionPage;
import me.Beheld.smpUtils.auction.model.PlayerPreference;
import me.Beheld.smpUtils.auction.util.ShulkerSupport;
import me.Beheld.smpUtils.auction.util.TimeUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The main auction browser: up to 45 listings on top, navigation/controls on the bottom row.
 * Left-click buys (with a confirm step unless fast-buy is on); right-click previews a shulker box.
 */
final class BrowseGui extends AuctionGui {

    static final Component TITLE = Component.text("Auction House", NamedTextColor.GOLD);

    private static final int SLOT_SORT = 47;
    private static final int SLOT_FILTER = 48;
    private static final int SLOT_REFRESH = 49;
    private static final int SLOT_SEARCH = 50;
    private static final int SLOT_YOUR_ITEMS = 51;
    private static final int SLOT_PREV = 45;
    private static final int SLOT_NEXT = 53;

    private final AuctionGuiManager manager;
    private final AuctionBrowseRequest request;
    private final Map<Integer, UUID> slotToAuction = new HashMap<>();

    BrowseGui(AuctionGuiManager manager, AuctionBrowseRequest request) {
        this.manager = manager;
        this.request = request;
    }

    @Override
    Inventory render(Player player) {
        inventory = Bukkit.createInventory(this, 54, TITLE);
        slotToAuction.clear();
        AuctionService service = manager.service();
        AuctionPage page = service.browse(request);
        long now = System.currentTimeMillis();

        List<AuctionListing> listings = page.listings();
        for (int slot = 0; slot < Math.min(45, listings.size()); slot++) {
            AuctionListing listing = listings.get(slot);
            inventory.setItem(slot, buildListingIcon(listing, now));
            slotToAuction.put(slot, listing.auctionId());
        }

        inventory.setItem(SLOT_PREV, Gui.item(Material.ARROW, "Previous Page", NamedTextColor.WHITE,
                Gui.line(page.hasPreviousPage() ? "Go back a page" : "No previous page", NamedTextColor.GRAY)));
        inventory.setItem(SLOT_SORT, Gui.item(Material.CAULDRON, "Sort", NamedTextColor.YELLOW,
                Gui.label("Current: ", request.sortMode().displayName()),
                Gui.line("Click to change sorting", NamedTextColor.DARK_GRAY)));
        inventory.setItem(SLOT_FILTER, Gui.item(Material.HOPPER, "Filter", NamedTextColor.YELLOW,
                Gui.label("Category: ", request.filterCategory().displayName()),
                Gui.line("Click to choose a category", NamedTextColor.DARK_GRAY)));
        inventory.setItem(SLOT_REFRESH, Gui.item(Material.CLOCK, "Refresh", NamedTextColor.AQUA,
                Gui.label("Listings: ", String.valueOf(page.totalResults())),
                Gui.label("Page: ", page.page() + " / " + page.totalPages()),
                Gui.line("Click to refresh", NamedTextColor.DARK_GRAY)));
        inventory.setItem(SLOT_SEARCH, Gui.item(Material.OAK_SIGN, "Search", NamedTextColor.YELLOW,
                Gui.label("Current: ", request.searchTerm().isBlank() ? "none" : request.searchTerm()),
                Gui.line("Click to type a search in chat", NamedTextColor.DARK_GRAY)));
        inventory.setItem(SLOT_YOUR_ITEMS, Gui.item(Material.CHEST, "Your Items", NamedTextColor.GREEN,
                Gui.line("View and manage your listings", NamedTextColor.GRAY),
                Gui.line("Sell: hold an item and use /ah sell <price>", NamedTextColor.DARK_GRAY)));
        inventory.setItem(SLOT_NEXT, Gui.item(Material.ARROW, "Next Page", NamedTextColor.WHITE,
                Gui.line(page.hasNextPage() ? "Go forward a page" : "No more listings", NamedTextColor.GRAY)));
        return inventory;
    }

    private ItemStack buildListingIcon(AuctionListing listing, long now) {
        ItemStack icon = listing.item();
        AuctionService service = manager.service();
        List<Component> extra = new ArrayList<>();
        extra.add(Component.empty());
        extra.add(Gui.label("Price: ", service.formatPrice(listing.price())));
        extra.add(Gui.label("Seller: ", listing.sellerName() == null ? "Unknown" : listing.sellerName()));
        extra.add(Gui.label("Expires in: ", TimeUtil.formatDuration(listing.expirationTime() - now)));
        if (ShulkerSupport.isShulkerBox(icon)) {
            extra.add(Gui.line("Right-click to preview contents", NamedTextColor.AQUA));
        }
        extra.add(Gui.line("Click to buy", NamedTextColor.GREEN));

        ItemMeta meta = icon.getItemMeta();
        List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();
        lore.addAll(extra);
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        icon.setItemMeta(meta);
        return icon;
    }

    @Override
    void handleClick(Player player, InventoryClickEvent event) {
        int slot = event.getSlot();
        if (slotToAuction.containsKey(slot)) {
            UUID auctionId = slotToAuction.get(slot);
            AuctionListing listing = manager.service().findListing(auctionId);
            if (listing == null) {
                manager.refreshBrowse(player);
                return;
            }
            if (event.isRightClick() && ShulkerSupport.isShulkerBox(listing.item())) {
                manager.openShulkerPreview(player, listing.item(), this);
                return;
            }
            PlayerPreference pref = manager.service().store().preference(player.getUniqueId());
            if (pref.fastBuy() && player.hasPermission("smputils.auction.fastbuy")) {
                player.sendMessage(manager.service().purchase(player, auctionId).message());
                manager.refreshBrowse(player);
            } else {
                manager.openConfirmPurchase(player, listing);
            }
            return;
        }

        switch (slot) {
            case SLOT_SORT -> {
                manager.setSession(player.getUniqueId(), request.withSortMode(request.sortMode().next()));
                manager.refreshBrowse(player);
            }
            case SLOT_FILTER -> manager.openFilter(player);
            case SLOT_REFRESH -> manager.refreshBrowse(player);
            case SLOT_SEARCH -> manager.beginSearch(player);
            case SLOT_YOUR_ITEMS -> manager.openYourItems(player);
            case SLOT_PREV -> {
                if (request.page() > 1) {
                    manager.setSession(player.getUniqueId(), request.withPage(request.page() - 1));
                    manager.refreshBrowse(player);
                }
            }
            case SLOT_NEXT -> {
                if (manager.service().browse(request).hasNextPage()) {
                    manager.setSession(player.getUniqueId(), request.withPage(request.page() + 1));
                    manager.refreshBrowse(player);
                }
            }
            default -> { /* decorative / empty slot */ }
        }
    }
}
