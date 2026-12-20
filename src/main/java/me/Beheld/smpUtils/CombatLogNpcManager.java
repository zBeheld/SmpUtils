package me.Beheld.smpUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The "combat-log villager" punishment: logging out while combat-tagged leaves a frozen, AI-less
 * villager standing in your place with 20 health, <b>carrying your gear</b>.
 *
 * <ul>
 *   <li>Kill the villager → its gear drops on the spot and the logger dies on their next login.</li>
 *   <li>Log back in before it dies → the villager vanishes and your gear is handed straight back.</li>
 *   <li>Nobody kills it in time → it expires, and the gear is returned on your next login.</li>
 * </ul>
 *
 * <p>The inventory snapshot is the whole point: if the gear dropped at log-out there would be nothing
 * to fight over and the villager would be a pure formality. Snapshots are persisted to
 * {@code combatlog_npcs.yml} alongside the villager mapping, so a restart can neither lose a pending
 * punishment nor eat someone's items. Because the kill has to land on an offline player, it is
 * recorded as a pending death and applied the moment they next join.</p>
 */
public class CombatLogNpcManager {

    /** Villager health, in half-hearts — 20 = the usual 10 hearts. */
    private static final double NPC_HEALTH = 20.0;
    private static final long SWEEP_INTERVAL_TICKS = 20L;

    /** A live stand-in: who it answers for, when it gives up, and the gear it is holding. */
    private static final class NpcRecord {
        private final UUID owner;
        private final long expiresAt;
        /** Slot index -> item, so armour and the off-hand go back where they came from. */
        private final Map<Integer, ItemStack> items;

        private NpcRecord(UUID owner, long expiresAt, Map<Integer, ItemStack> items) {
            this.owner = owner;
            this.expiresAt = expiresAt;
            this.items = items;
        }
    }

    private final SmpUtils plugin;
    private final ConfigManager config;
    private final File file;
    private final NamespacedKey ownerKey;

    /** Villager UUID → record. This mapping is the *only* authority on who gets punished. */
    private final Map<UUID, NpcRecord> npcs = new HashMap<>();
    /** Players whose villager was killed; they die on their next join. */
    private final Set<UUID> pendingDeaths = new HashSet<>();
    /** Gear owed back to a player because their villager expired un-killed. */
    private final Map<UUID, Map<Integer, ItemStack>> pendingReturns = new HashMap<>();

    private BukkitTask sweepTask;

    public CombatLogNpcManager(SmpUtils plugin, ConfigManager config) {
        this.plugin = plugin;
        this.config = config;
        this.file = new File(plugin.getDataFolder(), "combatlog_npcs.yml");
        this.ownerKey = new NamespacedKey(plugin, "combat_log_owner");
        load();
    }

    /** Starts the expiry sweep. Runs on a timer, so downtime past an expiry still counts. */
    public void start() {
        sweepTask = Bukkit.getScheduler().runTaskTimer(plugin, this::sweepExpired,
                SWEEP_INTERVAL_TICKS, SWEEP_INTERVAL_TICKS);
    }

    // ── Persistence ────────────────────────────────────────────

    /** Reads a {@code slot: item} section back into a map, skipping anything malformed. */
    private static Map<Integer, ItemStack> readItems(FileConfiguration cfg, String path) {
        Map<Integer, ItemStack> items = new LinkedHashMap<>();
        if (!cfg.isConfigurationSection(path)) return items;
        for (String key : cfg.getConfigurationSection(path).getKeys(false)) {
            ItemStack stack = cfg.getItemStack(path + "." + key);
            if (stack == null || stack.getType().isAir()) continue;
            try {
                items.put(Integer.parseInt(key), stack);
            } catch (NumberFormatException ignored) {
            }
        }
        return items;
    }

    private static void writeItems(YamlConfiguration out, String path, Map<Integer, ItemStack> items) {
        for (Map.Entry<Integer, ItemStack> entry : items.entrySet()) {
            out.set(path + "." + entry.getKey(), entry.getValue());
        }
    }

    private void load() {
        if (!file.exists()) return;
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);

