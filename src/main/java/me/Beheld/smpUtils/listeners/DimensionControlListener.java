package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerPortalEvent;

/**
 * Blocks travel into a closed dimension by cancelling the relevant portal events
 * (ported from the DimensionControl reference plugin). Reads the config live, so the GUI
 * toggle takes effect immediately.
 */
public class DimensionControlListener implements Listener {

    private final ConfigManager configManager;
    private final BypassManager bypass;

    public DimensionControlListener(ConfigManager configManager, BypassManager bypass) {
        this.configManager = configManager;
        this.bypass = bypass;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerPortal(PlayerPortalEvent event) {
        if (bypass.has(event.getPlayer(), BypassType.DIMENSIONS)) return;
        World.Environment env = targetEnvironment(event.getTo());
        if (env == World.Environment.THE_END && !configManager.isEndOpen()) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(Component.text("The End is currently closed!", NamedTextColor.RED));
        } else if (env == World.Environment.NETHER && !configManager.isNetherOpen()) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(Component.text("The Nether is currently closed!", NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent event) {
        World.Environment env = targetEnvironment(event.getTo());
        if ((env == World.Environment.THE_END && !configManager.isEndOpen())
                || (env == World.Environment.NETHER && !configManager.isNetherOpen())) {
            event.setCancelled(true);
        }
    }

    private World.Environment targetEnvironment(Location to) {
        if (to == null || to.getWorld() == null) return null;
        return to.getWorld().getEnvironment();
    }
}
