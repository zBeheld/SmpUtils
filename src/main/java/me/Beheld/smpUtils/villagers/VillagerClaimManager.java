package me.Beheld.smpUtils.villagers;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.ZombieVillager;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ownership of claimed villagers, plus the per-owner trust list.
 *
 * <p>Ownership lives in the villager's own {@link PersistentDataContainer} rather than an external
 * file, so it travels with the entity through chunk unloads, world saves and restarts with nothing to
 * desync. The owner's <em>name</em> is stored beside the UUID deliberately:
 * {@code Bukkit.getOfflinePlayer(uuid).getName()} returns null for a player the server has never seen
 * or whose cache was cleared, so the stored name is the display fallback.</p>
 *
 * <p>Trust is the one thing that cannot live on the entity - it is a property of the owner, not of any
 * one villager - so it is kept in {@code villager_trust.yml} and written on every change as well as on
 * shutdown, because saving only on disable loses everything in a crash.</p>
 */
public class VillagerClaimManager {

    private final JavaPlugin plugin;
    private final File trustFile;

    private final NamespacedKey ownerKey;
    private final NamespacedKey ownerNameKey;

    /** owner UUID → players allowed to trade with their villagers. */
    private final Map<UUID, Set<UUID>> trusted = new HashMap<>();

    public VillagerClaimManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.trustFile = new File(plugin.getDataFolder(), "villager_trust.yml");
        this.ownerKey = new NamespacedKey(plugin, "villager_owner");
        this.ownerNameKey = new NamespacedKey(plugin, "villager_owner_name");
        loadTrust();
    }

    /** True for the two entity types that can be claimed. */
    public static boolean isClaimable(Entity entity) {
        return entity instanceof Villager || entity instanceof ZombieVillager;
    }

    // ── Ownership (stored on the entity) ───────────────────────

    public boolean hasOwner(LivingEntity entity) {
        return entity.getPersistentDataContainer().has(ownerKey, PersistentDataType.STRING);
    }

    /** The owner's UUID, or null when the villager is unclaimed (or carries a corrupt tag). */
    public UUID getOwnerUUID(LivingEntity entity) {
        String raw = entity.getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        if (raw == null) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** Live name if the server knows it, else the name stored at claim time, else {@code "?"}. */
    public String getOwnerName(LivingEntity entity) {
        UUID owner = getOwnerUUID(entity);
        if (owner != null) {
            OfflinePlayer offline = Bukkit.getOfflinePlayer(owner);
            if (offline.getName() != null) return offline.getName();
        }
        String stored = entity.getPersistentDataContainer().get(ownerNameKey, PersistentDataType.STRING);
        return stored != null ? stored : "?";
    }

    public boolean isOwner(LivingEntity entity, Player player) {
        UUID owner = getOwnerUUID(entity);
        return owner != null && owner.equals(player.getUniqueId());
    }

    public void setOwner(LivingEntity entity, Player owner) {
        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        pdc.set(ownerKey, PersistentDataType.STRING, owner.getUniqueId().toString());
        pdc.set(ownerNameKey, PersistentDataType.STRING, owner.getName());
    }

    public void removeOwner(LivingEntity entity) {
        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        pdc.remove(ownerKey);
        pdc.remove(ownerNameKey);
    }

    /**
     * Copies ownership from one entity to another. Needed for {@code EntityTransformEvent}: curing or
     * infecting a villager replaces the entity, and without this every conversion would silently
     * release the claim.
     */
    public void copyOwnership(LivingEntity from, LivingEntity to) {
        UUID owner = getOwnerUUID(from);
        if (owner == null) return;
        PersistentDataContainer source = from.getPersistentDataContainer();
        PersistentDataContainer target = to.getPersistentDataContainer();
        target.set(ownerKey, PersistentDataType.STRING, owner.toString());
        String storedName = source.get(ownerNameKey, PersistentDataType.STRING);
        if (storedName != null) {
            target.set(ownerNameKey, PersistentDataType.STRING, storedName);
        }
    }

    /**
     * Whether this player is the owner or someone the owner trusts. This gates <b>pickup</b>, not
     * trading - trading with a claimed villager is open to everyone unless
     * {@code villagers.allow-trading-others-villagers} is turned off.
     */
    public boolean isOwnerOrTrusted(LivingEntity entity, Player player) {
        UUID owner = getOwnerUUID(entity);
        if (owner == null) return true;
        if (owner.equals(player.getUniqueId())) return true;
        return isTrusted(owner, player.getUniqueId());
    }

    // ── Trust list ─────────────────────────────────────────────

    public boolean isTrusted(UUID owner, UUID other) {
        Set<UUID> set = trusted.get(owner);
        return set != null && set.contains(other);
    }

    /** Returns false if that player was already trusted. */
    public boolean trust(UUID owner, UUID other) {
        boolean added = trusted.computeIfAbsent(owner, k -> new HashSet<>()).add(other);
        if (added) saveTrust();
        return added;
    }

    /** Returns false if that player was not trusted to begin with. */
    public boolean untrust(UUID owner, UUID other) {
        Set<UUID> set = trusted.get(owner);
        if (set == null || !set.remove(other)) return false;
        if (set.isEmpty()) trusted.remove(owner);
        saveTrust();
        return true;
    }

    public List<UUID> trustedBy(UUID owner) {
        Set<UUID> set = trusted.get(owner);
        return set == null ? Collections.emptyList() : new ArrayList<>(set);
    }

    private void loadTrust() {
        if (!trustFile.exists()) return;
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(trustFile);
        if (!cfg.isConfigurationSection("trust")) return;
        for (String key : cfg.getConfigurationSection("trust").getKeys(false)) {
            try {
                UUID owner = UUID.fromString(key);
                Set<UUID> set = new HashSet<>();
                for (String raw : cfg.getStringList("trust." + key)) {
                    try {
                        set.add(UUID.fromString(raw));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                if (!set.isEmpty()) trusted.put(owner, set);
            } catch (IllegalArgumentException ignored) {
                // Skip malformed owner keys rather than aborting the whole load.
            }
        }
    }

    /** Written on every change, not just on shutdown - a crash must not lose trust relationships. */
    public void saveTrust() {
        YamlConfiguration out = new YamlConfiguration();
        for (Map.Entry<UUID, Set<UUID>> entry : trusted.entrySet()) {
            List<String> names = new ArrayList<>();
            for (UUID id : entry.getValue()) names.add(id.toString());
            out.set("trust." + entry.getKey(), names);
        }
        try {
            out.save(trustFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save villager_trust.yml: " + e.getMessage());
        }
    }

    // ── Claim counting ─────────────────────────────────────────

    /**
     * Counts a player's claimed villagers across <b>loaded chunks only</b>. Entities in unloaded
     * chunks are not enumerable, so this under-counts; an exact figure would need a persistent tally
     * kept in step with every claim, release and death.
     */
    public int countClaimsInLoadedChunks(Player player) {
        int count = 0;
        UUID id = player.getUniqueId();
        for (World world : Bukkit.getWorlds()) {
            for (Villager villager : world.getEntitiesByClass(Villager.class)) {
                if (id.equals(getOwnerUUID(villager))) count++;
            }
            for (ZombieVillager zombie : world.getEntitiesByClass(ZombieVillager.class)) {
                if (id.equals(getOwnerUUID(zombie))) count++;
            }
        }
        return count;
    }
}