        if (cfg.isConfigurationSection("npcs")) {
            for (String key : cfg.getConfigurationSection("npcs").getKeys(false)) {
                try {
                    UUID villagerId = UUID.fromString(key);
                    String ownerRaw = cfg.getString("npcs." + key + ".owner");
                    if (ownerRaw == null) continue;
                    npcs.put(villagerId, new NpcRecord(
                            UUID.fromString(ownerRaw),
                            cfg.getLong("npcs." + key + ".expires-at", 0L),
                            readItems(cfg, "npcs." + key + ".items")));
                } catch (IllegalArgumentException ignored) {
                    // Skip malformed entries rather than aborting the whole load.
                }
            }
        }
        for (String raw : cfg.getStringList("pending-deaths")) {
            try {
                pendingDeaths.add(UUID.fromString(raw));
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (cfg.isConfigurationSection("pending-returns")) {
            for (String key : cfg.getConfigurationSection("pending-returns").getKeys(false)) {
                try {
                    pendingReturns.put(UUID.fromString(key),
                            readItems(cfg, "pending-returns." + key + ".items"));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    public void save() {
        YamlConfiguration out = new YamlConfiguration();
        for (Map.Entry<UUID, NpcRecord> entry : npcs.entrySet()) {
            String base = "npcs." + entry.getKey();
            out.set(base + ".owner", entry.getValue().owner.toString());
            out.set(base + ".expires-at", entry.getValue().expiresAt);
            writeItems(out, base + ".items", entry.getValue().items);
        }
        List<String> pending = new ArrayList<>();
        for (UUID id : pendingDeaths) pending.add(id.toString());
        out.set("pending-deaths", pending);
        for (Map.Entry<UUID, Map<Integer, ItemStack>> entry : pendingReturns.entrySet()) {
            writeItems(out, "pending-returns." + entry.getKey() + ".items", entry.getValue());
        }
        try {
            out.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save combatlog_npcs.yml: " + e.getMessage());
        }
    }

    // ── Spawning ───────────────────────────────────────────────

    /**
     * Leaves a frozen villager standing in for a player who logged out in combat, holding their gear.
     * The player's inventory is emptied here — the items now live on the villager, and only reach the
     * world if somebody kills it.
     */
    public void spawnFor(Player player) {
        Location location = player.getLocation();
        World world = location.getWorld();
        if (world == null) return;

        // Snapshot first, keyed by slot: getContents() on a player inventory is the full 41-slot
        // layout (0-35 storage/hotbar, 36-39 armour, 40 off-hand), so keeping the indices is what
        // lets armour go back on and the off-hand back into the off-hand on return.
        Map<Integer, ItemStack> carried = new LinkedHashMap<>();
        PlayerInventory inv = player.getInventory();
        ItemStack[] contents = inv.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item != null && !item.getType().isAir()) carried.put(slot, item.clone());
        }
        inv.clear();
        inv.setArmorContents(null);
        inv.setItemInOffHand(null);

        Villager villager = (Villager) world.spawnEntity(location, EntityType.VILLAGER);
        villager.setAI(false);              // frozen: no wandering, no pathfinding
        villager.setSilent(true);
        villager.setRemoveWhenFarAway(false);
        villager.setPersistent(true);
        villager.setProfession(Villager.Profession.NONE); // nothing to trade with
        villager.customName(Component.text(player.getName(), NamedTextColor.RED));
        villager.setCustomNameVisible(true);

        AttributeInstance maxHealth = villager.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null) maxHealth.setBaseValue(NPC_HEALTH);
        villager.setHealth(NPC_HEALTH);

        villager.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING,
                player.getUniqueId().toString());

        long lifetimeMs = Math.max(1, config.getCombatLogVillagerSeconds()) * 1000L;
        npcs.put(villager.getUniqueId(),
                new NpcRecord(player.getUniqueId(), System.currentTimeMillis() + lifetimeMs, carried));
        save(); // persist immediately so a crash can't strand the snapshot
    }

    // ── Expiry ─────────────────────────────────────────────────

    /**
     * Removes villagers that outlived their window, voiding the punishment. The gear they were
     * holding is owed back to their owner rather than dropped, since nobody earned it.
     *
     * <p>If the villager's chunk is not loaded we drop the mapping anyway — the punishment must not
     * linger indefinitely — and the now-untracked entity is cleaned up by {@link #purgeOrphans()}.</p>
     */
    private void sweepExpired() {
        long now = System.currentTimeMillis();
        boolean changed = false;

        Iterator<Map.Entry<UUID, NpcRecord>> it = npcs.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, NpcRecord> entry = it.next();
            NpcRecord record = entry.getValue();
            if (now < record.expiresAt) continue;

            Entity entity = Bukkit.getEntity(entry.getKey());
            if (entity != null) entity.remove();
            it.remove();
            changed = true;

            Player online = Bukkit.getPlayer(record.owner);
            if (online != null && online.isOnline()) {
                restoreTo(online, record.items);
            } else if (!record.items.isEmpty()) {
                owe(record.owner, record.items);
            }

            Bukkit.broadcast(Component.text(nameOf(record.owner), NamedTextColor.YELLOW)
                    .append(Component.text("'s combat-log villager vanished before anyone killed it.",
                            NamedTextColor.GRAY)));
        }
        if (changed) save();
    }

    // ── Lookups / lifecycle ────────────────────────────────────

    /**
     * The player a villager answers for, from our mapping only. Deliberately does <em>not</em> fall
     * back to the entity's PDC tag: a tagged villager with no mapping has already expired or been
     * settled, and must never be able to punish anyone again.
     */
    public UUID ownerOf(Entity entity) {
        NpcRecord record = npcs.get(entity.getUniqueId());
        return record == null ? null : record.owner;
    }

    /** Whether this entity carries our tag at all — used for identification, not for punishment. */
    public boolean isTaggedNpc(Entity entity) {
        return entity.getPersistentDataContainer().has(ownerKey, PersistentDataType.STRING);
    }

