package me.Beheld.smpUtils.auction.model;

/**
 * An immutable snapshot of how a player is currently viewing the auction browser: which page, sort
 * order, category filter and search term. Each {@code with*} method returns a new request so a
 * player's session state is replaced atomically.
 */
public record AuctionBrowseRequest(int page, AuctionSortMode sortMode,
                                   AuctionFilterCategory filterCategory, String searchTerm) {

    public AuctionBrowseRequest {
        if (page < 1) page = 1;
        if (sortMode == null) sortMode = AuctionSortMode.NEWEST;
        if (filterCategory == null) filterCategory = AuctionFilterCategory.ALL;
        if (searchTerm == null) searchTerm = "";
    }

    public static AuctionBrowseRequest defaults() {
        return new AuctionBrowseRequest(1, AuctionSortMode.NEWEST, AuctionFilterCategory.ALL, "");
    }

    public AuctionBrowseRequest withPage(int newPage) {
        return new AuctionBrowseRequest(newPage, sortMode, filterCategory, searchTerm);
    }

    public AuctionBrowseRequest withSortMode(AuctionSortMode newMode) {
        return new AuctionBrowseRequest(1, newMode, filterCategory, searchTerm);
    }

    public AuctionBrowseRequest withFilterCategory(AuctionFilterCategory newCategory) {
        return new AuctionBrowseRequest(1, sortMode, newCategory, searchTerm);
    }

    public AuctionBrowseRequest withSearch(String newSearch) {
        return new AuctionBrowseRequest(1, sortMode, filterCategory, newSearch);
    }
}
