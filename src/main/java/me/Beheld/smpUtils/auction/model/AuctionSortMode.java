package me.Beheld.smpUtils.auction.model;

import java.util.Comparator;

/** Ordering options for the auction browser, cycled by the sort button. */
public enum AuctionSortMode {
    NEWEST("Newest first", Comparator.comparingLong(AuctionListing::listingTime).reversed()),
    OLDEST("Oldest first", Comparator.comparingLong(AuctionListing::listingTime)),
    PRICE_LOW("Price: low to high", Comparator.comparingDouble(AuctionListing::price)),
    PRICE_HIGH("Price: high to low", Comparator.comparingDouble(AuctionListing::price).reversed());

    private final String displayName;
    private final Comparator<AuctionListing> comparator;

    AuctionSortMode(String displayName, Comparator<AuctionListing> comparator) {
        this.displayName = displayName;
        this.comparator = comparator;
    }

    public String displayName() {
        return displayName;
    }

    public Comparator<AuctionListing> comparator() {
        return comparator;
    }

    /** The next mode in the cycle, wrapping back to the first. */
    public AuctionSortMode next() {
        AuctionSortMode[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
