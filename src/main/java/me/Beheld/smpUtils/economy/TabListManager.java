package me.Beheld.smpUtils.economy;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.SmpUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitTask;

/**
 * Shows each player's balance in the tab-list footer (the area beneath the list of player names).
 *
 * <p>The footer is refreshed for every online player on a light repeating task so it reflects
 * balance changes from any source - auction sales, kill rewards, {@code /eco} - without having to
 * wire a callback into every transaction. It is also pushed immediately on join.</p>
 */
public class TabListManager implements Listener {

    private final SmpUtils plugin;
    private final ConfigManager configManager;
    private final EconomyManager economy;
    private BukkitTask task;

    public TabListManager(SmpUtils plugin, ConfigManager configManager, EconomyManager economy) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.economy = economy;
    }

    public void start() {
        if (task != null) return;
        // Every second is plenty for a money readout and is negligible cost for a handful of players.
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::refreshAll, 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        // Clear the footer so a disable/reload doesn't leave a stale balance pinned.
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            player.sendPlayerListFooter(Component.empty());
        }
    }

    private void refreshAll() {
        if (!configManager.isEconomyEnabled() || !configManager.isTablistBalanceEnabled()) {
            return;
        }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            apply(player);
        }
    }

    /** Pushes the balance footer to a single player. */
    public void apply(Player player) {
        Component footer = Component.empty()
                .append(Component.text("Balance ", NamedTextColor.GRAY))
                .append(Component.text(economy.format(economy.getBalance(player.getUniqueId())),
                        NamedTextColor.GOLD, TextDecoration.BOLD));
        player.sendPlayerListFooter(footer);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!configManager.isEconomyEnabled()) return;
        Player player = event.getPlayer();
        economy.ensureAccount(player.getUniqueId());
        if (configManager.isTablistBalanceEnabled()) {
            apply(player);
        }
    }
}
