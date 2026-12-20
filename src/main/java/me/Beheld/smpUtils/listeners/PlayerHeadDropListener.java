package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

/**
 * When enabled, a player drops their own head when they die. Checks the config live so the GUI
 * toggle takes effect without a restart.
 */
public class PlayerHeadDropListener implements Listener {

    private final ConfigManager configManager;

    public PlayerHeadDropListener(ConfigManager configManager) {
        this.configManager = configManager;
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!configManager.isPlayerHeadDropsEnabled()) return;

        // Added to the drop list rather than dropped directly, so anything that clears drops later
        // (keep-inventory, the new-player soft-death handler at MONITOR) suppresses the head too.
        event.getDrops().add(createHead(event.getEntity()));
    }

    /** A player head skinned with the victim's own profile — vanilla names it "<name>'s Head". */
    private ItemStack createHead(Player player) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        meta.setOwningPlayer(player);
        head.setItemMeta(meta);
        return head;
    }
}
