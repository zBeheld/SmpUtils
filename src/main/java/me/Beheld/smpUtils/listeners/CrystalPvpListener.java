package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Disables "crystal PvP" - end crystal and respawn anchor explosion damage to players - while
 * preserving all other functionality. Only active when crystal PvP is toggled off in the config.
 * Ported from the CrystalPvPDisabler reference plugin.
 */
public class CrystalPvpListener implements Listener {

    private static final long INTERACTION_COOLDOWN = 5000L; // ms
    private static final int ANCHOR_SCAN_RADIUS = 10;

    private final ConfigManager configManager;

    // Players who recently interacted with / were near an exploding respawn anchor
    private final Map<UUID, Long> recentAnchorInteraction = new HashMap<>();

    public CrystalPvpListener(ConfigManager configManager) {
        this.configManager = configManager;
    }

    private boolean disabled() {
        return !configManager.isCrystalPvpEnabled();
    }

    // Track respawn anchor interactions so anchor explosion damage can be cancelled
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (!disabled()) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block != null && block.getType() == Material.RESPAWN_ANCHOR) {
            recentAnchorInteraction.put(event.getPlayer().getUniqueId(), System.currentTimeMillis());
        }
    }

    // When a respawn anchor explodes, flag nearby players
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (!disabled()) return;
        if (event.getBlock().getType() != Material.RESPAWN_ANCHOR) return;
        long now = System.currentTimeMillis();
        for (Player player : event.getBlock().getLocation().getNearbyPlayers(ANCHOR_SCAN_RADIUS)) {
            recentAnchorInteraction.put(player.getUniqueId(), now);
        }
    }

    // Direct end crystal hit on a player
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!disabled()) return;
        if (event.getEntity() instanceof Player && event.getDamager().getType() == EntityType.END_CRYSTAL) {
            event.setCancelled(true);
        }
    }

    // Explosion damage from crystals / respawn anchors
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageEvent event) {
        if (!disabled()) return;
        if (!(event.getEntity() instanceof Player player)) return;

        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause != EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                && cause != EntityDamageEvent.DamageCause.ENTITY_EXPLOSION) {
            return;
        }

        Long lastInteraction = recentAnchorInteraction.get(player.getUniqueId());
        if (lastInteraction != null && System.currentTimeMillis() - lastInteraction < INTERACTION_COOLDOWN) {
            event.setCancelled(true);
            return;
        }

        if (isNearbyRespawnAnchor(player)) {
            event.setCancelled(true);
        }
    }

    private boolean isNearbyRespawnAnchor(Player player) {
        int r = ANCHOR_SCAN_RADIUS;
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.sqrt(x * x + y * y + z * z) > r) continue;
                    try {
                        if (player.getLocation().clone().add(x, y, z).getBlock().getType() == Material.RESPAWN_ANCHOR) {
                            return true;
                        }
                    } catch (Exception ignored) {
                        // Ignore chunk/edge access issues
                    }
                }
            }
        }
        return false;
    }
}
