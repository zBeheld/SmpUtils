package me.Beheld.smpUtils.auction.model;

import java.util.List;

/**
 * One rendered page of browse results.
 *
 * @param listings    the listings on this page (already sorted/filtered/sliced)
 * @param page        the 1-based page number actually returned (clamped to range)
 * @param totalPages  total number of pages available
 * @param totalResults total matching listings across all pages
 */
public record AuctionPage(List<AuctionListing> listings, int page, int totalPages, int totalResults) {

    public boolean hasNextPage() {
        return page < totalPages;
    }

    public boolean hasPreviousPage() {
        return page > 1;
    }
}
