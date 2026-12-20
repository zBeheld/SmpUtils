package me.Beheld.smpUtils.listeners;

import io.papermc.paper.event.player.PlayerTradeEvent;
import me.Beheld.smpUtils.ConfigManager;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * When enabled, a villager's prices fall the more you trade with it: every completed trade earns a
 * permanent discount on that villager's offers.
 *
 * <p>The running total is kept in the villager's own persistent data, so it survives restarts and
 * even travels with the villager when it is picked up and re-placed (that feature round-trips the
 * whole entity). Counting is <em>per villager</em>, not per player.</p>
 *
 * <p>The discount is applied through {@code specialPrice}, the same field vanilla uses for
 * reputation and Hero of the Village discounts, so the two stack. Vanilla wipes that field whenever
 * a trading session ends, which is why it is re-applied on every interaction rather than written
 * once. Vanilla also clamps a final price to a minimum of 1, so prices fall until they bottom out
 * there — they can never reach zero.</p>
 */
public class VillagerDiscountListener implements Listener {

    private final ConfigManager configManager;
    private final NamespacedKey tradeCountKey;

    public VillagerDiscountListener(JavaPlugin plugin, ConfigManager configManager) {
        this.configManager = configManager;
        this.tradeCountKey = new NamespacedKey(plugin, "trade_count");
    }

    /** Counts a completed trade against the villager it was made with. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrade(PlayerTradeEvent event) {
        if (!configManager.isVillagerTradeDiscountEnabled()) return;
        AbstractVillager villager = event.getVillager();

        PersistentDataContainer pdc = villager.getPersistentDataContainer();
        int trades = pdc.getOrDefault(tradeCountKey, PersistentDataType.INTEGER, 0);
        pdc.set(tradeCountKey, PersistentDataType.INTEGER, trades + 1);
    }

    /**
     * Re-applies the earned discount just before the trade menu opens. Runs on every interaction
     * because vanilla clears {@code specialPrice} when the previous session ended.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (!configManager.isVillagerTradeDiscountEnabled()) return;
        if (!(event.getRightClicked() instanceof AbstractVillager villager)) return;

        int trades = villager.getPersistentDataContainer()
                .getOrDefault(tradeCountKey, PersistentDataType.INTEGER, 0);
        if (trades <= 0) return;

        int discount = trades * Math.max(1, configManager.getVillagerTradeDiscountPerTrade());
        int cap = configManager.getVillagerTradeDiscountMax();
        if (cap > 0) discount = Math.min(discount, cap);
        if (discount <= 0) return;

        List<MerchantRecipe> recipes = villager.getRecipes();
        for (MerchantRecipe recipe : recipes) {
            // Negative special price = cheaper. Vanilla floors the final price at 1 on its own, and
            // adds any reputation discount on top of what we set here.
            recipe.setSpecialPrice(-discount);
        }
        // Re-assign the mutated list so the change is live before the merchant window opens.
        villager.setRecipes(recipes);
    }
}
