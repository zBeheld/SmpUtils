package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.CombatLogNpcManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;

/**
 * Runtime behaviour for the combat-log villager (see {@link CombatLogNpcManager}):
 * <ul>
 *   <li>killing one marks its owner to die on their next login,</li>
 *   <li>logging back in before it dies removes it and voids the punishment,</li>
 *   <li>right-clicking one does nothing - it is a marker, not a trader.</li>
 * </ul>
 */
public class CombatLogNpcListener implements Listener {

    private final JavaPlugin plugin;
    private final CombatLogNpcManager npcs;

    public CombatLogNpcListener(JavaPlugin plugin, CombatLogNpcManager npcs) {
        this.plugin = plugin;
        this.npcs = npcs;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onNpcDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Villager villager)) return;
        if (!npcs.isTaggedNpc(villager)) return;

        // It is a stand-in, not a real villager: no xp, no trades, no drops.
        event.getDrops().clear();
        event.setDroppedExp(0);

        // Only a villager we still track can punish anyone. An untracked one has already expired
        // or been settled, so killing it does nothing.
        UUID owner = npcs.ownerOf(villager);
        if (owner == null) return;
        npcs.onNpcKilled(villager, owner);

        OfflinePlayer offline = Bukkit.getOfflinePlayer(owner);
        String name = offline.getName() != null ? offline.getName() : "A combat logger";

        // If they happen to be online (rejoined this tick, or another plugin moved them), settle it now.
        Player online = Bukkit.getPlayer(owner);
        if (online != null && online.isOnline()) {
            npcs.clearPendingDeath(owner);
            online.setHealth(0.0);
        }

        Bukkit.broadcast(Component.text(name, NamedTextColor.YELLOW)
                .append(Component.text("'s combat-log villager was killed, and their gear dropped.",
                        NamedTextColor.RED)));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();

        if (npcs.hasPendingDeath(id)) {
            npcs.clearPendingDeath(id);
            // One tick later, so the join finishes before the death is processed.
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                player.setHealth(0.0);
                player.sendMessage(Component.text(
                        "You were killed: your combat-log villager was slain while you were away.",
                        NamedTextColor.RED));
            });
            return;
        }

        // Came back before anyone killed it - the villager goes away and the gear comes back.
        if (npcs.reclaimFor(player)) {
            player.sendMessage(Component.text(
                    "You made it back before your combat-log villager was killed. Gear returned.",
                    NamedTextColor.GREEN));
            return;
        }

        // Its timer ran out un-killed, so the gear it was holding is owed back.
        if (npcs.payOutPendingReturn(player)) {
            player.sendMessage(Component.text(
                    "Your combat-log villager expired un-killed. Gear returned.", NamedTextColor.GREEN));
        }
    }

    /** These villagers have no profession, but block the interaction outright so no GUI can open. */
    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof Villager villager && npcs.isTaggedNpc(villager)) {
            event.setCancelled(true);
        }
    }
}
