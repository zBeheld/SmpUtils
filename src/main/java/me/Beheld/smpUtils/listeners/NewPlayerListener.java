package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.NewPlayerManager;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * Drives the "New Player Settings" runtime behaviour:
 * <ul>
 *   <li>hands first-time joiners their starter kit, soft-death charges and grace period,</li>
 *   <li>keeps a dying player's inventory while they have soft-death charges,</li>
 *   <li>cancels PvP damage to or from a player who is still inside their grace period.</li>
 * </ul>
 * All state and logic lives in {@link NewPlayerManager}; this class only wires up the events.
 */
public class NewPlayerListener implements Listener {

    private final NewPlayerManager newPlayerManager;

    public NewPlayerListener(NewPlayerManager newPlayerManager) {
        this.newPlayerManager = newPlayerManager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        newPlayerManager.handleJoin(event.getPlayer());
    }

    // MONITOR so death-modifying plugins have already run; we only decide keep-inventory here.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!newPlayerManager.consumeSoftDeath(player)) return;

        // Keep everything: items and XP stay with the player instead of dropping.
        event.setKeepInventory(true);
        event.getDrops().clear();
        event.setKeepLevel(true);
        event.setDroppedExp(0);
    }

    // LOW + ignoreCancelled so this runs before CombatListener (HIGH) tags the players: cancelling
    // here means a grace-protected player is never combat-tagged by the hit either.
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPvpDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;

        Player attacker = null;
        if (event.getDamager() instanceof Player p) {
            attacker = p;
        } else if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            attacker = shooter;
        }
        if (attacker == null) return;
        if (attacker.getUniqueId().equals(victim.getUniqueId())) return; // self-damage isn't PvP

        // A grace period turns the new player's PvP off both ways: they can't be hit, and can't hit.
        if (newPlayerManager.isInGrace(victim) || newPlayerManager.isInGrace(attacker)) {
            event.setCancelled(true);
        }
    }
}
