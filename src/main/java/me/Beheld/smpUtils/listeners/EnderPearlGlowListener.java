package me.Beheld.smpUtils.listeners;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import me.Beheld.smpUtils.ConfigManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * When enabled, throwing an ender pearl makes the thrower glow for 10 seconds. Checks the config
 * live so the GUI toggle takes effect without a restart.
 */
public class EnderPearlGlowListener implements Listener {

    private static final int GLOW_TICKS = 200; // 10 seconds

    private final ConfigManager configManager;

    public EnderPearlGlowListener(ConfigManager configManager) {
        this.configManager = configManager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunchProjectile(PlayerLaunchProjectileEvent event) {
        if (!configManager.isEnderPearlGlowEnabled()) return;
        if (event.getItemStack().getType() != Material.ENDER_PEARL) return;

        Player player = event.getPlayer();
        // Re-apply cleanly (overwrites any shorter glow already running) so it's a full 10s each throw.
        player.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, GLOW_TICKS, 0, false, false, false));
    }
}
