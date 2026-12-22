package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.WorldRules;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Keeps each player's locator bar in step with the dimension they are in, so it can be enabled in
 * (say) the Nether and End but not the Overworld.
 *
 * <p>The bar is delivered through per-player waypoint attributes, which do not update themselves
 * when a player changes dimension - hence re-applying on join, world change and respawn. Respawn
 * needs a one-tick delay because the player's world is only settled after the event.</p>
 */
public class LocatorBarListener implements Listener {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;

    public LocatorBarListener(JavaPlugin plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        WorldRules.applyLocatorBar(configManager, event.getPlayer());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        WorldRules.applyLocatorBar(configManager, event.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        // Respawning out of the End does not fire PlayerChangedWorldEvent, so handle it here - one
        // tick later, once the destination world has actually been applied to the player.
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) WorldRules.applyLocatorBar(configManager, player);
        });
    }
}
