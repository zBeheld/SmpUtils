package me.Beheld.smpUtils.auction;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.SmpUtils;
import me.Beheld.smpUtils.auction.model.AuctionBrowseRequest;
import me.Beheld.smpUtils.auction.model.AuctionFilterCategory;
import me.Beheld.smpUtils.auction.model.AuctionListing;
import me.Beheld.smpUtils.auction.model.AuctionPage;
import me.Beheld.smpUtils.auction.model.AuctionStatus;
import me.Beheld.smpUtils.economy.EconomyManager;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * All auction business logic: create / buy / cancel / collect plus the expiry sweep.
 *
 * <p>Every operation runs on the main thread (driven by GUI clicks and commands), so listing-state
 * changes and economy transfers are naturally serialized — two players clicking "buy" on the same
 * listing are processed one after another, and the second sees it already SOLD. No locking needed.
 * The store persists asynchronously.</p>
 */
public class AuctionService {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final SmpUtils plugin;
    private final ConfigManager configManager;
    private final EconomyManager economy;
    private final AuctionStore store;
    private BukkitTask expiryTask;

    public AuctionService(SmpUtils plugin, ConfigManager configManager, EconomyManager economy, AuctionStore store) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.economy = economy;
        this.store = store;
    }

    public void start() {
        long intervalTicks = Math.max(20L, configManager.getAuctionExpiryScanSeconds() * 20L);
        expiryTask = plugin.getServer().getScheduler().runTaskTimer(plugin, this::expireDueListings, intervalTicks, intervalTicks);
    }

    public void stop() {
        if (expiryTask != null) {
            expiryTask.cancel();
            expiryTask = null;
        }
    }

    public AuctionStore store() {
        return store;
    }

    public String formatPrice(double price) {
        return economy.format(price);
    }

    // ── Queries ────────────────────────────────────────────────

    public AuctionPage browse(AuctionBrowseRequest request) {
        return store.browse(request, configManager.getAuctionPageSize(), System.currentTimeMillis());
    }

    public AuctionListing findListing(UUID auctionId) {
        return store.find(auctionId);
    }

    public List<AuctionListing> playerListings(UUID playerId) {
        return store.sellerListings(playerId);
    }

    // ── Create ─────────────────────────────────────────────────

    /**
     * Lists {@code item} for {@code price}. The item must already have been removed from the
     * seller's inventory by the caller; on validation failure it is returned to them.
     */
    public ActionResult createListing(Player seller, ItemStack item, double price, int durationHours, AuctionFilterCategory category) {
        if (item == null || item.getType() == Material.AIR) {
            return ActionResult.failure("The item is invalid.");
        }

        double minPrice = configManager.getAuctionMinPrice();
        double maxPrice = configManager.getAuctionMaxPrice();
        if (price < minPrice) {
            restore(seller, item);
            return ActionResult.failure("Minimum auction price is " + economy.format(minPrice) + ".");
        }
        if (price <= 0 || Double.isNaN(price) || Double.isInfinite(price) || price > maxPrice) {
            restore(seller, item);
            return ActionResult.failure("Price must be greater than 0 and at most " + economy.format(maxPrice) + ".");
        }

        int limit = configManager.getAuctionMaxListingsPerPlayer();
        if (limit >= 0 && store.activeListingCount(seller.getUniqueId()) >= limit) {
            restore(seller, item);
            return ActionResult.failure("You have reached your auction limit of " + limit + " listings.");
        }

        long now = System.currentTimeMillis();
        long durationMillis = Math.max(1L, (long) durationHours) * 3_600_000L;
        AuctionListing listing = new AuctionListing(UUID.randomUUID(), item, seller.getUniqueId(),
                seller.getName(), price, category, now, now + durationMillis,
                AuctionStatus.ACTIVE, null, 0L, false);
        store.upsert(listing);
        return ActionResult.success("Listed " + itemName(item) + " for " + economy.format(price) + ".");
    }

    /** True if the player is already at their active-listing cap. */
    public boolean atListingLimit(UUID playerId) {
        int limit = configManager.getAuctionMaxListingsPerPlayer();
        return limit >= 0 && store.activeListingCount(playerId) >= limit;
    }

    public int listingLimit() {
        return configManager.getAuctionMaxListingsPerPlayer();
    }

    // ── Buy ────────────────────────────────────────────────────

    public ActionResult purchase(Player buyer, UUID auctionId) {
        AuctionListing listing = store.find(auctionId);
        if (listing == null) {
            return ActionResult.failure("That auction is no longer available.");
        }
        if (listing.seller().equals(buyer.getUniqueId())) {
            return ActionResult.failure("You cannot buy your own auction.");
        }
        long now = System.currentTimeMillis();
        if (!listing.isActive(now)) {
            expireListingIfNeeded(listing, now);
            return ActionResult.failure("That auction is no longer available.");
        }
        if (!economy.has(buyer.getUniqueId(), listing.price())) {
            return ActionResult.failure("You do not have enough money.");
        }
        // Withdraw then pay the seller. Both succeed because we just checked the balance and deposit
        // never fails; do them atomically before mutating listing state.
        if (!economy.withdraw(buyer.getUniqueId(), listing.price())) {
            return ActionResult.failure("You do not have enough money.");
        }
        economy.deposit(listing.seller(), listing.price());

        AuctionListing sold = listing.asSold(buyer.getUniqueId(), now);
        store.upsert(sold);
        deliver(buyer, sold.item());

        notifySeller(listing, buyer);
        return ActionResult.success("Purchased " + itemName(sold.item()) + " for " + economy.format(sold.price()) + ".");
    }

    // ── Cancel / collect ───────────────────────────────────────

    public ActionResult cancel(Player seller, UUID auctionId) {
        AuctionListing listing = store.find(auctionId);
        if (listing == null || !listing.seller().equals(seller.getUniqueId())) {
            return ActionResult.failure("Auction not found.");
        }
        if (listing.status() != AuctionStatus.ACTIVE) {
            return ActionResult.failure("Only active auctions can be cancelled.");
        }
        AuctionListing cancelled = listing.withStatus(AuctionStatus.CANCELLED).markSellerClaimed();
        restore(seller, cancelled.item());
        store.remove(auctionId);
        return ActionResult.success("Auction cancelled and item returned.");
    }

    /**
     * Resolves a finished listing from the seller's side: a SOLD listing is acknowledged (already
     * paid at purchase time), an EXPIRED/CANCELLED listing returns the unsold item. Either way the
     * listing is dropped from the store afterwards.
     */
    public ActionResult collect(Player seller, UUID auctionId) {
        AuctionListing listing = store.find(auctionId);
        if (listing == null || !listing.seller().equals(seller.getUniqueId())) {
            return ActionResult.failure("Auction not found.");
        }
        if (listing.sellerClaimed()) {
            return ActionResult.failure("That auction has already been collected.");
        }
        switch (listing.status()) {
            case SOLD -> {
                store.remove(auctionId);
                return ActionResult.success("Collected the proceeds from your sale.");
            }
            case EXPIRED, CANCELLED -> {
                restore(seller, listing.item());
                store.remove(auctionId);
                return ActionResult.success("Returned your unsold item.");
            }
            default -> {
                return ActionResult.failure("Nothing to collect for that auction.");
            }
        }
    }

    // ── Expiry ─────────────────────────────────────────────────

    private void expireDueListings() {
        long now = System.currentTimeMillis();
        for (AuctionListing listing : store.findExpiredActive(now)) {
            store.upsert(listing.asExpired());
        }
    }

    private void expireListingIfNeeded(AuctionListing listing, long now) {
        if (listing.isExpired(now)) {
            store.upsert(listing.asExpired());
        }
    }

    // ── Helpers ────────────────────────────────────────────────

    private void notifySeller(AuctionListing listing, Player buyer) {
        Player seller = Bukkit.getPlayer(listing.seller());
        if (seller != null && seller.isOnline()) {
            seller.sendMessage(net.kyori.adventure.text.Component.text(
                    buyer.getName() + " bought your " + itemName(listing.item())
                            + " for " + economy.format(listing.price()) + ".",
                    net.kyori.adventure.text.format.NamedTextColor.GREEN));
        }
    }

    /** Adds the item to the player's inventory, dropping any overflow at their feet. */
    private void restore(Player player, ItemStack item) {
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(item.clone());
        leftover.values().forEach(extra -> player.getWorld().dropItemNaturally(player.getLocation(), extra));
    }

    private void deliver(Player player, ItemStack item) {
        restore(player, item);
    }

    private String itemName(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return PLAIN.serialize(item.getItemMeta().displayName());
        }
        int amount = item.getAmount();
        String base = item.getType().name().toLowerCase().replace('_', ' ');
        return amount > 1 ? amount + "x " + base : base;
    }
}
