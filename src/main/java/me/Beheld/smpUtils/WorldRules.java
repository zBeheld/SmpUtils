package me.Beheld.smpUtils;

import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

/**
 * Applies config-driven rules: one-player-sleep (a per-world gamerule) and the locator bar
 * (per-player waypoint attributes, the same mechanism the LocatorToggle plugin uses).
 */
public final class WorldRules {

    private WorldRules() {
    }

    public static void applyOnePlayerSleep(ConfigManager config) {
        int percentage = config.isOnePlayerSleepEnabled() ? 0 : 100;
        for (World world : Bukkit.getWorlds()) {
            world.setGameRule(GameRule.PLAYERS_SLEEPING_PERCENTAGE, percentage);
        }
    }

    /** Re-applies the locator bar to every online player, respecting their current dimension. */
    public static void applyLocatorBar(final ConfigManager config) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            applyLocatorBar(config, player);
        }
    }

    /**
     * Applies the locator bar to one player based on the dimension they are currently in. Because
     * this is dimension-dependent it has to be re-applied on join, world change and respawn - see
     * {@code LocatorBarListener}.
     */
    public static void applyLocatorBar(final ConfigManager config, final Player player) {
        double range = isLocatorEnabledFor(config, player) ? 60000000.0 : 0.0;
        AttributeInstance receive = player.getAttribute(Attribute.WAYPOINT_RECEIVE_RANGE);
        AttributeInstance transmit = player.getAttribute(Attribute.WAYPOINT_TRANSMIT_RANGE);
        if (receive != null) receive.setBaseValue(range);
        if (transmit != null) transmit.setBaseValue(range);
    }

    /** The master toggle gates everything; the per-dimension flags refine it. */
    private static boolean isLocatorEnabledFor(ConfigManager config, Player player) {
        if (!config.isLocatorBarEnabled()) return false;
        return switch (player.getWorld().getEnvironment()) {
            case NETHER -> config.isLocatorBarNether();
            case THE_END -> config.isLocatorBarEnd();
            default -> config.isLocatorBarOverworld();
        };
    }
}
