package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.CombatLogNpcManager;
import me.Beheld.smpUtils.CombatManager;
import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

public class CombatLogListener implements Listener {

    private final CombatManager combatManager;
    private final ConfigManager configManager;
    private final CombatLogNpcManager npcManager;

    public CombatLogListener(CombatManager combatManager, ConfigManager configManager,
                             CombatLogNpcManager npcManager) {
        this.combatManager = combatManager;
        this.configManager = configManager;
        this.npcManager = npcManager;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();

        if (!combatManager.isInCombat(player)) return;

        combatManager.removeFromCombat(player);

        String punishment = configManager.getCombatLogPunishment();
        if (punishment.equals("NOTHING")) return; // tagged, but punishment disabled

        // VILLAGER hands the whole inventory to the stand-in instead of dropping it: the gear must
        // only reach the ground if somebody actually kills the villager, otherwise there is nothing
        // to fight over and the villager is a formality.
        if (punishment.equals("VILLAGER")) {
            npcManager.spawnFor(player); // snapshots and clears the inventory itself
            Bukkit.broadcast(Component.text()
                    .append(Component.text(player.getName(), NamedTextColor.YELLOW))
                    .append(Component.text(" combat logged! Their gear is on the villager they left behind.",
                            NamedTextColor.RED))
                    .build());
            return;
        }

        // KILL and DROP_ITEMS both drop the player's inventory; KILL additionally kills them.
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType().isAir()) continue;

            // Drop with slight random scatter, like a normal death
            Item dropped = player.getWorld().dropItem(player.getLocation(), item);
            Vector velocity = new Vector(
                    ThreadLocalRandom.current().nextDouble(-0.3, 0.3),
                    0.2,
                    ThreadLocalRandom.current().nextDouble(-0.3, 0.3)
            );
            dropped.setVelocity(velocity);
            // Short pickup delay, like a normal death drop. NB: do NOT use 6000 (5 min) here -
            // vanilla items also despawn after 6000 ticks, so a 5-minute pickup delay means the
            // item despawns the instant it becomes pickable and can never actually be collected.
            dropped.setPickupDelay(10);
        }

        // Clear inventory so items don't persist
        player.getInventory().clear();

        // Kill the player (KILL punishment only)
        if (punishment.equals("KILL")) {
            player.setHealth(0.0);
        }

        // Broadcast combat log message
        Bukkit.broadcast(Component.text()
                .append(Component.text(player.getName(), NamedTextColor.YELLOW))
                .append(Component.text(" combat logged!", NamedTextColor.RED))
                .build());
    }
}
