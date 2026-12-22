package me.Beheld.smpUtils.bypass;

import me.Beheld.smpUtils.ConfigManager;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Who is excused from the plugin's restrictions.
 *
 * <p>Two ways in, so the feature works with or without a permissions plugin:</p>
 * <ul>
 *   <li><b>The bypass list</b> - explicit players in {@code bypass.yml}, managed with
 *       {@code /bypass} or the GUI. Being listed grants <em>every</em> {@link BypassType}.</li>
 *   <li><b>Permissions</b> - {@code smputils.bypass} for everything, or
 *       {@code smputils.bypass.<node>} for one group.</li>
 * </ul>
 *
 * <p>Neither is tied to OP. An op is an administrator, not necessarily someone who should silently
 * ignore the server's own combat rules while playing, so the bypass permissions all default to
 * {@code false} and must be granted deliberately.</p>
 *
 * <p>The master {@code bypass-enabled} toggle switches the whole mechanism off without clearing the
 * list, so a one-off "everyone plays by the rules tonight" does not lose the roster.</p>
 *
 * <p>Names are stored alongside UUIDs purely for display: {@code Bukkit.getOfflinePlayer(uuid)}
 * returns a null name for a player the server has never seen, which would leave the GUI listing
 * blank heads. The UUID is always the identity.</p>
 */
public class BypassManager {

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final File file;

    /** Listed players → their last known name. Concurrent: read from async listeners' threads. */
    private final Map<UUID, String> listed = new ConcurrentHashMap<>();

    public BypassManager(JavaPlugin plugin, ConfigManager config) {
        this.plugin = plugin;
        this.config = config;
        this.file = new File(plugin.getDataFolder(), "bypass.yml");
        load();
    }

    // ── The question every listener asks ───────────────────────

    /**
     * Whether this player should be excused from the given restriction group right now.
     *
     * <p>Null-safe and master-toggle aware, so callers can use it as a plain early-return guard.</p>
     */
    public boolean has(Player player, BypassType type) {
        if (player == null || type == null) return false;
        if (!config.isBypassEnabled()) return false;
        if (listed.containsKey(player.getUniqueId())) return true;      // listed = the lot
        if (player.hasPermission("smputils.bypass")) return true;
        return player.hasPermission(type.permission());
    }

    /**
     * Overload for inventory events, which hand out {@link HumanEntity} rather than
     * {@link Player}. A non-player human (there is no such thing in practice, but the API allows it)
     * is never excused.
     */
    public boolean has(HumanEntity human, BypassType type) {
        return human instanceof Player player && has(player, type);
    }

    // ── The list ───────────────────────────────────────────────

    public boolean isListed(UUID uuid) {
        return uuid != null && listed.containsKey(uuid);
    }

    /** Returns false if the player was already listed. */
    public boolean add(UUID uuid, String name) {
        if (uuid == null) return false;
        if (listed.containsKey(uuid)) return false;
        listed.put(uuid, name == null ? uuid.toString() : name);
        save();
        plugin.getLogger().info("Added " + name + " to the restriction bypass list.");
        return true;
    }

    /** Returns false if the player was not listed to begin with. */
    public boolean remove(UUID uuid) {
        if (uuid == null) return false;
        String name = listed.remove(uuid);
        if (name == null) return false;
        save();
        plugin.getLogger().info("Removed " + name + " from the restriction bypass list.");
        return true;
    }

    /** Listed players in insertion order, UUID → name. Immutable snapshot. */
    public Map<UUID, String> listed() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(listed));
    }

    public int size() {
        return listed.size();
    }

    /** The name to show for a listed player; falls back to the UUID if nothing was ever stored. */
    public String nameOf(UUID uuid) {
        String name = listed.get(uuid);
        return name != null ? name : String.valueOf(uuid);
    }

    /** Keeps the stored display name current when a listed player joins under a new name. */
    public void refreshName(Player player) {
        if (player == null) return;
        String current = player.getName();
        String stored = listed.get(player.getUniqueId());
        if (stored == null || stored.equals(current)) return;
        listed.put(player.getUniqueId(), current);
        save();
    }

    // ── Persistence ────────────────────────────────────────────

    private void load() {
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = cfg.getConfigurationSection("players");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            try {
                listed.put(UUID.fromString(key), section.getString(key, key));
            } catch (IllegalArgumentException ignored) {
                // Skip a malformed UUID rather than aborting the whole load.
            }
        }
    }

    /** Written on every change, not only on shutdown - a crash must not lose the roster. */
    public void save() {
        YamlConfiguration out = new YamlConfiguration();
        out.options().setHeader(java.util.List.of(
                "Players excused from SmpUtils restrictions (cooldowns, item limits, netherite bans and",
                "the rest). Managed with /bypass or the Bypass button in /smputils - edit by hand only",
                "while the server is stopped, since the plugin rewrites this file on every change.",
                "",
                "Being listed here grants every bypass group. For a narrower bypass, grant the",
                "smputils.bypass.<group> permission instead."));
        for (Map.Entry<UUID, String> entry : listed.entrySet()) {
            out.set("players." + entry.getKey(), entry.getValue());
        }
        try {
            out.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save bypass.yml: " + e.getMessage());
        }
    }
}
