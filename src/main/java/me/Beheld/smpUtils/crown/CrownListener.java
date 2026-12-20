package me.Beheld.smpUtils.crown;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runtime abilities for {@link Crown}, active while it is worn in the helmet slot.
 *
 * <ul>
 *   <li><b>Glowing</b> — a real glow, visible to everyone. The Crown is meant to mark you.</li>
 *   <li><b>Yellow tab-list name</b>.</li>
 *   <li><b>+5 hearts</b> via a {@code MAX_HEALTH} attribute modifier.</li>
 *   <li><b>Transfer to the killer</b> on death.</li>
 * </ul>
 *
 * <p><b>Outnumbered is not here.</b> The Leviathan leggings already implement that exact mechanic, so
 * it lives in {@code CustomGearListener.outnumberedBonus}, which now considers both sources and
 * applies the <em>higher</em> of the two. A second implementation here would stack with the leggings
 * and double-count.</p>
 *
 * <h2>Why the health modifier is transient</h2>
 * A leaked {@code MAX_HEALTH} modifier is persistent player data — it survives relogs and restarts and
 * is very hard to trace back to its source. {@link AttributeInstance#addTransientModifier} is used
 * instead, so the modifier cannot outlive the session even if every removal path somehow failed;
 * {@link #sweep()} on enable additionally strips the key from everyone online to clear anything left
 * by an earlier version. The cost is that it must be re-applied on join, which {@link #onJoin} does.
 *
 * <p>Every handler is wrapped so a fault in one cannot break unrelated behaviour; failures are logged
 * at WARNING naming the feature and the player.</p>
 */
public class CrownListener implements Listener {

    private static final int RECONCILE_INTERVAL_TICKS = 20;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final NamespacedKey healthKey;

    /** Players we applied the glow to — so we never clear a glow something else granted. */
    private final Set<UUID> glowApplied = ConcurrentHashMap.newKeySet();
    /** Players we overwrote the tab name of — so we never reset one another plugin set. */
    private final Set<UUID> tabApplied = ConcurrentHashMap.newKeySet();
    /** Players currently carrying our max-health modifier. */
    private final Set<UUID> healthApplied = ConcurrentHashMap.newKeySet();

    private BukkitTask task;

    public CrownListener(JavaPlugin plugin, ConfigManager config) {
        this.plugin = plugin;
        this.config = config;
        this.healthKey = new NamespacedKey(plugin, "crown_bonus_health");
    }

    public void start() {
        sweep();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::reconcile,
                RECONCILE_INTERVAL_TICKS, RECONCILE_INTERVAL_TICKS);
    }

    private void warn(String feature, Player player, Throwable t) {
        plugin.getLogger().warning("Crown (" + feature + ") failed for "
                + (player == null ? "?" : player.getName()) + ": " + t);
    }

    /** Whether this player is wearing the Crown right now. Read live, never cached. */
    public boolean isWearing(Player player) {
        if (player == null) return false;
        return Crown.isCrown(plugin, player.getInventory().getHelmet());
    }

    // ═══════════════════════════════════════════════════════
    //  Reconcile — the single place state is applied or cleared
    // ═══════════════════════════════════════════════════════

    /**
     * Brings every online player's glow, tab name and bonus health in line with whether they are
     * wearing the Crown. Driven by a 1-second poll as well as by the armour-change and join events,
     * so a Crown that changes hands through any route nobody thought to hook still resolves.
     */
    private void reconcile() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            try {
                apply(player, config.isCrownEnabled() && isWearing(player));
            } catch (Exception e) {
                warn("reconcile", player, e);
            }
        }
    }

    private void apply(Player player, boolean wearing) {
        UUID id = player.getUniqueId();

        // ── Glow ──
        if (wearing && config.isCrownGlowing()) {
            glowApplied.add(id);
            // Re-asserted rather than set once: a Glowing potion effect from another source (the
            // Leviathan helmet's Deep Sight) drives the same entity flag, and the server clears the
            // flag when that effect expires. The 1-second reconcile puts it back.
            if (!player.isGlowing()) player.setGlowing(true);
        } else if (glowApplied.remove(id)) {
            player.setGlowing(false);
        }

        // ── Yellow tab name ──
        if (wearing && config.isCrownYellowTabName()) {
            if (tabApplied.add(id)) {
                player.playerListName(Component.text(player.getName(), NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false));
            }
        } else if (tabApplied.remove(id)) {
            // null restores the vanilla default rather than pinning the plain name, so another
            // plugin managing the tab list is not left permanently overwritten by us.
            player.playerListName(null);
        }

        // ── +5 hearts ──
        double bonus = config.getCrownBonusHearts();
        if (wearing && bonus > 0) {
            if (healthApplied.add(id)) addBonusHealth(player, bonus);
        } else if (healthApplied.remove(id)) {
            removeBonusHealth(player);
        }
    }

    private void addBonusHealth(Player player, double amount) {
        AttributeInstance instance = player.getAttribute(Attribute.MAX_HEALTH);
        if (instance == null) return;
        removeByKey(instance);  // never stack two of ours
        instance.addTransientModifier(
                new AttributeModifier(healthKey, amount, AttributeModifier.Operation.ADD_NUMBER));
    }

    private void removeBonusHealth(Player player) {
        AttributeInstance instance = player.getAttribute(Attribute.MAX_HEALTH);
        if (instance == null) return;
        removeByKey(instance);
        // Dropping max health below current health would otherwise leave the player above their
        // own maximum until something else touched their health.
        double max = instance.getValue();
        if (player.getHealth() > max) player.setHealth(max);
    }

    /** Removes only our own modifier, matched by key — never anything another plugin added. */
    private void removeByKey(AttributeInstance instance) {
        for (AttributeModifier modifier : instance.getModifiers()) {
            if (healthKey.equals(modifier.getKey())) {
                instance.removeModifier(modifier);
            }
        }
    }

    /**
     * Enable-time cleanup: strips our health modifier from everyone online, including a
     * <em>persistent</em> one written by an earlier build of this plugin. Without this, a reload
     * after such a build would leave players permanently over-healthy with no visible cause.
     */
    public void sweep() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            try {
                AttributeInstance instance = player.getAttribute(Attribute.MAX_HEALTH);
                if (instance != null) removeByKey(instance);
            } catch (Exception e) {
                warn("sweep", player, e);
            }
        }
        healthApplied.clear();
    }

    // ═══════════════════════════════════════════════════════
    //  Events that change who is wearing it
    // ═══════════════════════════════════════════════════════

    @EventHandler
    public void onArmorChange(PlayerArmorChangeEvent event) {
        try {
            apply(event.getPlayer(), config.isCrownEnabled() && Crown.isCrown(plugin, event.getNewItem()));
        } catch (Exception e) {
            warn("armor-change", event.getPlayer(), e);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        // The transient modifier does not survive a relog, so it is re-applied here.
        try {
            apply(event.getPlayer(), config.isCrownEnabled() && isWearing(event.getPlayer()));
        } catch (Exception e) {
            warn("join", event.getPlayer(), e);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        // Armour is not populated on the event itself — settle on the next tick.
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player player = event.getPlayer();
            if (!player.isOnline()) return;
            try {
                apply(player, config.isCrownEnabled() && isWearing(player));
            } catch (Exception e) {
                warn("respawn", player, e);
            }
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        try {
            // Clear everything we applied. The glow in particular is entity state that would
            // otherwise be restored on their next join with nothing having re-granted it.
            apply(player, false);
        } catch (Exception e) {
            warn("quit", player, e);
        }
        UUID id = player.getUniqueId();
        glowApplied.remove(id);
        tabApplied.remove(id);
        healthApplied.remove(id);
    }

    // ═══════════════════════════════════════════════════════
    //  Transfer to the killer
    // ═══════════════════════════════════════════════════════

    /**
     * Hands the Crown to whoever killed the wearer.
     *
     * <p>Runs at {@code MONITOR} so the drop list is final, and only after the Crown has actually
     * been found in it — if some other plugin already removed it, nothing happens here.</p>
     *
     * <p><b>Killer-less deaths</b> (fall damage, void, lava, fire tick, {@code /kill}, starvation)
     * leave the Crown in {@code getDrops()} untouched, so it drops normally at the death location.
     * Suicide — where the killer is the victim — is treated the same way. The one thing this must
     * never do is make the Crown disappear.</p>
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        if (!config.isCrownEnabled() || !config.isCrownTransferToKiller()) return;

        Player victim = event.getEntity();
        try {
            Player killer = victim.getKiller();
            if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) {
                return; // no killer (or self-inflicted) — leave it in the drops to fall normally
            }

            ItemStack crown = takeCrown(event, victim);
            if (crown == null) return;

            // Overflow goes to the KILLER's feet, not the victim's: dropping it back at the corpse
            // would leave it in the middle of a fight that the killer just won.
            Map<Integer, ItemStack> overflow = killer.getInventory().addItem(crown);
            boolean dropped = !overflow.isEmpty();
            for (ItemStack leftover : overflow.values()) {
                killer.getWorld().dropItemNaturally(killer.getLocation(), leftover);
            }

            killer.sendMessage(Component.text("You have taken " + Crown.DISPLAY_NAME + ".",
                    NamedTextColor.GOLD));
            if (dropped) {
                killer.sendMessage(Component.text("Your inventory was full — it fell at your feet.",
                        NamedTextColor.YELLOW));
            }

            if (config.isCrownBroadcastTransfer()) {
                Bukkit.getServer().broadcast(Component.text(killer.getName(), NamedTextColor.YELLOW)
                        .append(Component.text(" has taken ", NamedTextColor.GOLD))
                        .append(Component.text(Crown.DISPLAY_NAME, NamedTextColor.GOLD, TextDecoration.BOLD))
                        .append(Component.text(" from ", NamedTextColor.GOLD))
                        .append(Component.text(victim.getName(), NamedTextColor.YELLOW))
                        .append(Component.text(".", NamedTextColor.GOLD)));
            }
        } catch (Exception e) {
            warn("transfer", victim, e);
        }
    }

    /**
     * Pulls the Crown out of wherever it is going on this death, or returns null if the victim did
     * not have one.
     *
     * <p>Normally that is {@code getDrops()}. Under {@code keepInventory} the drop list is empty and
     * the item stays on the victim, so it is taken from their inventory instead — otherwise the
     * Crown's whole premise would silently stop working on any server with that gamerule on. The
     * drops are checked first so the item is never removed twice.</p>
     */
    private ItemStack takeCrown(PlayerDeathEvent event, Player victim) {
        for (Iterator<ItemStack> it = event.getDrops().iterator(); it.hasNext(); ) {
            ItemStack drop = it.next();
            if (Crown.isCrown(plugin, drop)) {
                ItemStack crown = drop;
                it.remove();
                return crown;
            }
        }

        if (!event.getKeepInventory()) return null;

        ItemStack[] contents = victim.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (!Crown.isCrown(plugin, contents[i])) continue;
            ItemStack crown = contents[i];
            victim.getInventory().setItem(i, null);
            return crown;
        }
        return null;
    }

    // ═══════════════════════════════════════════════════════
    //  Uniqueness - reported, never enforced
    // ═══════════════════════════════════════════════════════

    /**
     * Logs a warning if more than one Crown is visible among online players' inventories.
     *
     * <p>Deliberately does <b>not</b> delete anything. Transfer-to-killer assumes a single Crown, but
     * silently destroying a player's item on a false positive — and this only ever sees online
     * players, so it cannot tell a duplicate from the real one — would be far worse than two Crowns
     * existing. This is a prompt for an admin to look, nothing more.</p>
     */
    public void reportDuplicates() {
        int found = 0;
        StringBuilder holders = new StringBuilder();
        for (Player player : Bukkit.getOnlinePlayers()) {
            for (ItemStack item : player.getInventory().getContents()) {
                if (!Crown.isCrown(plugin, item)) continue;
                found++;
                if (holders.length() > 0) holders.append(", ");
                holders.append(player.getName());
                break;
            }
        }
        if (found > 1) {
            plugin.getLogger().warning("Found " + found + " copies of " + Crown.DISPLAY_NAME
                    + " among online players (" + holders + "). Nothing has been removed — the Crown is"
                    + " meant to be unique, so check this by hand.");
        }
    }

    public void cleanup() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        // Clear glow, tab name and bonus health for everyone we touched, so a reload does not leave
        // a glowing player or a stray health modifier behind.
        for (Player player : Bukkit.getOnlinePlayers()) {
            try {
                apply(player, false);
            } catch (Exception e) {
                warn("cleanup", player, e);
            }
        }
        glowApplied.clear();
        tabApplied.clear();
        healthApplied.clear();
    }
}
