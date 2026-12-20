package me.Beheld.smpUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runs the "New Player Settings" features: a shared starter kit handed to first-time joiners, a
 * per-player pool of "soft death" charges (keep-inventory deaths that count down and are shown on
 * screen), and a per-player PvP-off grace period. When a player's grace period ends, any remaining
 * soft-death charges are stripped too, so both new-player protections expire together.
 *
 * <p>State is persisted to {@code newplayers.yml} in the plugin data folder, matching how the rest
 * of the plugin stores state (economy.yml, altars.yml, item_limits.yml). The starter-kit contents
 * use Bukkit's native {@link ItemStack} config serialization. The presence of a player entry marks
 * them as "seen", so enabling the feature later only affects genuinely new joiners.</p>
 */
public class NewPlayerManager {

    private final SmpUtils plugin;
    private final ConfigManager configManager;
    private final File file;

    /** The shared starter kit. Never contains nulls. */
    private final List<ItemStack> starterKit = new ArrayList<>();

    /** Per-player state. Presence of a key means the player has joined before. */
    private final Map<UUID, PlayerState> states = new HashMap<>();

    private BukkitTask graceTask;

    private static final class PlayerState {
        int charges;
        long graceEnd; // epoch millis when grace ends; 0 = no active grace

        PlayerState(int charges, long graceEnd) {
            this.charges = charges;
            this.graceEnd = graceEnd;
        }
    }

