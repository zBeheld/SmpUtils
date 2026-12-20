package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import org.bukkit.Effect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * When enabled, a cobweb a player places rots away after a configurable delay, so webs can't be
 * used to permanently wall off an area.
 *
 * <p>Only <em>player-placed</em> webs decay — this hooks {@link BlockPlaceEvent}, so naturally
 * generated cobwebs (mineshafts, woodland mansions) are never touched. Checks the config live so
 * the GUI toggle takes effect without a restart.</p>
 */
public class CobwebDecayListener implements Listener {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;

    public CobwebDecayListener(JavaPlugin plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!configManager.isCobwebDecayEnabled()) return;
        Block placed = event.getBlockPlaced();
        if (placed.getType() != Material.COBWEB) return;

        long delayTicks = Math.max(1, configManager.getCobwebDecaySeconds()) * 20L;
        Location location = placed.getLocation();
        BlockData data = placed.getBlockData().clone();

        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Block current = location.getBlock();
            // Re-check the type: the web may have been mined, or replaced by something else, and we
            // must never delete whatever took its place.
            if (current.getType() != Material.COBWEB) return;
            current.setType(Material.AIR, false);
            World world = location.getWorld();
            if (world != null) {
                world.playEffect(location, Effect.STEP_SOUND, data); // standard "block broke" puff
            }
        }, delayTicks);
    }
}
