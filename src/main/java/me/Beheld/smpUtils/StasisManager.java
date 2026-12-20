package me.Beheld.smpUtils;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.EnderPearl;
import org.bukkit.scheduler.BukkitTask;

/**
 * Bans ender-pearl stasis chambers: when enabled, any ender pearl that has been alive longer than
 * {@link #MAX_PEARL_TICKS} (30 seconds) is removed. A stasis chamber keeps a thrown pearl suspended
 * indefinitely so it can be released later to teleport the thrower back; culling old pearls breaks
 * that. Checks the config live, so the GUI toggle takes effect without a restart.
 */
public class StasisManager {

    /** Pearls older than this are culled (30 seconds × 20 ticks). */
    private static final int MAX_PEARL_TICKS = 600;

    private final SmpUtils plugin;
    private final ConfigManager configManager;
    private BukkitTask task;

    public StasisManager(SmpUtils plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        start();
    }

    private void start() {
        // Once a second is plenty — a pearl is removed within ~1s of crossing the 30s mark.
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::cull, 20L, 20L);
    }

    private void cull() {
        if (!configManager.isBanStasis()) return;
        for (World world : Bukkit.getWorlds()) {
            for (EnderPearl pearl : world.getEntitiesByClass(EnderPearl.class)) {
                if (pearl.getTicksLived() > MAX_PEARL_TICKS) {
                    pearl.remove();
                }
            }
        }
    }

    public void cleanup() {
        if (task != null) {
            task.cancel();
        }
    }
}
