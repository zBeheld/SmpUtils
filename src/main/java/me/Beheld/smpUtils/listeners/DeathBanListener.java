package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Bans players on death while the death-ban rule is enabled.
 */
public class DeathBanListener implements Listener {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final BypassManager bypass;

    public DeathBanListener(JavaPlugin plugin, ConfigManager configManager, BypassManager bypass) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.bypass = bypass;
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!configManager.isDeathBanEnabled()) return;

        Player player = event.getEntity();
        if (bypass.has(player, BypassType.DEATH_BAN)) return;
        String reason = "You died while death ban is active.";
        Bukkit.getBanList(BanList.Type.NAME).addBan(player.getName(), reason, null, "SmpUtils");

        // Kick on the next tick so the death is fully processed first
        Bukkit.getScheduler().runTask(plugin, () ->
                player.kick(Component.text(reason, NamedTextColor.RED)));
    }
}
