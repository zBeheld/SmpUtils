package me.Beheld.smpUtils.api;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Public API for temporarily exempting players from PvP.
 *
 * <p>This is a third, general mechanism alongside the global {@code pvp-enabled} flag and the
 * new-player grace period; it does not touch either. Other plugins obtain it from Bukkit's services
 * manager, so they can depend on it without a compile-time dependency:</p>
 *
 * <pre>{@code
 * RegisteredServiceProvider<PvpService> rsp =
 *         Bukkit.getServicesManager().getRegistration(PvpService.class);
 * if (rsp != null) {
 *     PvpService pvp = rsp.getProvider();
 *     pvp.exempt(player.getUniqueId(), "myplugin:duel-countdown");
 *     // ... later ...
 *     pvp.unexempt(player.getUniqueId(), "myplugin:duel-countdown");
 * }
 * }</pre>
 *
 * <p><b>Reasons stack.</b> A player stays exempt until every reason is removed, so two plugins
 * exempting the same player cannot clobber one another. Use a namespaced reason string
 * ({@code "yourplugin:what"}) so yours is distinguishable from everyone else's.</p>
 *
 * <p><b>Exemptions are in-memory only.</b> They are dropped when the player quits and when the
 * plugin disables — this is temporary state, not a persisted rule. Re-apply them if you need them to
 * outlive a reconnect.</p>
 *
 * <p>Thread-safe: backed by concurrent collections, so it is safe to call from async tasks.</p>
 */
public class PvpService {

    private final JavaPlugin plugin;

    /** player → the set of reasons currently keeping them exempt. Never holds an empty set. */
    private final Map<UUID, Set<String>> exemptions = new ConcurrentHashMap<>();

    public PvpService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Exempts a player from PvP under a named reason. Calling this twice with the same reason is a
     * no-op; calling it with different reasons stacks them.
     */
    public void exempt(UUID player, String reason) {
        if (player == null || reason == null || reason.isBlank()) return;
        boolean added = exemptions.computeIfAbsent(player, k -> ConcurrentHashMap.newKeySet()).add(reason);
        if (added) {
            plugin.getLogger().fine(() -> "PvP exemption added: " + player + " reason=" + reason);
        }
    }

    /**
     * Removes one reason. The player stays exempt if any other reason remains, so removing your own
     * reason can never cancel somebody else's exemption.
     */
    public void unexempt(UUID player, String reason) {
        if (player == null || reason == null) return;
        Set<String> reasons = exemptions.get(player);
        if (reasons == null || !reasons.remove(reason)) return;
        if (reasons.isEmpty()) exemptions.remove(player);
        plugin.getLogger().fine(() -> "PvP exemption removed: " + player + " reason=" + reason);
    }

    /** Removes one reason from every player at once — handy when your feature shuts down. */
    public void clearReason(String reason) {
        if (reason == null) return;
        exemptions.entrySet().removeIf(entry -> {
            if (!entry.getValue().remove(reason)) return false;
            plugin.getLogger().fine(() -> "PvP exemption removed: " + entry.getKey() + " reason=" + reason);
            return entry.getValue().isEmpty();
        });
    }

    /** Whether this player is currently exempt for any reason. */
    public boolean isExempt(UUID player) {
        if (player == null) return false;
        Set<String> reasons = exemptions.get(player);
        return reasons != null && !reasons.isEmpty();
    }

    /** An immutable snapshot of the reasons keeping this player exempt; empty if they are not. */
    public Set<String> reasonsFor(UUID player) {
        Set<String> reasons = player == null ? null : exemptions.get(player);
        if (reasons == null || reasons.isEmpty()) return Collections.emptySet();
        return Collections.unmodifiableSet(new HashSet<>(reasons));
    }

    /** Every player currently exempt — a snapshot, safe to iterate. */
    public Set<UUID> exemptPlayers() {
        return Collections.unmodifiableSet(new HashSet<>(exemptions.keySet()));
    }

    /** Drops every reason for one player. Called when they disconnect. */
    public void clear(UUID player) {
        if (player == null) return;
        if (exemptions.remove(player) != null) {
            plugin.getLogger().fine(() -> "PvP exemptions cleared for " + player);
        }
    }

    /** Drops every exemption. Called on plugin disable. */
    public void clearAll() {
        if (exemptions.isEmpty()) return;
        plugin.getLogger().fine(() -> "Clearing all PvP exemptions (" + exemptions.size() + " players)");
        exemptions.clear();
    }
}