    public NewPlayerManager(SmpUtils plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.file = new File(plugin.getDataFolder(), "newplayers.yml");
        load();
        // Watches for grace periods elapsing on online players so PvP re-enables and soft-death
        // charges are stripped promptly (offline expiry is handled on the next join).
        graceTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickGrace, 20L, 20L);
    }

    // ── Persistence ────────────────────────────────────────────

    private void load() {
        if (!file.exists()) return;
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);

        List<?> kit = config.getList("starter-kit");
        if (kit != null) {
            for (Object o : kit) {
                if (o instanceof ItemStack stack && !stack.getType().isAir()) {
                    starterKit.add(stack);
                }
            }
        }

        if (config.isConfigurationSection("players")) {
            for (String key : config.getConfigurationSection("players").getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    int charges = config.getInt("players." + key + ".charges", 0);
                    long graceEnd = config.getLong("players." + key + ".grace-end", 0L);
                    states.put(uuid, new PlayerState(charges, graceEnd));
                } catch (IllegalArgumentException ignored) {
                    // Skip malformed UUID keys rather than aborting the whole load.
                }
            }
        }
    }

    /** Writes the starter kit and all player state to disk. */
    public void save() {
        YamlConfiguration out = new YamlConfiguration();
        out.set("starter-kit", new ArrayList<>(starterKit));
        for (Map.Entry<UUID, PlayerState> entry : states.entrySet()) {
            String base = "players." + entry.getKey();
            out.set(base + ".charges", entry.getValue().charges);
            out.set(base + ".grace-end", entry.getValue().graceEnd);
        }
        try {
            out.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save newplayers.yml: " + e.getMessage());
        }
    }

    // ── Starter kit ────────────────────────────────────────────

    /** A live, editable snapshot of the starter-kit contents (clones, safe to hand to a GUI). */
    public ItemStack[] getStarterKitContents() {
        ItemStack[] copy = new ItemStack[starterKit.size()];
        for (int i = 0; i < starterKit.size(); i++) copy[i] = starterKit.get(i).clone();
        return copy;
    }

    /** Replaces the starter kit with the non-empty stacks from {@code contents} and persists it. */
    public void setStarterKitContents(ItemStack[] contents) {
        starterKit.clear();
        if (contents != null) {
            for (ItemStack stack : contents) {
                if (stack != null && !stack.getType().isAir()) starterKit.add(stack.clone());
            }
        }
        save();
    }

    public boolean hasStarterKit() {
        return !starterKit.isEmpty();
    }

    // ── Join handling ──────────────────────────────────────────

    /**
     * Called on every join. Only players who have genuinely never logged onto the server before
     * receive the starter kit, their soft-death charges and their grace period; returning players
     * (including everyone who already existed before this feature was added) just get any elapsed
     * grace resolved.
     */
    public void handleJoin(Player player) {
        UUID uuid = player.getUniqueId();
        PlayerState state = states.get(uuid);

        if (state == null) {
            // We've never tracked this player. Only treat them as new if the server itself has never
            // seen them either — hasPlayedBefore() is false only on a genuine first-ever login. Anyone
            // who joined before this feature existed is recorded as seen but granted nothing.
            if (player.hasPlayedBefore()) {
                states.put(uuid, new PlayerState(0, 0L));
                save();
                return;
            }

            // Brand-new player.
            int charges = configManager.getNewPlayerSoftDeathCharges();
            int graceSeconds = configManager.getNewPlayerGraceSeconds();
            long graceEnd = graceSeconds > 0 ? System.currentTimeMillis() + graceSeconds * 1000L : 0L;
            states.put(uuid, new PlayerState(charges, graceEnd));
            save();

            giveStarterKit(player);
            if (charges > 0) {
                player.sendMessage(Component.text("You have ", NamedTextColor.GRAY)
                        .append(Component.text(charges + " soft-death charge" + (charges == 1 ? "" : "s"), NamedTextColor.AQUA))
                        .append(Component.text(" — dying keeps your items until they run out.", NamedTextColor.GRAY)));
            }
            if (graceEnd > 0) {
                player.sendMessage(Component.text("You're protected: PvP is off for you for ", NamedTextColor.GRAY)
                        .append(Component.text(formatTime(graceSeconds), NamedTextColor.GREEN))
                        .append(Component.text(".", NamedTextColor.GRAY)));
            }
            return;
        }

        // Returning player — resolve grace that may have elapsed while they were offline.
        if (state.graceEnd > 0 && System.currentTimeMillis() >= state.graceEnd) {
            expireGrace(player, state);
        }
    }

    private void giveStarterKit(Player player) {
        if (starterKit.isEmpty()) return;
        for (ItemStack stack : starterKit) {
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(stack.clone());
            for (ItemStack leftover : overflow.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        }
        player.sendMessage(Component.text("You received a starter kit!", NamedTextColor.GREEN));
    }

    // ── Soft death ─────────────────────────────────────────────

    /**
     * Consumes a soft-death charge if the player has one. Returns true if the death should keep the
     * player's inventory (a charge was spent), false to let the death drop normally.
     */
    public boolean consumeSoftDeath(Player player) {
        PlayerState state = states.get(player.getUniqueId());
        if (state == null || state.charges <= 0) return false;

        state.charges--;
        save();

        int left = state.charges;
        Component subtitle = left > 0
                ? Component.text(left + " charge" + (left == 1 ? "" : "s") + " left", NamedTextColor.AQUA)
                : Component.text("No charges left — your next death is real", NamedTextColor.RED);
        player.showTitle(Title.title(
                Component.text("Soft Death", NamedTextColor.GREEN, TextDecoration.BOLD),
                subtitle,
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(700))));
        return true;
    }

    public int getCharges(UUID uuid) {
        PlayerState state = states.get(uuid);
        return state == null ? 0 : state.charges;
    }

    // ── Grace period ───────────────────────────────────────────

    /** Whether the player currently has an active PvP-off grace period. */
    public boolean isInGrace(Player player) {
        PlayerState state = states.get(player.getUniqueId());
        return state != null && state.graceEnd > 0 && System.currentTimeMillis() < state.graceEnd;
    }

    /**
     * Ends a player's grace protection immediately, as if their timer had run out (this also removes
     * any remaining soft-death charges). Returns true if they actually had active grace to remove.
     */
    public boolean removeGrace(Player player) {
        PlayerState state = states.get(player.getUniqueId());
        if (state == null || state.graceEnd <= 0) return false;
        expireGrace(player, state);
        return true;
    }

    /** Per-second sweep: ends grace for any online player whose timer has elapsed. */
    private void tickGrace() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerState state = states.get(player.getUniqueId());
            if (state != null && state.graceEnd > 0 && now >= state.graceEnd) {
                expireGrace(player, state);
            }
        }
    }

    /** Ends a player's grace period: clears the timer, strips soft-death charges, and notifies them. */
    private void expireGrace(Player player, PlayerState state) {
        state.graceEnd = 0;
        state.charges = 0; // grace ending also removes soft deaths
        save();

        player.showTitle(Title.title(
                Component.text("Grace Period Over", NamedTextColor.RED, TextDecoration.BOLD),
                Component.text("PvP is now enabled for you", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(700))));
    }

    private String formatTime(int totalSeconds) {
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        if (minutes <= 0) return seconds + "s";
        return minutes + "m " + String.format("%02d", seconds) + "s";
    }

    public void cleanup() {
        if (graceTask != null) {
            graceTask.cancel();
            graceTask = null;
        }
        save();
    }
}
