package me.Beheld.smpUtils.economy;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.SmpUtils;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The single source of truth for player balances.
 *
 * <p>SmpUtils provides its own economy rather than relying on an external one: Vault is only a
 * service bridge and supplies no money of its own. Balances are kept in memory and persisted to
 * {@code economy.yml} in the plugin data folder, matching how the rest of the plugin stores state
 * (altars.yml, mace_data.yml, item_limits.yml). A thin {@link VaultEconomyProvider} adapter exposes
 * this manager to other plugins through Vault; the auction house and tab list talk to this class
 * directly.</p>
 *
 * <p>All mutation happens on the main thread (GUI clicks, commands, kill events). Disk writes are
 * debounced onto an async task so transactions never hitch the server.</p>
 */
public class EconomyManager {

    private final SmpUtils plugin;
    private final ConfigManager configManager;
    private final File file;

    // uuid -> balance. ConcurrentHashMap so the async saver can snapshot safely.
    private final Map<UUID, Double> balances = new ConcurrentHashMap<>();

    private final DecimalFormat amountFormat = new DecimalFormat("#,##0.00");
    private volatile boolean dirty = false;

    public EconomyManager(SmpUtils plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.file = new File(plugin.getDataFolder(), "economy.yml");
        load();
        // Periodic flush so balances survive a hard crash without saving on every single mutation.
        plugin.getServer().getScheduler().runTaskTimerAsynchronously(plugin, this::flush, 1200L, 1200L);
    }

    // ── Persistence ────────────────────────────────────────────

    private void load() {
        if (!file.exists()) return;
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        if (config.isConfigurationSection("balances")) {
            for (String key : config.getConfigurationSection("balances").getKeys(false)) {
                try {
                    balances.put(UUID.fromString(key), config.getDouble("balances." + key));
                } catch (IllegalArgumentException ignored) {
                    // Skip malformed UUID keys rather than aborting the whole load.
                }
            }
        }
    }

    /** Writes the current balances to disk if anything changed since the last flush. */
    public void flush() {
        if (!dirty) return;
        dirty = false;
        YamlConfiguration out = new YamlConfiguration();
        for (Map.Entry<UUID, Double> entry : balances.entrySet()) {
            out.set("balances." + entry.getKey(), entry.getValue());
        }
        try {
            out.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save economy.yml: " + e.getMessage());
            dirty = true; // retry on the next flush
        }
    }

    /** Synchronous save for shutdown - runs on the main thread during onDisable. */
    public void saveNow() {
        dirty = true;
        flush();
    }

    // ── Balance access ─────────────────────────────────────────

    public double getBalance(UUID playerId) {
        return balances.getOrDefault(playerId, configManager.getStartingBalance());
    }

    public double getBalance(OfflinePlayer player) {
        return getBalance(player.getUniqueId());
    }

    /**
     * Ensures an account row exists. New players are seeded with the configured starting balance the
     * first time they are seen (join or any transaction).
     */
    public void ensureAccount(UUID playerId) {
        balances.computeIfAbsent(playerId, id -> {
            dirty = true;
            return configManager.getStartingBalance();
        });
    }

    public boolean has(UUID playerId, double amount) {
        return getBalance(playerId) >= amount;
    }

    public boolean has(OfflinePlayer player, double amount) {
        return has(player.getUniqueId(), amount);
    }

    /** Adds {@code amount} (must be >= 0). Returns the new balance. */
    public double deposit(UUID playerId, double amount) {
        if (amount < 0) return getBalance(playerId);
        double updated = getBalance(playerId) + amount;
        set(playerId, updated);
        return updated;
    }

    /**
     * Removes {@code amount} if the player can afford it. Returns true on success, false if the
     * balance is insufficient (in which case nothing changes).
     */
    public boolean withdraw(UUID playerId, double amount) {
        if (amount < 0) return false;
        double current = getBalance(playerId);
        if (current < amount) return false;
        set(playerId, current - amount);
        return true;
    }

    /** Overwrites the balance, clamped to a non-negative value. */
    public void set(UUID playerId, double amount) {
        balances.put(playerId, Math.max(0.0, amount));
        dirty = true;
    }

    // ── Formatting ─────────────────────────────────────────────

    /** Formats an amount with the configured currency symbol, e.g. {@code $1,250.00}. */
    public String format(double amount) {
        return configManager.getCurrencySymbol() + amountFormat.format(amount);
    }
}
