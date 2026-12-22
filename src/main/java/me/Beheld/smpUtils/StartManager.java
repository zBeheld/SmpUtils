package me.Beheld.smpUtils;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Drives the "Start Options" flow:
 * <ul>
 *   <li>{@link #confirm} prepares a round - shrinks the border to the starting radius and disables
 *       PvP (turns the grace period on).</li>
 *   <li>{@link #start} runs the optional countdown then expands the border to the post-start radius,
 *       hands out steak and begins the grace-period timer that re-enables PvP when it elapses.</li>
 * </ul>
 * The grace period is the inverse of {@link ConfigManager#isPvpEnabled()} - grace on means PvP off.
 */
public class StartManager implements Listener {

    private final SmpUtils plugin;
    private final ConfigManager configManager;

    // True once /start has run; players joining during a started round still receive their steak.
    private boolean started;
    // True after a round is prepared (Confirm) but before /start; players joining in this window get
    // the pre-start gamemode.
    private boolean prepared;
    private final Set<UUID> steakGranted = new HashSet<>();

    private BukkitTask countdownTask;
    private BukkitTask graceTask;
    private BossBar graceBossBar;

    public StartManager(SmpUtils plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
    }

    // ═══════════════════════════════════════════════════════
    //  Confirm - prepare the round
    // ═══════════════════════════════════════════════════════

    public void confirm(Player player) {
        cancelCountdown();
        cancelGraceTimer();
        started = false;
        prepared = true;
        steakGranted.clear();

        applyBorder(configManager.getStartBorderRadius(), 0L);

        // Disable PvP = turn the grace period on.
        configManager.setPvpEnabled(false);
        configManager.save();

        // Put everyone into the pre-start gamemode.
        applyGamemodeToAll(configManager.getStartGamemodeBefore());

        broadcastTitle(
                Component.text("Get Ready", NamedTextColor.AQUA, TextDecoration.BOLD),
                Component.text("Border set • PvP disabled", NamedTextColor.GRAY));
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.2f);
        }
        player.sendMessage(Component.text("Round prepared: border set to ", NamedTextColor.GRAY)
                .append(Component.text(borderDescription(configManager.getStartBorderRadius()), NamedTextColor.GOLD))
                .append(Component.text(" and PvP disabled.", NamedTextColor.GRAY)));
    }

    // ═══════════════════════════════════════════════════════
    //  Start - /start
    // ═══════════════════════════════════════════════════════

    public void start(Player initiator) {
        if (countdownTask != null) {
            initiator.sendMessage(Component.text("A start countdown is already running.", NamedTextColor.RED));
            return;
        }

        int seconds = configManager.getStartCountdownSeconds();
        if (!configManager.isStartCountdownEnabled() || seconds <= 0) {
            doStart();
            return;
        }

        countdownTask = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            int remaining = seconds;

            @Override
            public void run() {
                if (remaining > 0) {
                    broadcastTitle(
                            Component.text(String.valueOf(remaining), NamedTextColor.YELLOW, TextDecoration.BOLD),
                            Component.text("Starting…", NamedTextColor.GRAY));
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        online.playSound(online.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1.0f, 1.0f);
                    }
                    remaining--;
                } else {
                    cancelCountdown();
                    doStart();
                }
            }
        }, 0L, 20L);
    }

    private void doStart() {
        started = true;
        prepared = false;
        steakGranted.clear();

        int expandSeconds = configManager.getStartBorderExpandSeconds();
        applyBorder(configManager.getStartBorderEndRadius(), expandSeconds);

        // Put everyone into the post-start gamemode.
        applyGamemodeToAll(configManager.getStartGamemodeAfter());

        for (Player online : Bukkit.getOnlinePlayers()) {
            giveSteak(online);
        }

        String expandNote = expandSeconds > 0
                ? "Border expanding to " + borderDescription(configManager.getStartBorderEndRadius())
                + " over " + formatTime(expandSeconds)
                : "Border expanded to " + borderDescription(configManager.getStartBorderEndRadius());
        broadcastTitle(
                Component.text("Go!", NamedTextColor.GREEN, TextDecoration.BOLD),
                Component.text(expandNote, NamedTextColor.GRAY));
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.2f);
        }

        // The grace timer only runs if the grace period is on (PvP currently disabled).
        if (!configManager.isPvpEnabled()) {
            beginGraceTimer();
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Grace period timer
    // ═══════════════════════════════════════════════════════

    private void beginGraceTimer() {
        cancelGraceTimer();
        int seconds = configManager.getGraceSeconds();
        if (seconds <= 0) {
            // No grace duration - re-enable PvP immediately.
            endGrace();
            return;
        }

        graceBossBar = BossBar.bossBar(graceBarName(seconds), 1.0f,
                BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.showBossBar(graceBossBar);
        }

        final int total = seconds;
        graceTask = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            int remaining = total;

            @Override
            public void run() {
                if (remaining <= 0) {
                    endGrace();
                    return;
                }
                if (graceBossBar != null) {
                    graceBossBar.name(graceBarName(remaining));
                    graceBossBar.progress(Math.max(0.0f, Math.min(1.0f, (float) remaining / total)));
                }
                remaining--;
            }
        }, 0L, 20L);
    }

    private Component graceBarName(int remaining) {
        return Component.text("Grace Period: " + formatTime(remaining) + " left", NamedTextColor.GREEN);
    }

    /** Ends the grace period by enabling PvP and announcing it. */
    private void endGrace() {
        cancelGraceTimer();
        configManager.setPvpEnabled(true);
        configManager.save();
        broadcastTitle(
                Component.text("PvP Enabled", NamedTextColor.RED, TextDecoration.BOLD),
                Component.text("The grace period is over", NamedTextColor.GRAY));
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.5f, 1.4f);
        }
    }

    /**
     * Keeps the grace period in sync with a manual PvP toggle: enabling PvP cancels a running grace
     * timer (grace ends early); disabling it has no timer to cancel here.
     */
    public void onPvpToggled(boolean pvpEnabled) {
        if (pvpEnabled) {
            cancelGraceTimer();
        }
    }

    public boolean isGraceTimerRunning() {
        return graceTask != null;
    }

    // ═══════════════════════════════════════════════════════
    //  Steak granting
    // ═══════════════════════════════════════════════════════

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (started) {
            event.getPlayer().setGameMode(configManager.getStartGamemodeAfter());
            giveSteak(event.getPlayer());
        } else if (prepared) {
            event.getPlayer().setGameMode(configManager.getStartGamemodeBefore());
        }
        // Show the grace boss bar to players who join while it's still running.
        if (graceBossBar != null) {
            event.getPlayer().showBossBar(graceBossBar);
        }
    }

    /** Sets every online player's gamemode (used at prepare and start). */
    private void applyGamemodeToAll(GameMode mode) {
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.setGameMode(mode);
        }
    }

    private void giveSteak(Player player) {
        if (!steakGranted.add(player.getUniqueId())) return; // already received this round
        int amount = configManager.getStartSteakAmount();
        if (amount <= 0) return;
        Map<Integer, ItemStack> overflow =
                player.getInventory().addItem(new ItemStack(Material.COOKED_BEEF, amount));
        for (ItemStack leftover : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
        player.sendMessage(Component.text("You received ", NamedTextColor.GRAY)
                .append(Component.text(amount + " steak", NamedTextColor.GOLD))
                .append(Component.text(" for the start.", NamedTextColor.GRAY)));
    }

    // ═══════════════════════════════════════════════════════
    //  Helpers
    // ═══════════════════════════════════════════════════════

    /**
     * Applies a square border centered on (0,0) reaching {@code radius} blocks in each direction.
     * When {@code seconds} is greater than zero the border grows/shrinks to that size over that many
     * seconds (vanilla animation); otherwise it changes instantly.
     */
    // The timed setSize overloads are deprecated-for-removal in 1.21.11, but they are the only way
    // to animate a world border through the API - there is no non-deprecated replacement yet.
    @SuppressWarnings("removal")
    private void applyBorder(int radius, long seconds) {
        double size = radius * 2.0;
        for (World world : Bukkit.getWorlds()) {
            WorldBorder border = world.getWorldBorder();
            border.setCenter(0.0, 0.0);
            if (seconds > 0) {
                border.setSize(size, TimeUnit.SECONDS, seconds);
            } else {
                border.setSize(size);
            }
        }
    }

    /** Formats a duration as e.g. "4m 05s". */
    private String formatTime(int totalSeconds) {
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return minutes + "m " + String.format("%02d", seconds) + "s";
    }

    private String borderDescription(int radius) {
        return "±" + radius + " (" + (radius * 2) + " wide)";
    }

    private void broadcastTitle(Component heading, Component subtitle) {
        Title title = Title.title(heading, subtitle,
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(2), Duration.ofMillis(700)));
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.showTitle(title);
        }
    }

    private void cancelCountdown() {
        if (countdownTask != null) {
            countdownTask.cancel();
            countdownTask = null;
        }
    }

    private void cancelGraceTimer() {
        if (graceTask != null) {
            graceTask.cancel();
            graceTask = null;
        }
        if (graceBossBar != null) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                online.hideBossBar(graceBossBar);
            }
            graceBossBar = null;
        }
    }

    public void cleanup() {
        cancelCountdown();
        cancelGraceTimer();
    }
}
