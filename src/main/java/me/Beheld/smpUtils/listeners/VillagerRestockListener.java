package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.VillagerAcquireTradeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.MerchantRecipe;

import java.util.List;

/**
 * When enabled, villager (and wandering trader) trades never lock out: every trade's max uses is
 * raised to effectively unlimited whenever a player opens the merchant, and any newly acquired
 * trade starts unlimited too. Modelled loosely on the InstantRestock plugin. Checks the config
 * live so the GUI toggle takes effect without a restart.
 *
 * <p>Because heavy trading normally inflates prices via demand, this also flattens each trade's
 * demand-based pricing (demand, special price and price multiplier) to zero, so prices never rise
 * while the feature is on and any already-inflated trade snaps back to its base cost.
 */
public class VillagerRestockListener implements Listener {

    /** Vanilla default price multiplier for villager/wandering-trader trades (drives discounts). */
    private static final float VANILLA_PRICE_MULTIPLIER = 0.05f;

    private final ConfigManager configManager;

    public VillagerRestockListener(ConfigManager configManager) {
        this.configManager = configManager;
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent event) {
        if (!configManager.isInfiniteVillagerRestocks()) return;
        if (event.getRightClicked() instanceof AbstractVillager villager) {
            unlockTrades(villager);
        }
    }

    @EventHandler
    public void onAcquireTrade(VillagerAcquireTradeEvent event) {
        if (!configManager.isInfiniteVillagerRestocks()) return;
        MerchantRecipe recipe = event.getRecipe();
        recipe.setMaxUses(Integer.MAX_VALUE);
        normalizePricing(recipe);
        event.setRecipe(recipe);
    }

    /**
     * Resets demand-based price inflation on every currently loaded villager/wandering trader in
     * every world, so trades that are inflated right now snap back to normal. Called when the
     * feature is switched on (and on startup if it's already on); villagers loaded later are handled
     * lazily by {@link #onInteract} the next time a player opens them.
     */
    public static void normalizeLoadedVillagers() {
        for (World world : Bukkit.getWorlds()) {
            for (AbstractVillager villager : world.getEntitiesByClass(AbstractVillager.class)) {
                unlockTrades(villager);
            }
        }
    }

    /** Raises every recipe's max uses so trades never run out, clears current uses, and de-inflates. */
    private static void unlockTrades(AbstractVillager villager) {
        List<MerchantRecipe> recipes = villager.getRecipes();
        for (MerchantRecipe recipe : recipes) {
            recipe.setMaxUses(Integer.MAX_VALUE);
            recipe.setUses(0);
            normalizePricing(recipe);
        }
        // Re-assign the (mutated) list so the changes apply to the live merchant before it opens.
        villager.setRecipes(recipes);
    }

    /**
     * Clears a trade's demand-based inflation without touching vanilla discounts. Only {@code demand}
     * ever raises the price (it can only add a surcharge, never a discount), so pinning it to 0 both
     * removes any current inflation and — because infinite restocks keep uses well below maxUses —
     * stops it building back up.
     *
     * <p>We deliberately leave {@code priceMultiplier} and {@code specialPrice} alone: those carry the
     * vanilla <em>discounts</em> (zombie-villager cures, player reputation, Hero of the Village), which
     * are computed from the multiplier. Zeroing the multiplier would silently disable curing discounts
     * and, since this runs on the sneak-click that picks a villager up, bake that loss into the saved
     * villager too.
     */
    private static void normalizePricing(MerchantRecipe recipe) {
        recipe.setDemand(0);
        // Repair villagers an earlier version broke: it zeroed the multiplier, which disables cure /
        // reputation discounts and got baked into live villagers and picked-up villager heads. A real
        // trade never uses a 0 multiplier, so a 0 here is one we caused — restore the vanilla default.
        // Demand is pinned to 0 above, so this can't bring back demand-based inflation.
        if (recipe.getPriceMultiplier() == 0.0f) {
            recipe.setPriceMultiplier(VANILLA_PRICE_MULTIPLIER);
        }
    }
}
