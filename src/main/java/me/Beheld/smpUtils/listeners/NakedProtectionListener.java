package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Naked protection: players with no armour take no PvP damage - until they attack someone while
 * naked, at which point they permanently lose protection (until death/respawn).
 * Only constructed/registered when naked-protection-enabled is true.
 */
public class NakedProtectionListener implements Listener {

    private final Set<UUID> lostProtection = new HashSet<>();

    private final ConfigManager configManager;

    public NakedProtectionListener(ConfigManager configManager) {
        this.configManager = configManager;
    }

    @EventHandler
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        // Resolve the true attacker through projectiles
        Player attacker = null;
        if (event.getDamager() instanceof Player player) {
            attacker = player;
        } else if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            attacker = shooter;
        }

        // Protect a naked victim that still has its protection
        if (event.getEntity() instanceof Player victim
                && isNaked(victim)
                && !lostProtection.contains(victim.getUniqueId())
                && configManager.isNakedProtectionEnabled()) {
            event.setCancelled(true);
        }

        // A naked attacker loses its protection
        if (attacker != null
                && isNaked(attacker)
                && !lostProtection.contains(attacker.getUniqueId())
                && configManager.isNakedProtectionEnabled()) {
            lostProtection.add(attacker.getUniqueId());
            attacker.sendMessage(Component.text(
                    "You attacked while naked, so your protection is gone.", NamedTextColor.RED));
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        lostProtection.remove(event.getEntity().getUniqueId());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        lostProtection.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lostProtection.remove(event.getPlayer().getUniqueId());
    }

    private boolean isNaked(Player player) {
        for (ItemStack piece : player.getInventory().getArmorContents()) {
            if (piece != null && piece.getType() != Material.AIR) {
                return false;
            }
        }
        return true;
    }
}