    /**
     * Settles a killed villager: its gear spills where it fell and the owner is marked to die on
     * their next login.
     */
    public void onNpcKilled(Entity entity, UUID owner) {
        NpcRecord record = npcs.remove(entity.getUniqueId());
        if (record != null) {
            dropAt(entity.getLocation(), record.items.values());
        }
        pendingDeaths.add(owner);
        save();
    }

    public boolean hasPendingDeath(UUID playerId) {
        return pendingDeaths.contains(playerId);
    }

    public void clearPendingDeath(UUID playerId) {
        if (pendingDeaths.remove(playerId)) save();
    }

    /**
     * Removes a player's villager and hands their gear straight back — called when they log in before
     * anyone killed it, which voids the punishment. Returns true if a villager was standing.
     */
    public boolean reclaimFor(Player player) {
        UUID found = null;
        for (Map.Entry<UUID, NpcRecord> entry : npcs.entrySet()) {
            if (entry.getValue().owner.equals(player.getUniqueId())) {
                found = entry.getKey();
                break;
            }
        }
        if (found == null) return false;

        NpcRecord record = npcs.remove(found);
        Entity entity = Bukkit.getEntity(found);
        if (entity != null) entity.remove();
        restoreTo(player, record.items);
        save();
        return true;
    }

    /** Hands over any gear owed from an expired villager. Returns true if there was something. */
    public boolean payOutPendingReturn(Player player) {
        Map<Integer, ItemStack> owed = pendingReturns.remove(player.getUniqueId());
        if (owed == null || owed.isEmpty()) return false;
        restoreTo(player, owed);
        save();
        return true;
    }

    /**
     * Drops any tagged villager our records no longer explain — expired, already settled, or left
     * behind by a hard crash. Such a villager can never punish anyone, so leaving it would just
     * litter the world with a confusing NPC.
     */
    public void purgeOrphans() {
        for (World world : Bukkit.getWorlds()) {
            for (Villager villager : world.getEntitiesByClass(Villager.class)) {
                if (!isTaggedNpc(villager)) continue;
                if (npcs.containsKey(villager.getUniqueId())) continue;
                villager.remove();
            }
        }
    }

    public void cleanup() {
        if (sweepTask != null) {
            sweepTask.cancel();
            sweepTask = null;
        }
        save();
    }

    // ── Helpers ────────────────────────────────────────────────

    private void owe(UUID playerId, Map<Integer, ItemStack> items) {
        Map<Integer, ItemStack> target = pendingReturns.computeIfAbsent(playerId, k -> new LinkedHashMap<>());
        int spill = 1000; // out-of-range keys restore as "no preferred slot" rather than overwrite
        for (Map.Entry<Integer, ItemStack> entry : items.entrySet()) {
            if (target.containsKey(entry.getKey())) {
                target.put(spill++, entry.getValue());
            } else {
                target.put(entry.getKey(), entry.getValue());
            }
        }
    }

    /**
     * Puts gear back where it was — armour into the armour slots, off-hand into the off-hand — by
     * restoring each item to its original slot index.
     *
     * <p>A slot is only used if it is currently empty, so this can never overwrite something the
     * player already has; anything that cannot go home falls back to {@code addItem}, with true
     * overflow dropped at their feet.</p>
     */
    private void restoreTo(Player player, Map<Integer, ItemStack> items) {
        PlayerInventory inv = player.getInventory();
        List<ItemStack> leftovers = new ArrayList<>();

        for (Map.Entry<Integer, ItemStack> entry : items.entrySet()) {
            int slot = entry.getKey();
            ItemStack item = entry.getValue();
            if (slot >= 0 && slot < inv.getSize() && isEmpty(inv.getItem(slot))) {
                inv.setItem(slot, item);
            } else {
                leftovers.add(item);
            }
        }
        for (ItemStack leftover : leftovers) {
            Map<Integer, ItemStack> overflow = inv.addItem(leftover);
            for (ItemStack spill : overflow.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), spill);
            }
        }
        player.updateInventory();
    }

    private static boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir();
    }

    /** Scatters items like a normal death drop, with a short pickup delay. */
    private void dropAt(Location location, java.util.Collection<ItemStack> items) {
        World world = location.getWorld();
        if (world == null) return;
        for (ItemStack item : items) {
            Item dropped = world.dropItem(location, item);
            dropped.setVelocity(new Vector(
                    ThreadLocalRandom.current().nextDouble(-0.3, 0.3),
                    0.2,
                    ThreadLocalRandom.current().nextDouble(-0.3, 0.3)));
            // Short delay like a normal death drop. Never 6000: items also despawn at 6000 ticks,
            // so a 5-minute delay would make them despawn the instant they became pickable.
            dropped.setPickupDelay(10);
        }
    }

    private String nameOf(UUID playerId) {
        OfflinePlayer offline = Bukkit.getOfflinePlayer(playerId);
        return offline.getName() != null ? offline.getName() : "A combat logger";
    }
}
