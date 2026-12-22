package me.Beheld.smpUtils.auction;

import me.Beheld.smpUtils.SmpUtils;
import me.Beheld.smpUtils.auction.model.AuctionBrowseRequest;
import me.Beheld.smpUtils.auction.model.AuctionFilterCategory;
import me.Beheld.smpUtils.auction.model.AuctionListing;
import me.Beheld.smpUtils.auction.model.AuctionPage;
import me.Beheld.smpUtils.auction.model.AuctionStatus;
import me.Beheld.smpUtils.auction.model.PlayerPreference;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory cache of every auction listing plus per-player preferences, backed by
 * {@code auctions.yml}. Holds all read/query logic (browse, seller lookups); mutations come in
 * through {@link AuctionService}.
 *
 * <p>Listings stay cached after they sell/expire so the seller can still see and reclaim them from
 * the "Your Items" menu; they are pruned only once the seller has claimed them.</p>
 */
public class AuctionStore {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final SmpUtils plugin;
    private final File file;

    private final Map<UUID, AuctionListing> listings = new ConcurrentHashMap<>();
    private final Map<UUID, PlayerPreference> preferences = new ConcurrentHashMap<>();

    private volatile boolean dirty = false;

    public AuctionStore(SmpUtils plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "auctions.yml");
        load();
        plugin.getServer().getScheduler().runTaskTimerAsynchronously(plugin, this::flush, 1200L, 1200L);
    }

    // ── Persistence ────────────────────────────────────────────

    private void load() {
        if (!file.exists()) return;
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);

        ConfigurationSection listingsSection = config.getConfigurationSection("listings");
        if (listingsSection != null) {
            for (String key : listingsSection.getKeys(false)) {
                ConfigurationSection s = listingsSection.getConfigurationSection(key);
                if (s == null) continue;
                try {
                    AuctionListing listing = readListing(UUID.fromString(key), s);
                    listings.put(listing.auctionId(), listing);
                } catch (Exception e) {
                    plugin.getLogger().warning("Skipping corrupt auction listing " + key + ": " + e.getMessage());
                }
            }
        }

        ConfigurationSection prefsSection = config.getConfigurationSection("preferences");
        if (prefsSection != null) {
            for (String key : prefsSection.getKeys(false)) {
                ConfigurationSection s = prefsSection.getConfigurationSection(key);
                if (s == null) continue;
                try {
                    preferences.put(UUID.fromString(key), new PlayerPreference(
                            s.getBoolean("fast-buy", false),
                            s.getBoolean("fast-sell", false),
                            s.getInt("last-duration-hours", 48),
                            parseCategory(s.getString("last-category"))));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    private AuctionListing readListing(UUID id, ConfigurationSection s) {
        ItemStack item = ItemSerialization.deserialize(s.getString("item"));
        UUID seller = UUID.fromString(s.getString("seller"));
        String sellerName = s.getString("seller-name", "Unknown");
        double price = s.getDouble("price");
        AuctionFilterCategory category = parseCategory(s.getString("category"));
        long listingTime = s.getLong("listing-time");
        long expirationTime = s.getLong("expiration-time");
        AuctionStatus status = AuctionStatus.valueOf(s.getString("status", "ACTIVE"));
        String buyerRaw = s.getString("buyer");
        UUID buyer = buyerRaw == null ? null : UUID.fromString(buyerRaw);
        long soldTime = s.getLong("sold-time");
        boolean sellerClaimed = s.getBoolean("seller-claimed", false);
        return new AuctionListing(id, item, seller, sellerName, price, category,
                listingTime, expirationTime, status, buyer, soldTime, sellerClaimed);
    }

    /** Debounced async write; only touches disk when something has changed. */
    public void flush() {
        if (!dirty) return;
        dirty = false;
        YamlConfiguration out = new YamlConfiguration();
        for (AuctionListing listing : listings.values()) {
            String base = "listings." + listing.auctionId();
            out.set(base + ".item", ItemSerialization.serialize(listing.item()));
            out.set(base + ".seller", listing.seller().toString());
            out.set(base + ".seller-name", listing.sellerName());
            out.set(base + ".price", listing.price());
            out.set(base + ".category", listing.category().name());
            out.set(base + ".listing-time", listing.listingTime());
            out.set(base + ".expiration-time", listing.expirationTime());
            out.set(base + ".status", listing.status().name());
            out.set(base + ".buyer", listing.buyer() == null ? null : listing.buyer().toString());
            out.set(base + ".sold-time", listing.soldTime());
            out.set(base + ".seller-claimed", listing.sellerClaimed());
        }
        for (Map.Entry<UUID, PlayerPreference> entry : preferences.entrySet()) {
            String base = "preferences." + entry.getKey();
            PlayerPreference pref = entry.getValue();
            out.set(base + ".fast-buy", pref.fastBuy());
            out.set(base + ".fast-sell", pref.fastSell());
            out.set(base + ".last-duration-hours", pref.lastDurationHours());
            out.set(base + ".last-category", pref.lastCategory().name());
        }
        try {
            out.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save auctions.yml: " + e.getMessage());
            dirty = true;
        }
    }

    public void saveNow() {
        dirty = true;
        flush();
    }

    private AuctionFilterCategory parseCategory(String raw) {
        if (raw == null) return AuctionFilterCategory.ALL;
        try {
            return AuctionFilterCategory.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return AuctionFilterCategory.ALL;
        }
    }

    // ── Listing mutation (called by AuctionService) ────────────

    public void upsert(AuctionListing listing) {
        listings.put(listing.auctionId(), listing);
        dirty = true;
    }

    public void remove(UUID auctionId) {
        if (listings.remove(auctionId) != null) {
            dirty = true;
        }
    }

    public AuctionListing find(UUID auctionId) {
        return listings.get(auctionId);
    }

    // ── Queries ────────────────────────────────────────────────

    /** All listings created by a seller, newest first - drives the "Your Items" menu. */
    public List<AuctionListing> sellerListings(UUID sellerId) {
        return listings.values().stream()
                .filter(l -> l.seller().equals(sellerId))
                .sorted(Comparator.comparingLong(AuctionListing::listingTime).reversed())
                .toList();
    }

    public int activeListingCount(UUID sellerId) {
        long now = System.currentTimeMillis();
        return (int) listings.values().stream()
                .filter(l -> l.seller().equals(sellerId))
                .filter(l -> l.isActive(now))
                .count();
    }

    /** All listings whose ACTIVE status has passed its expiry - swept by the expiry task. */
    public List<AuctionListing> findExpiredActive(long now) {
        return listings.values().stream().filter(l -> l.isExpired(now)).toList();
    }

    /** Filters, sorts and paginates the active listings for a browse request. */
    public AuctionPage browse(AuctionBrowseRequest request, int pageSize, long now) {
        int size = Math.max(1, Math.min(45, pageSize));
        List<AuctionListing> filtered = listings.values().stream()
                .filter(l -> l.isActive(now))
                .filter(l -> request.filterCategory().matches(l.item()))
                .filter(l -> matchesSearch(l, request.searchTerm()))
                .sorted(request.sortMode().comparator().thenComparing(AuctionListing::auctionId))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));

        int totalResults = filtered.size();
        int totalPages = Math.max(1, (int) Math.ceil(totalResults / (double) size));
        int page = Math.min(Math.max(1, request.page()), totalPages);
        int from = (page - 1) * size;
        int to = Math.min(filtered.size(), from + size);
        List<AuctionListing> slice = from >= filtered.size() ? List.of() : List.copyOf(filtered.subList(from, to));
        return new AuctionPage(slice, page, totalPages, totalResults);
    }

    private boolean matchesSearch(AuctionListing listing, String search) {
        if (search == null || search.isBlank()) return true;
        return plainName(listing.item()).toLowerCase(Locale.ENGLISH)
                .contains(search.toLowerCase(Locale.ENGLISH));
    }

    private String plainName(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return PLAIN.serialize(item.getItemMeta().displayName());
        }
        return item.getType().name().replace('_', ' ');
    }

    // ── Preferences ────────────────────────────────────────────

    public PlayerPreference preference(UUID playerId) {
        return preferences.computeIfAbsent(playerId, id -> {
            dirty = true;
            return new PlayerPreference();
        });
    }

    public void savePreference(UUID playerId) {
        // Preference object is mutated in place; just mark dirty so the next flush persists it.
        dirty = true;
    }
}
