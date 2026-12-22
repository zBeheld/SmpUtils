package me.Beheld.smpUtils.team;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.SmpUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The only place that sets tab-list names: the team's tag (its prefix, or its name if it has none)
 * in its colour, then the player's name, which is yellow while they wear the Crown. Also keeps
 * {@link Nametags} in step. Names are compared once a second, so every way a team
 * can change (including config toggles) shows up without its own hook; packets are only sent when
 * a name actually differs.
 */
public class TabNames implements Listener {

    private static final long INTERVAL_TICKS = 20L;

    private final SmpUtils plugin;
    private final ConfigManager config;
    private final TeamService teams;

    /** The name we last set for each player, so a name another plugin set is never reset. */
    private final Map<UUID, Component> applied = new HashMap<>();
    private final Set<UUID> crowned = new HashSet<>();
    private final Nametags nametags;
    private BukkitTask task;

    public TabNames(SmpUtils plugin, ConfigManager config, TeamService teams) {
        this.plugin = plugin;
        this.config = config;
        this.teams = teams;
        this.nametags = new Nametags(config, teams);
    }

    public void start() {
        nametags.clearLeftovers();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::updateAll, INTERVAL_TICKS, INTERVAL_TICKS);
    }

    /** Refreshes every online player now; teams call this after a name, prefix or colour change. */
    public void updateAll() {
        Bukkit.getOnlinePlayers().forEach(this::update);
        nametags.prune();
    }

    public void stop() {
        if (task != null) task.cancel();
        nametags.clearLeftovers();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (applied.remove(player.getUniqueId()) != null) player.playerListName(null);
        }
    }

    /** Called by the Crown when a player starts or stops showing its yellow name. */
    public void setCrowned(Player player, boolean yellow) {
        UUID id = player.getUniqueId();
        if (yellow ? crowned.add(id) : crowned.remove(id)) update(player);
    }

    public void update(Player player) {
        nametags.update(player);
        UUID id = player.getUniqueId();
        Component wanted = build(player);
        if (wanted == null) {
            // null restores the vanilla name
            if (applied.remove(id) != null) player.playerListName(null);
        } else if (!wanted.equals(applied.put(id, wanted))) {
            player.playerListName(wanted);
        }
    }

    /** The name to show, or null when the vanilla one is right. */
    private Component build(Player player) {
        boolean yellow = crowned.contains(player.getUniqueId());
        Team team = config.isTeamsEnabled() && config.isTeamTabListEnabled() ? teams.teamOf(player) : null;
        if (team == null && !yellow) return null;

        Component name = Component.text(player.getName(), yellow ? NamedTextColor.YELLOW : NamedTextColor.WHITE);
        Component shown = team == null ? name : Component.text()
                .append(team.tag())
                .append(Component.space())
                .append(name)
                .build();
        return shown.decoration(TextDecoration.ITALIC, false);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        update(event.getPlayer());
    }

    /** Respawning can replace the server-side player, so the name is sent again. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            applied.remove(player.getUniqueId());
            update(player);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        applied.remove(event.getPlayer().getUniqueId());
        crowned.remove(event.getPlayer().getUniqueId());
        nametags.remove(event.getPlayer());
    }
}
