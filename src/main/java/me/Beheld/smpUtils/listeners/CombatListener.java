package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.CombatManager;
import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

public class CombatListener implements Listener {

    private final CombatManager combatManager;
    private final ConfigManager configManager;

    public CombatListener(CombatManager combatManager, ConfigManager configManager) {
        this.combatManager = combatManager;
        this.configManager = configManager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;

        Player attacker = null;

        if (event.getDamager() instanceof Player playerAttacker) {
            attacker = playerAttacker;
        } else if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            attacker = shooter;
        }

        if (attacker == null) return;

        // Don't tag for self-damage
        if (attacker.getUniqueId().equals(victim.getUniqueId())) return;

        // If PVP is disabled, cancel the damage
        if (!configManager.isPvpEnabled()) {
            event.setCancelled(true);
            return;
        }

        // Tag both players in combat
        combatManager.tagPlayer(victim, attacker);
        combatManager.tagPlayer(attacker, victim);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        if (!combatManager.isInCombat(player)) return;
        combatManager.removeFromCombat(player);
        player.sendMessage(Component.text("You have been removed from combat.", NamedTextColor.GREEN));
    }
}
