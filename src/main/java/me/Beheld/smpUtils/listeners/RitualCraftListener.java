package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.ConfigManager.RitualSettings;
import me.Beheld.smpUtils.RitualManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * Gates crafting of items that have a custom ritual configured. While a ritual is enabled, the item
 * may be crafted up to its "crafts remaining" quota; once that runs out, attempting to craft it
 * starts the ritual instead (the item then drops on the crafting table when the ritual completes).
 */
public class RitualCraftListener implements Listener {

    private final ConfigManager configManager;
    private final RitualManager ritualManager;

    public RitualCraftListener(ConfigManager configManager, RitualManager ritualManager) {
        this.configManager = configManager;
        this.ritualManager = ritualManager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCraftItem(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getRecipe() == null) return;

        Material result = event.getRecipe().getResult().getType();
        RitualSettings ritual = configManager.getRitual(result);
        if (ritual == null || !ritual.enabled) return;

        // Under the quota - allow the craft and consume one. Force one-at-a-time so shift-crafting
        // can't blow past the remaining count.
        if (ritual.remaining > 0) {
            if (event.isShiftClick()) {
                event.setCancelled(true);
                player.sendMessage(Component.text("Craft this one at a time.", NamedTextColor.RED));
                return;
            }
            configManager.decrementRitualRemaining(result);
            configManager.save();
            return;
        }

        // Quota exhausted - the item must be earned through a ritual.
        event.setCancelled(true);
        if (ritualManager.isRitualInProgress()) {
            player.sendMessage(Component.text("A ritual is already in progress.", NamedTextColor.RED));
            return;
        }
        player.closeInventory();
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.6f);
        ritualManager.startRitual(player, result, ritual.duration);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCrafterCraft(CrafterCraftEvent event) {
        // Auto-crafters can't perform rituals, so block them from making a ritual-gated item
        // once its quota is exhausted.
        Material result = event.getResult().getType();
        RitualSettings ritual = configManager.getRitual(result);
        if (ritual != null && ritual.enabled && ritual.remaining <= 0) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        ritualManager.addRitualViewer(event.getPlayer());
    }
}
