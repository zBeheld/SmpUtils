package me.Beheld.smpUtils.auction.model;

import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.UUID;

/**
 * An immutable auction listing. State transitions (sold/expired/cancelled/claimed) return a new
 * instance rather than mutating, so the in-memory cache and persistence layer never share a
 * half-updated object.
 *
 * @param auctionId    unique id for this listing
 * @param item         the item being sold (defensively cloned on construction and on read)
 * @param seller       UUID of the player who listed it
 * @param sellerName   the seller's name captured at listing time, for offline display
 * @param price        sale price
 * @param category     filter category chosen by the seller
 * @param listingTime  epoch millis the listing was created
 * @param expirationTime epoch millis the listing expires
 * @param status       current lifecycle state
 * @param buyer        UUID of the buyer once sold, else null
 * @param soldTime     epoch millis of sale, else 0
 * @param sellerClaimed whether the seller has reclaimed the item / acknowledged the sale
 */
public record AuctionListing(
        UUID auctionId,
        ItemStack item,
        UUID seller,
        String sellerName,
        double price,
        AuctionFilterCategory category,
        long listingTime,
        long expirationTime,
        AuctionStatus status,
        UUID buyer,
        long soldTime,
        boolean sellerClaimed
) {
    public AuctionListing {
        Objects.requireNonNull(auctionId, "auctionId");
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(seller, "seller");
        Objects.requireNonNull(status, "status");
        if (category == null) category = AuctionFilterCategory.ALL;
        item = item.clone();
    }

    @Override
    public ItemStack item() {
        return item.clone();
    }

    public boolean isActive(long now) {
        return status == AuctionStatus.ACTIVE && expirationTime > now;
    }

    public boolean isExpired(long now) {
        return status == AuctionStatus.ACTIVE && expirationTime <= now;
    }

    public AuctionListing withStatus(AuctionStatus newStatus) {
        return new AuctionListing(auctionId, item, seller, sellerName, price, category,
                listingTime, expirationTime, newStatus, buyer, soldTime, sellerClaimed);
    }

    public AuctionListing asSold(UUID buyerId, long purchaseTime) {
        return new AuctionListing(auctionId, item, seller, sellerName, price, category,
                listingTime, expirationTime, AuctionStatus.SOLD, buyerId, purchaseTime, false);
    }

    public AuctionListing asExpired() {
        return new AuctionListing(auctionId, item, seller, sellerName, price, category,
                listingTime, expirationTime, AuctionStatus.EXPIRED, buyer, soldTime, sellerClaimed);
    }

    public AuctionListing markSellerClaimed() {
        return new AuctionListing(auctionId, item, seller, sellerName, price, category,
                listingTime, expirationTime, status, buyer, soldTime, true);
    }
}
