package me.Beheld.smpUtils.auction.model;

/** Lifecycle state of an auction listing. */
public enum AuctionStatus {
    /** Listed and buyable until its expiry time. */
    ACTIVE,
    /** Bought by another player; the seller was paid at purchase time. */
    SOLD,
    /** Reached its expiry time without selling; the item is reclaimable by the seller. */
    EXPIRED,
    /** Pulled by the seller before it sold; the item is reclaimable by the seller. */
    CANCELLED
}
