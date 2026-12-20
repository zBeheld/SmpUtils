package me.Beheld.smpUtils.auction.model;

/**
 * Per-player auction preferences: fast-buy / fast-sell toggles and the last sell options used, so
 * the sell GUI can pre-select what the player chose previously. Mutable and held in memory; the
 * store persists it to disk.
 */
public class PlayerPreference {

    private boolean fastBuy;
    private boolean fastSell;
    private int lastDurationHours;
    private AuctionFilterCategory lastCategory;

    public PlayerPreference() {
        this(false, false, 48, AuctionFilterCategory.ALL);
    }

    public PlayerPreference(boolean fastBuy, boolean fastSell, int lastDurationHours, AuctionFilterCategory lastCategory) {
        this.fastBuy = fastBuy;
        this.fastSell = fastSell;
        this.lastDurationHours = lastDurationHours;
        this.lastCategory = lastCategory == null ? AuctionFilterCategory.ALL : lastCategory;
    }

    public boolean fastBuy() {
        return fastBuy;
    }

    public void fastBuy(boolean value) {
        this.fastBuy = value;
    }

    public boolean fastSell() {
        return fastSell;
    }

    public void fastSell(boolean value) {
        this.fastSell = value;
    }

    public int lastDurationHours() {
        return lastDurationHours;
    }

    public void lastDurationHours(int value) {
        this.lastDurationHours = value;
    }

    public AuctionFilterCategory lastCategory() {
        return lastCategory;
    }

    public void lastCategory(AuctionFilterCategory value) {
        this.lastCategory = value == null ? AuctionFilterCategory.ALL : value;
    }
}
