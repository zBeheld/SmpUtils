package me.Beheld.smpUtils;

import me.Beheld.smpUtils.api.PvpService;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import me.Beheld.smpUtils.listeners.CombatRestockListener;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public class CombatManager {

    private final SmpUtils plugin;
    private final ConfigManager configManager;
    private final PvpService pvpService;
    private BypassManager bypass;
    private final Map<UUID, Long> combatEndTimes = new HashMap<>();
    private final Map<UUID, BossBar> bossBars = new HashMap<>();
    private final Map<UUID, UUID> lastAttacker = new HashMap<>();
    private BukkitTask updateTask;

    public CombatManager(SmpUtils plugin, ConfigManager configManager, PvpService pvpService) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.pvpService = pvpService;
        startUpdateTask();
    }

    private void startUpdateTask() {
        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateBossBars, 5L, 5L);
    }

    private void updateBossBars() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Long>> iterator = combatEndTimes.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<UUID, Long> entry = iterator.next();
            UUID uuid = entry.getKey();
            long endTime = entry.getValue();
            long remaining = endTime - now;

            if (remaining <= 0) {
                // Combat expired
                removeBossBar(uuid);
                iterator.remove();

                Player player = Bukkit.getPlayer(uuid);
                if (player != null && player.isOnline()) {
                    player.sendMessage(Component.text("You are no longer in combat.", NamedTextColor.GREEN));
                    // No longer in combat → restore the out-of-combat shield blocking delay.
                    applyShieldDelay(player);
                }
                continue;
            }

            // Update boss bar
            BossBar bossBar = bossBars.get(uuid);
            if (bossBar != null) {
                double totalDuration = configManager.getCombatDurationSeconds() * 1000.0;
                double progress = Math.max(0.0, Math.min(1.0, remaining / totalDuration));
                bossBar.progress((float) progress);

                int secondsLeft = (int) Math.ceil(remaining / 1000.0);
                bossBar.name(Component.text("In Combat: " + secondsLeft + "s", NamedTextColor.RED));
            }
        }
    }

    public void tagPlayer(Player player, Player attacker) {
        // Combat timers turned off entirely - no tagging, boss bar or combat-log punishment.
        if (!configManager.isCombatTimersEnabled()) return;
        UUID uuid = player.getUniqueId();
        // A PvP exemption (SmpUtils API) suppresses tagging on both sides: the exempt player can't be
        // pulled into combat, and hitting one can't tag the attacker either. Their damage is already
        // cancelled, so tagging would only strand someone in a fight that can't happen.
        if (pvpService.isExempt(uuid) || pvpService.isExempt(attacker.getUniqueId())) return;
        UUID attackerUuid = attacker.getUniqueId();
        long duration = configManager.getCombatDurationSeconds() * 1000L;
        long endTime = System.currentTimeMillis() + duration;

        combatEndTimes.put(uuid, endTime);
        lastAttacker.put(uuid, attackerUuid);

        // Now in combat → switch to the in-combat shield blocking delay.
        applyShieldDelay(player);

        // If restocking is disabled, close any storage container the player already had open so
        // they can't keep pulling items out of it for the duration of the fight.
        if (!configManager.isRestockingEnabled()
                && CombatRestockListener.isBlockedInventory(player.getOpenInventory().getTopInventory())) {
            player.closeInventory();
        }

        BossBar bossBar = bossBars.computeIfAbsent(uuid, k -> {
            BossBar bar = BossBar.bossBar(
                    Component.text("In Combat!", NamedTextColor.RED),
                    1.0f,
                    BossBar.Color.RED,
                    BossBar.Overlay.NOTCHED_10
            );
            player.showBossBar(bar);
            return bar;
        });

        // Reset to full
        bossBar.progress(1.0f);
        bossBar.name(Component.text(
                "In Combat: " + configManager.getCombatDurationSeconds() + "s",
                NamedTextColor.RED
        ));
    }

    /** Puts a player in combat with nobody, for testing. Returns false if they can't be tagged. */
    public boolean tagSelf(Player player, int seconds) {
        if (!configManager.isCombatTimersEnabled() || pvpService.isExempt(player.getUniqueId())) return false;
        tagPlayer(player, player);
        lastAttacker.remove(player.getUniqueId());
        combatEndTimes.put(player.getUniqueId(), System.currentTimeMillis() + seconds * 1000L);
        return true;
    }

    public boolean isInCombat(Player player) {
        if (!configManager.isCombatTimersEnabled()) return false;
        Long endTime = combatEndTimes.get(player.getUniqueId());
        if (endTime == null) return false;
        return System.currentTimeMillis() < endTime;
    }

    /**
     * Sets a player's shield blocking delay to the configured in-combat or out-of-combat value
     * based on their current combat state. The shield delay is a persistent player property (not a
     * per-use cooldown), so it has to be re-applied whenever a player enters or leaves combat.
     */
    /**
     * Set late rather than through the constructor: BypassManager needs the plugin's data folder,
     * which is not ready until onEnable has run past this manager's own construction.
     */
    public void setBypassManager(BypassManager bypass) {
        this.bypass = bypass;
    }

    public void applyShieldDelay(Player player) {
        // A custom shield delay is a cooldown in all but name, so players excused from cooldowns get
        // the vanilla 5-tick delay instead of the configured one. Not 0: the bypass is meant to lift
        // the plugin's restriction, not hand out faster-than-vanilla blocking.
        if (bypass != null && bypass.has(player, BypassType.COOLDOWNS)) {
            player.setShieldBlockingDelay(5);
            return;
        }
        player.setShieldBlockingDelay(isInCombat(player)
                ? configManager.getShieldBlockingDelayCombat()
                : configManager.getShieldBlockingDelayNormal());
    }

    /** Re-applies the shield blocking delay to every online player (used after a config change). */
    public void refreshShieldDelays() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            applyShieldDelay(player);
        }
    }

    public void removeFromCombat(Player player) {
        UUID uuid = player.getUniqueId();
        combatEndTimes.remove(uuid);
        removeBossBar(uuid);
        applyShieldDelay(player); // back out of combat → restore the out-of-combat shield delay

        // Remove the attacker from combat too
        UUID attackerUuid = lastAttacker.remove(uuid);
        if (attackerUuid != null) {
            combatEndTimes.remove(attackerUuid);
            removeBossBar(attackerUuid);

            // Also remove reverse reference if it exists
            lastAttacker.remove(attackerUuid);

            Player attacker = Bukkit.getPlayer(attackerUuid);
            if (attacker != null && attacker.isOnline()) {
                attacker.sendMessage(Component.text("You are no longer in combat.", NamedTextColor.GREEN));
                applyShieldDelay(attacker);
            }
        }
    }

    private void removeBossBar(UUID uuid) {
        BossBar bossBar = bossBars.remove(uuid);
        if (bossBar != null) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.hideBossBar(bossBar);
            }
        }
    }

    public SmpUtils getPlugin() {
        return plugin;
    }

    public void cleanup() {
        if (updateTask != null) {
            updateTask.cancel();
        }
        // Remove all boss bars
        for (Map.Entry<UUID, BossBar> entry : bossBars.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                player.hideBossBar(entry.getValue());
            }
        }
        bossBars.clear();
        combatEndTimes.clear();
        lastAttacker.clear();
    }
}
