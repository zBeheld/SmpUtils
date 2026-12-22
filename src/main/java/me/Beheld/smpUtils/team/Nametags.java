package me.Beheld.smpUtils.team;

import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/**
 * Puts each team's tag above its members' heads. Nametag prefixes can only come from vanilla
 * scoreboard teams, so every SmpUtils team gets a matching one on the main scoreboard, named
 * {@value #PREFIX} + team id. Only those are ever touched: a player another plugin already put in
 * one of its own scoreboard teams is left there. Driven by {@link TabNames}, once a second.
 *
 * <p>The scoreboard team's colour also colours the player's name above their head and any glowing
 * outline. Friendly fire stays on at the scoreboard level so {@link TeamService} keeps deciding it.</p>
 */
final class Nametags {

    static final String PREFIX = "smputils_t";

    private final ConfigManager config;
    private final TeamService teams;

    Nametags(ConfigManager config, TeamService teams) {
        this.config = config;
        this.teams = teams;
    }

    private static Scoreboard board() {
        return Bukkit.getScoreboardManager().getMainScoreboard();
    }

    private static boolean ours(org.bukkit.scoreboard.Team sb) {
        return sb != null && sb.getName().startsWith(PREFIX);
    }

    void update(Player player) {
        Scoreboard board = board();
        String entry = player.getName();
        org.bukkit.scoreboard.Team current = board.getEntryTeam(entry);
        if (current != null && !ours(current)) return;            // another plugin's: hands off

        Team team = config.isTeamsEnabled() && config.isTeamNametagsEnabled() ? teams.teamOf(player) : null;
        if (team == null) {
            if (current != null) current.removeEntry(entry);
            return;
        }

        String name = PREFIX + team.id();
        org.bukkit.scoreboard.Team sb = board.getTeam(name);
        if (sb == null) {
            sb = board.registerNewTeam(name);
            sb.setAllowFriendlyFire(true);
            sb.setCanSeeFriendlyInvisibles(false);                 // no change to invisibility
        }
        Component prefix = team.tag().append(Component.space());
        if (!prefix.equals(sb.prefix())) sb.prefix(prefix);
        if (!sb.hasColor() || sb.color() != team.color()) sb.color(team.color());   // color() throws until set
        if (current == null || !current.getName().equals(name)) {  // wrappers are new each lookup: compare names
            if (current != null) current.removeEntry(entry);
            sb.addEntry(entry);
        }
    }

    void remove(Player player) {
        org.bukkit.scoreboard.Team current = board().getEntryTeam(player.getName());
        if (ours(current)) current.removeEntry(player.getName());
    }

    /** Unregisters our scoreboard teams that are empty or whose team was disbanded. */
    void prune() {
        Set<String> live = new HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            org.bukkit.scoreboard.Team sb = board().getEntryTeam(p.getName());
            if (ours(sb)) live.add(sb.getName());
        }
        for (org.bukkit.scoreboard.Team sb : new ArrayList<>(board().getTeams())) {
            if (ours(sb) && !live.contains(sb.getName())) sb.unregister();
        }
    }

    /**
     * The main scoreboard is saved with the world, so ours are removed on start and stop: nothing
     * is left behind if the plugin is removed, and a crash can't leave stale tags.
     */
    void clearLeftovers() {
        for (org.bukkit.scoreboard.Team sb : new ArrayList<>(board().getTeams())) {
            if (ours(sb)) sb.unregister();
        }
    }
}
