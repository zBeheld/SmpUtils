package me.Beheld.smpUtils.team;

import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.SmpUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Friendly-fire protection, team chat, the chat tag, and per-player clean-up. */
public class TeamListener implements Listener {

    private final SmpUtils plugin;
    private final ConfigManager config;
    private final TeamService service;
    private final TeamChests chests;

    public TeamListener(SmpUtils plugin, ConfigManager config, TeamService service, TeamChests chests) {
        this.plugin = plugin;
        this.config = config;
        this.service = service;
        this.chests = chests;
    }

    // LOW, so a cancelled hit never reaches CombatListener (HIGH) and tags two teammates.
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        Player attacker = attacker(event);
        if (attacker == null || attacker.equals(victim)) return;
        String reason = service.protectionReason(attacker, victim);
        if (reason == null) return;
        event.setCancelled(true);
        attacker.sendActionBar(Component.text(reason, NamedTextColor.RED));
    }

    /**
     * The damage source's causing entity covers arrows, TNT, potion clouds and end crystals alike.
     * For a crystal it is whoever set it off, not whoever placed it - so an enemy who detonates your
     * teammate's crystal still hurts you.
     */
    private static Player attacker(EntityDamageByEntityEvent event) {
        if (event.getDamageSource().getCausingEntity() instanceof Player player) return player;
        if (event.getDamager() instanceof Player player) return player;
        return event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter ? shooter : null;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && event.getFinalDamage() > 0) {
            service.cancelTeleport(player.getUniqueId(), "Teleport cancelled because you took damage.");
        }
    }

    // HIGH: the "type a value in chat" prompts of the menus run earlier and cancel the event, so a
    // typed setting is never forwarded to team chat.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!config.isTeamsEnabled()) return;
        Player player = event.getPlayer();
        TeamService.ChatMode mode = service.chatMode(player.getUniqueId());
        if (mode != null) {
            event.setCancelled(true);
            Component message = event.message();
            plugin.getServer().getScheduler().runTask(plugin, () -> service.chat(player, mode, message));
            return;
        }
        Team team = config.isTeamChatPrefixEnabled() ? service.teamOf(player) : null;
        if (team != null) {
            Component tag = team.tag().append(Component.space());
            ChatRenderer original = event.renderer();
            event.renderer((source, name, message, viewer) ->
                    Component.empty().append(tag).append(original.render(source, name, message, viewer)));
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder(false) instanceof TeamChests.Holder holder) chests.onClose(holder);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        service.onJoin(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        service.onQuit(event.getPlayer().getUniqueId());
    }
}
