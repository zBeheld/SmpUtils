package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.GoldenHead;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.plugin.Plugin;

/**
 * Plays a burp after a Golden Head is eaten. The Regeneration / Absorption buffs are applied
 * automatically by the item's CONSUMABLE data component (see {@link GoldenHead}).
 */
public class GoldenHeadListener implements Listener {

    private final Plugin plugin;

    public GoldenHeadListener(Plugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent event) {
        if (!GoldenHead.isGoldenHead(plugin, event.getItem())) return;
        Player player = event.getPlayer();
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_BURP, 0.5f, 1.5f);
    }
}
