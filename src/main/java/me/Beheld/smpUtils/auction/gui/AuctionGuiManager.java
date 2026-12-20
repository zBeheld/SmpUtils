package me.Beheld.smpUtils.auction.gui;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.SmpUtils;
import me.Beheld.smpUtils.auction.AuctionService;
import me.Beheld.smpUtils.auction.model.AuctionBrowseRequest;
import me.Beheld.smpUtils.auction.model.AuctionListing;
import me.Beheld.smpUtils.economy.EconomyManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Opens and tracks the auction menus, and holds each player's browse session (page, sort, filter,
 * search) so navigating between menus keeps their place.
 */
public class AuctionGuiManager {

    private final SmpUtils plugin;
    private final ConfigManager configManager;
    private final EconomyManager economy;
    private final AuctionService service;

    private final Map<UUID, AuctionBrowseRequest> sessions = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> yourItemsPages = new ConcurrentHashMap<>();
    private final Set<UUID> awaitingSearch = ConcurrentHashMap.newKeySet();

    public AuctionGuiManager(SmpUtils plugin, ConfigManager configManager, EconomyManager economy, AuctionService service) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.economy = economy;
        this.service = service;
    }

    // ── Accessors used by the menus ────────────────────────────

    SmpUtils plugin() {
        return plugin;
    }

    ConfigManager config() {
        return configManager;
    }

    EconomyManager economy() {
        return economy;
    }

    AuctionService service() {
        return service;
    }

    AuctionBrowseRequest session(UUID playerId) {
        return sessions.computeIfAbsent(playerId, id -> AuctionBrowseRequest.defaults());
    }

    void setSession(UUID playerId, AuctionBrowseRequest request) {
        sessions.put(playerId, request);
    }

    int yourItemsPage(UUID playerId) {
        return yourItemsPages.getOrDefault(playerId, 1);
    }

    void setYourItemsPage(UUID playerId, int page) {
        yourItemsPages.put(playerId, Math.max(1, page));
    }

    // ── Open methods ───────────────────────────────────────────

    public void openBrowse(Player player) {
        open(player, new BrowseGui(this, session(player.getUniqueId())));
    }

    public void refreshBrowse(Player player) {
        openBrowse(player);
    }

    void openConfirmPurchase(Player player, AuctionListing listing) {
        open(player, new ConfirmPurchaseGui(this, listing));
    }

    void openFilter(Player player) {
        open(player, new FilterGui(this, session(player.getUniqueId())));
    }

    public void openYourItems(Player player) {
        open(player, new YourItemsGui(this, yourItemsPage(player.getUniqueId())));
    }

    void openShulkerPreview(Player player, ItemStack shulker, AuctionGui back) {
        open(player, new ShulkerPreviewGui(this, shulker, back));
    }

    /** Opens the sell confirmation menu for an item already removed from the player's hand. */
    public void openSell(Player player, ItemStack item, double price) {
        open(player, new SellGui(this, item, price, service.store().preference(player.getUniqueId())));
    }

    void open(Player player, AuctionGui gui) {
        player.openInventory(gui.render(player));
    }

    // ── Chat search ────────────────────────────────────────────

    void beginSearch(Player player) {
        awaitingSearch.add(player.getUniqueId());
        player.sendMessage(Component.text("Type an item name in chat to search, or 'cancel' to stop.", NamedTextColor.YELLOW));
        player.closeInventory();
    }

    public boolean isAwaitingSearch(UUID playerId) {
        return awaitingSearch.contains(playerId);
    }

    /** Called from the chat listener (already on the main thread) with the typed query. */
    public void handleSearchInput(Player player, String query) {
        awaitingSearch.remove(player.getUniqueId());
        if (!query.equalsIgnoreCase("cancel")) {
            UUID id = player.getUniqueId();
            setSession(id, session(id).withSearch(query.trim()));
        }
        openBrowse(player);
    }

    public void clear(UUID playerId) {
        awaitingSearch.remove(playerId);
        sessions.remove(playerId);
        yourItemsPages.remove(playerId);
    }
}
