package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * AFK protection: players who stay still (or type "afk") become AFK and take no damage.
 * Only constructed/registered when afk-protection-enabled is true.
 */
public class AfkListener implements Listener {

    private static final Set<UUID> afkPlayers = new HashSet<>();
    private final Map<UUID, Location> lastLocations = new HashMap<>();
    private final Map<UUID, Integer> stationaryTicks = new HashMap<>();

    private final ConfigManager configManager;

    public AfkListener(ConfigManager configManager) {
        this.configManager = configManager;
        startStationaryTask();
    }

    public static boolean isAfk(UUID uuid) {
        return afkPlayers.contains(uuid);
    }

    private void startStationaryTask() {
        JavaPlugin plugin = JavaPlugin.getProvidingPlugin(AfkListener.class);
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!configManager.isAfkProtectionEnabled()) {
                    // Disabled at runtime - drop any lingering AFK state so nobody stays protected
                    if (!afkPlayers.isEmpty()) afkPlayers.clear();
                    return;
                }
                for (Player player : Bukkit.getOnlinePlayers()) {
                    UUID uuid = player.getUniqueId();
                    Location current = player.getLocation();
                    Location last = lastLocations.get(uuid);

                    if (last != null && sameBlock(last, current)) {
                        int ticks = stationaryTicks.getOrDefault(uuid, 0) + 1;
                        stationaryTicks.put(uuid, ticks);
                        // The stationary task runs once per second, so the threshold is in seconds.
                        if (ticks >= configManager.getAfkProtectionSeconds() && !afkPlayers.contains(uuid)) {
                            afkPlayers.add(uuid);
                            player.sendMessage(Component.text("You are now AFK.", NamedTextColor.GRAY));
                        }
                    } else {
                        stationaryTicks.put(uuid, 0);
                        afkPlayers.remove(uuid);
                    }

                    lastLocations.put(uuid, current);
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        if (!configManager.isAfkProtectionEnabled()) return;
        if (!event.getMessage().equalsIgnoreCase("afk")) return;
        event.setCancelled(true);

        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        Location typedAt = player.getLocation();
        JavaPlugin plugin = JavaPlugin.getProvidingPlugin(AfkListener.class);

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (sameBlock(typedAt, player.getLocation())) {
                afkPlayers.add(uuid);
                player.sendMessage(Component.text("You are now AFK.", NamedTextColor.GRAY));
            } else {
                player.sendMessage(Component.text("You moved, so AFK cancelled.", NamedTextColor.GRAY));
            }
        }, 10L);
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (!configManager.isAfkProtectionEnabled()) return;
        if (event.getEntity() instanceof Player player && afkPlayers.contains(player.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        afkPlayers.remove(uuid);
        lastLocations.remove(uuid);
        stationaryTicks.remove(uuid);
    }

    private boolean sameBlock(Location a, Location b) {
        return a.getWorld() == b.getWorld()
                && a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }
}
