package me.Beheld.smpUtils.api;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.team.Team;
import me.Beheld.smpUtils.team.TeamService;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Public, read-only API for asking which team a player is on.
 *
 * <p>Registered in Bukkit's services manager, like {@link PvpService}, so other plugins can use it
 * without a compile-time dependency on SmpUtils:</p>
 *
 * <pre>{@code
 * RegisteredServiceProvider<TeamsApi> rsp =
 *         Bukkit.getServicesManager().getRegistration(TeamsApi.class);
 * if (rsp != null) {
 *     int id = rsp.getProvider().teamIdOf(player);   // -1 when not in a team
 * }
 * }</pre>
 *
 * <p>Teams are identified by their numeric id, which survives a rename; names and colours should
 * be looked up again whenever they are shown rather than cached.</p>
 *
 * <p><b>Read-only on purpose.</b> Nothing here creates, joins or changes a team: those go through
 * {@link TeamService}, which owns the rules for them.</p>
 *
 * <p>Main thread only. Every method returns "no team" while teams are disabled in the config, so a
 * caller never has to check that separately.</p>
 */
public class TeamsApi {

    /** What {@link #teamIdOf(Player)} returns for a player who is not in a team. */
    public static final int NO_TEAM = -1;

    private final ConfigManager config;
    private final TeamService teams;

    public TeamsApi(ConfigManager config, TeamService teams) {
        this.config = config;
        this.teams = teams;
    }

    /** @return true when the team feature is switched on in SmpUtils' config. */
    public boolean enabled() {
        return config.isTeamsEnabled();
    }

    /** @return the id of the player's team, or {@link #NO_TEAM}. */
    public int teamIdOf(Player player) {
        if (!enabled()) return NO_TEAM;
        Team team = teams.teamOf(player);
        return team == null ? NO_TEAM : team.id();
    }

    /** @return the team's current name, or null when no team has that id. */
    public String teamName(int id) {
        Team team = enabled() ? teams.byId(id) : null;
        return team == null ? null : team.name();
    }

    /** @return the team's chosen colour, or null when no team has that id. */
    public NamedTextColor teamColor(int id) {
        Team team = enabled() ? teams.byId(id) : null;
        return team == null ? null : team.color();
    }

    /** @return the team's members who are online right now; empty when no team has that id. */
    public List<Player> onlineMembers(int id) {
        Team team = enabled() ? teams.byId(id) : null;
        return team == null ? List.of() : new ArrayList<>(team.online());
    }

    /** @return true when both teams have added each other as allies, and alliances are enabled. */
    public boolean allied(int a, int b) {
        if (!enabled()) return false;
        Team first = teams.byId(a);
        Team second = teams.byId(b);
        return first != null && second != null && teams.allied(first, second);
    }
}
