package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import org.bukkit.Material;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/**
 * Caps the damage a player can take from various sources (spear, mace, TNT, fall, arrows,
 * end crystals, respawn anchors). Each cap is read live from config; <b>100 disables that cap
 * entirely</b> (it is not a 100-damage ceiling).
 *
 * <p>The cap applies to the damage <b>actually taken</b> (post-armour), not the raw weapon number,
 * so "mace: 20" means a mace hit can never take more than 20 health however the hit was rolled.</p>
 */
public class DamageLimiterListener implements Listener {

    private static final int ANCHOR_SCAN_RADIUS = 10;

    private final ConfigManager configManager;

    public DamageLimiterListener(ConfigManager configManager) {
        this.configManager = configManager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        String source = resolveSource(event, player);
        if (source == null) return;

        double cap = configManager.getDamageLimit(source);
        // 100 is what the GUI calls "No limit", so it must mean the limiter is OFF rather than a
        // 100-damage (50-heart) ceiling. Without this, a hit big enough to exceed 100 was still
        // scaled back down to it while the menu claimed there was no limit at all.
        if (cap >= 100.0) return;

        double taken = event.getFinalDamage();
        if (taken <= cap) return;

        double raw = event.getDamage();
        if (raw <= 0.0 || taken <= 0.0) return;

        // setDamage() takes the RAW damage and, per its contract, rescales the armour / enchant /
        // resistance modifiers by the same proportion. So setDamage(cap) would cap the number before
        // mitigation and the player would actually take cap * (taken/raw) - a small fraction of the
        // cap against good armour. Scaling the raw value by cap/taken instead lands the damage
        // actually taken exactly on the cap, whatever the armour is.
        event.setDamage(raw * (cap / taken));
    }

    /** Determines which damage-limiter category (if any) applies to this damage event. */
    private String resolveSource(EntityDamageEvent event, Player victim) {
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            Entity damager = byEntity.getDamager();
            if (damager instanceof TNTPrimed) return "tnt";
            if (damager instanceof EnderCrystal) return "crystals";
            if (damager instanceof AbstractArrow) return "arrows";
            if (damager instanceof Player attacker) {
                Material weapon = attacker.getInventory().getItemInMainHand().getType();
                if (weapon == Material.MACE) return "mace";
                if (isSpear(weapon)) return "spear";
            }
            return null;
        }

        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            return "fall";
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION && isNearbyRespawnAnchor(victim)) {
            return "anchors";
        }
        return null;
    }

    private boolean isSpear(Material material) {
        return material.name().endsWith("_SPEAR");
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
