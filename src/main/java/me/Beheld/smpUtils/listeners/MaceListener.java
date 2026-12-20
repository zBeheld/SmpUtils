package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import me.Beheld.smpUtils.MaceManager;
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
import org.bukkit.inventory.ItemStack;

/**
 * Enforces the mace crafting limit and ritual gate (mirroring MaceLimiter):
 * - crafting a mace is blocked once the registry reaches the configured maximum;
 * - while the ritual is enabled and not yet completed, crafting a mace instead starts the ritual.
 */
public class MaceListener implements Listener {

    private final ConfigManager configManager;
    private final MaceManager maceManager;
    private final BypassManager bypass;

    public MaceListener(ConfigManager configManager, MaceManager maceManager, BypassManager bypass) {
        this.configManager = configManager;
        this.maceManager = maceManager;
        this.bypass = bypass;
    }

    /**
     * Whether this player ignores the mace ban. Note that the mace <em>cap</em> and the ritual are
     * not bypassed: both guard a server-wide count of how many maces exist, which one player being
     * excused should not be able to inflate.
     */
    private boolean bypassesMaceBan(Player player) {
        return bypass.has(player, BypassType.RESTRICTIONS);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCraftItem(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getRecipe() == null) return;

        ItemStack result = event.getRecipe().getResult();
        if (result.getType() != Material.MACE) return;

        // Maces banned outright — never allow crafting one.
        if (configManager.isMaceBanned() && !bypassesMaceBan(player)) {
            event.setCancelled(true);
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 0f);
            player.sendMessage(Component.text("Maces are banned on this server.", NamedTextColor.RED));
            return;
        }

        // Max maces — block crafting once the registry reaches the cap (-1 = unlimited)
        int max = configManager.getMaceMaxMaces();
        if (max != -1 && maceManager.getTotalMaces() >= max) {
            event.setCancelled(true);
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 0f);
            player.sendMessage(Component.text("The maximum number of maces has been reached.", NamedTextColor.RED));
            return;
        }

        // Always cancel the vanilla craft and hand out the mace ourselves, so every mace is counted
        // toward the registry. (The previous equip-scan only ever counted the first mace a player
        // held, so maces beyond the first slipped past the limit.)
        event.setCancelled(true);

        // Ritual gate — EVERY mace must be earned through a ritual while the ritual is enabled,
        // not just the first one.
        if (configManager.isMaceRitualEnabled()) {
            if (maceManager.isRitualInProgress()) {
                player.sendMessage(Component.text("A mace ritual is already in progress.", NamedTextColor.RED));
                return;
            }
            consumeMaceCost(player);
            maceManager.startRitual(player); // counts + drops the mace when the ritual completes
        } else {
            // Ritual disabled, under the cap — give one mace and count it.
            consumeMaceCost(player);
            player.getWorld().dropItemNaturally(player.getLocation(), new ItemStack(Material.MACE));
            maceManager.incrementMaceCount();
        }
    }

    /** Closes the crafting table (returning grid items to the inventory) then removes one mace's cost. */
    private void consumeMaceCost(Player player) {
        player.closeInventory();
        player.getInventory().removeItem(new ItemStack(Material.HEAVY_CORE, 1));
        player.getInventory().removeItem(new ItemStack(Material.BREEZE_ROD, 1));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCrafterCraft(CrafterCraftEvent event) {
        // Crafters cannot perform the ritual or be tracked, so maces can't be auto-crafted
        if (event.getResult().getType() == Material.MACE) {
            event.setCancelled(true);
        }
    }

    /** Blocks attacking with a mace while maces are banned. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttackWithMace(org.bukkit.event.entity.EntityDamageByEntityEvent event) {
        if (!configManager.isMaceBanned()) return;
        if (!(event.getDamager() instanceof Player player)) return;
        if (bypassesMaceBan(player)) return;
        if (player.getInventory().getItemInMainHand().getType() != Material.MACE) return;
        event.setCancelled(true);
        player.sendMessage(Component.text("Maces are banned on this server.", NamedTextColor.RED));
    }

    /** Blocks picking up a mace from the ground while maces are banned. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickupMace(org.bukkit.event.entity.EntityPickupItemEvent event) {
        if (!configManager.isMaceBanned()) return;
        if (event.getEntity() instanceof Player picker && bypassesMaceBan(picker)) return;
        if (event.getItem().getItemStack().getType() == Material.MACE) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        // Show the ritual boss bar to players who join mid-ritual
        maceManager.addRitualViewer(event.getPlayer());
    }
}
