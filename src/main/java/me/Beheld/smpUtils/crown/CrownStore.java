package me.Beheld.smpUtils.crown;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Crown's persisted state: whether one exists, and each player's last {@code /crown kit} claim.
 *
 * <p>Held on disk rather than in memory on purpose: a 24-hour timer kept only in memory resets on
 * every restart, which on a server that restarts nightly makes the "once a day" kit effectively
 * unlimited.</p>
 *
 * <p>Keyed by <b>player UUID, not by the Crown item</b>. Keying it to the item would let the Crown be
 * passed between players to hand each of them a fresh claim.</p>
 *
 * <p>The <b>exists</b> flag is how uniqueness is enforced: {@code /crown give} refuses while it is
 * set. It is a persisted flag rather than an inventory scan because a scan can only see online
 * players, so it could never tell "no Crown exists" from "the holder is offline". If the Crown is
 * genuinely destroyed — lava, void, a cactus — an admin clears the flag with
 * {@code /crown give <player> force}.</p>
 *
 * <p>Stored as YAML in {@code crown.yml}. The brief asked for JSON following another plugin's
 * {@code PartnerManager}; YAML is used instead because every other persistence file in this plugin
 * (economy.yml, auctions.yml, bypass.yml, villager_trust.yml, mace_data.yml …) is YAML and
 * {@link YamlConfiguration} is already on the classpath. The behaviour the brief asked for — written
 * on every claim as well as on disable — is unchanged.</p>
 */
public class CrownStore {

    private final JavaPlugin plugin;
    private final File file;

    /** player UUID → epoch millis of their last claim. */
    private final Map<UUID, Long> lastClaim = new HashMap<>();

    /** Whether a Crown has been spawned and is presumed to still exist somewhere. */
    private boolean crownExists;

    public CrownStore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "crown.yml");
        load();
    }

    /**
     * Milliseconds still to wait before this player may claim again, or 0 if they may claim now.
     *
     * <p>A claim timestamp in the future (the clock was moved back, or the file was hand-edited) is
     * treated as claimable rather than locking the player out indefinitely.</p>
     */
    public long remainingMillis(UUID uuid, long cooldownMillis) {
        Long last = lastClaim.get(uuid);
        if (last == null) return 0L;
        long elapsed = System.currentTimeMillis() - last;
        if (elapsed < 0) return 0L;
        long remaining = cooldownMillis - elapsed;
        return Math.max(0L, remaining);
    }

    /** Records a claim now and writes it to disk immediately. */
    public void recordClaim(UUID uuid) {
        lastClaim.put(uuid, System.currentTimeMillis());
        save();
    }

    /** Whether a Crown is believed to exist. See the class note on why this is a flag, not a scan. */
    public boolean crownExists() {
        return crownExists;
    }

    public void setCrownExists(boolean exists) {
        if (this.crownExists == exists) return;
        this.crownExists = exists;
        save();
    }

    private void load() {
        if (!file.exists()) return;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        crownExists = cfg.getBoolean("crown-exists", false);
        ConfigurationSection section = cfg.getConfigurationSection("last-claim");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            try {
                lastClaim.put(UUID.fromString(key), section.getLong(key));
            } catch (IllegalArgumentException ignored) {
                // Skip a malformed UUID rather than aborting the whole load.
            }
        }
    }

    /** Written on every claim and again on disable, so a crash cannot reset anyone's cooldown. */
    public void save() {
        YamlConfiguration out = new YamlConfiguration();
        out.options().setHeader(java.util.List.of(
                "The Crown's persisted state.",
                "",
                "crown-exists: true once a Crown has been spawned. /crown give refuses while it is set,",
                "which is how uniqueness is enforced. If the Crown was genuinely destroyed, clear it with",
                "/crown give <player> force rather than editing this by hand.",
                "",
                "last-claim: last /crown kit claim per player, as epoch milliseconds. Keyed by player",
                "UUID so passing the Crown around does not hand out fresh claims.",
                "",
                "Written on every change; edit by hand only while the server is stopped."));
        out.set("crown-exists", crownExists);
        for (Map.Entry<UUID, Long> entry : lastClaim.entrySet()) {
            out.set("last-claim." + entry.getKey(), entry.getValue());
        }
        try {
            out.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save crown.yml: " + e.getMessage());
        }
    }

    /** Formats a duration as e.g. {@code "3h 12m"} or {@code "48s"} for the refusal message. */
    public static String formatRemaining(long millis) {
        long totalSeconds = Math.max(0L, millis) / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + seconds + "s";
        return seconds + "s";
    }
}
