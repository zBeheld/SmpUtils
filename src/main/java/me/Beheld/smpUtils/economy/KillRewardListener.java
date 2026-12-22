package me.Beheld.smpUtils.economy;

import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;

/**
 * Pays players for kills - the passive way money enters the economy.
 *
 * <p>Mob kills and player kills have separate configurable payouts. The handler reads its config
 * values live so the Misc → Economy toggle (and reward amounts) take effect without a restart.</p>
 */
public class KillRewardListener implements Listener {

    private final ConfigManager configManager;
    private final EconomyManager economy;

    public KillRewardListener(ConfigManager configManager, EconomyManager economy) {
        this.configManager = configManager;
        this.economy = economy;
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        if (!configManager.isEconomyEnabled() || !configManager.isKillRewardEnabled()) {
            return;
        }
        Player killer = event.getEntity().getKiller();
        if (killer == null) {
            return;
        }

        boolean victimIsPlayer = event.getEntity() instanceof Player;
        // Don't reward suicide / environmental self-kills counted as a player kill.
        if (victimIsPlayer && event.getEntity().getUniqueId().equals(killer.getUniqueId())) {
            return;
        }

        double reward = victimIsPlayer
                ? configManager.getPlayerKillReward()
                : configManager.getMobKillReward();
        if (reward <= 0) {
            return;
        }

        economy.deposit(killer.getUniqueId(), reward);
        killer.sendActionBar(Component.text("+" + economy.format(reward), NamedTextColor.GREEN));
    }
}
