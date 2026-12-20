package me.Beheld.smpUtils.altar;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

/**
 * Core altar logic ported from the reference Altar plugin: per-block altars that forge a result
 * item from a recipe of ingredients via a timed ritual, with persistence, boss bar, and visuals.
 * Persisted to altars.yml; recipe/result items are Base64-encoded with {@link BukkitObjectOutputStream}.
 */
public final class AltarManager implements AltarView {

    private static final long DISPLAY_RESET_INTERVAL_TICKS = 6000L;

    private final JavaPlugin plugin;
    private final Map<AltarKey, AltarState> altars = new HashMap<>();
    private File altarsFile;
    // PDC keys skipped when matching altar ingredients: exact "namespace:key" entries and
    // "namespace:*" wildcard namespaces. Parsed once on enable from altar.ignored-pdc-keys.
    private final Set<String> ignoredPdcKeys = new HashSet<>();
    private final Set<String> ignoredPdcNamespaces = new HashSet<>();
    private BukkitTask displayResetTask;

    public AltarManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        this.reloadIgnoredPdcKeys();
        this.altarsFile = new File(this.plugin.getDataFolder(), "altars.yml");
        this.purgeAllTaggedDisplays();
        this.loadFromYaml();
        this.startDisplayResetTask();
    }

    public void disable() {
        this.stopDisplayResetTask();
        this.shutdownAndPurge();
    }

    AltarState getState(AltarKey key) {
        return this.altars.get(key);
    }

    // ── Public accessors for the management GUI ──

    public Collection<AltarKey> getAltarKeys() {
        return new ArrayList<>(this.altars.keySet());
    }

    public ItemStack getResultItem(AltarKey key) {
        AltarState s = this.altars.get(key);
        return s == null || s.resultItem == null ? null : s.resultItem.clone();
    }

    /**
     * The aggregated ingredient list for an altar's recipe, for read-only display (the recipe
     * book). Recipes are position-independent, so the 27 slots are folded into one entry per
     * distinct ingredient with its total amount. Returns copies; never the live recipe.
     */
    public List<ItemStack> getRecipeIngredients(AltarKey key) {
        AltarState state = this.altars.get(key);
        if (state == null) {
            return new ArrayList<>();
        }
        List<ItemStack> out = new ArrayList<>();
        for (RequiredIngredient required : this.computeRequirements(state.recipeContents)) {
            ItemStack copy = required.item.clone();
            copy.setAmount(Math.max(1, required.amount));
            out.add(copy);
        }
        return out;
    }

    public Location getLocation(AltarKey key) {
        AltarState s = this.altars.get(key);
        return s == null ? null : s.loc;
    }

    public boolean isRitualActive(AltarKey key) {
        AltarState s = this.altars.get(key);
        return s != null && s.ritualActive;
    }

    public void setRecipe(AltarKey key, ItemStack[] contents) {
        AltarState altar = this.altars.get(key);
        if (altar != null && !altar.ritualActive) {
            ItemStack[] copy = new ItemStack[27];

            for (int i = 0; i < copy.length; ++i) {
                if (contents != null && contents.length > i && contents[i] != null && !contents[i].getType().isAir()) {
                    copy[i] = contents[i].clone();
                }
            }

            altar.recipeContents = copy;
            Bukkit.getScheduler().runTask(this.plugin, () -> this.refreshVisuals(altar.loc));
            this.saveToYaml();
        }
    }

    public boolean isNormalisePlayerHeads() {
        return this.plugin.getConfig().getBoolean("altar.normalise-player-heads", true);
    }

    public AltarKey saveOrUpdateAltar(Location loc, ItemStack resultItem) {
        if (loc == null || loc.getWorld() == null) {
            return null;
        }
        if (resultItem == null || resultItem.getType().isAir()) {
            return null;
        }
        Location blockLoc = loc.getBlock().getLocation();
        AltarKey key = AltarKey.of(blockLoc);
        AltarState existing = this.altars.get(key);
        if (existing != null) {
            if (existing.ritualActive) {
                return null;
            }

            existing.loc = blockLoc;
            existing.resultItem = resultItem.clone();
            if (existing.recipeContents == null) {
                existing.recipeContents = new ItemStack[27];
            }

            Bukkit.getScheduler().runTask(this.plugin, () -> {
                existing.display.purgeNearbyDisplays();
                existing.display.startOrRefresh(existing.resultItem, this.computeRequirements(existing.recipeContents));
            });
        } else {
            AltarState state = new AltarState(this.plugin, blockLoc);
            state.resultItem = resultItem.clone();
            state.recipeContents = new ItemStack[27];
            this.altars.put(state.key, state);
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                state.display.purgeNearbyDisplays();
                state.display.startOrRefresh(state.resultItem, this.computeRequirements(state.recipeContents));
            });
        }

        this.saveToYaml();
        return key;
    }

    public void clearAltar(Location loc) {
        AltarState altar = this.getAt(loc);
        if (altar != null) {
            this.cancelRitual(altar, "Altar removed.");
            this.destroyAndRemoveAltar(altar);
            this.saveToYaml();
        }
    }

    public int clearAllAltars() {
        int count = 0;

        for (AltarState altar : new ArrayList<>(this.altars.values())) {
            try {
                this.cancelRitual(altar, "Altar removed.");
                this.destroyAndRemoveAltar(altar);
                ++count;
            } catch (Throwable t) {
                this.plugin.getLogger().warning("Failed clearing altar at " + safeLoc(altar.loc) + ": " + t.getMessage());
            }
        }

        this.saveToYaml();
        return count;
    }

    // ── Persistence (YAML) ──

    public void loadFromYaml() {
        this.altars.values().forEach(this::stopEverythingFor);
        this.altars.clear();
        if (this.altarsFile == null || !this.altarsFile.exists()) {
            return;
        }

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(this.altarsFile);
        ConfigurationSection root = yaml.getConfigurationSection("altars");
        if (root == null) {
            return;
        }

        for (String id : root.getKeys(false)) {
            ConfigurationSection sec = root.getConfigurationSection(id);
            if (sec == null) {
                continue;
            }
            String worldName = sec.getString("world");
            String worldId = sec.getString("worldId");
            World w = worldName != null ? Bukkit.getWorld(worldName) : null;
            if (w == null && worldId != null) {
                try {
                    w = Bukkit.getWorld(UUID.fromString(worldId));
                } catch (Throwable ignored) {
                }
            }
            if (w == null) {
                this.plugin.getLogger().warning("Altar world not loaded (world=" + worldName + ", id=" + worldId + "). Skipping.");
                continue;
            }

            Location loc = new Location(w, sec.getInt("x"), sec.getInt("y"), sec.getInt("z")).getBlock().getLocation();
            ItemStack result = decodeItem(sec.getString("result"));
            if (result == null || result.getType().isAir()) {
                this.plugin.getLogger().warning("Skipping altar at " + safeLoc(loc) + " because result item could not be decoded.");
                continue;
            }

            AltarState state = new AltarState(this.plugin, loc);
            state.resultItem = result;
            state.recipeContents = decodeItemArray(sec.getStringList("recipe"), 27);
            if (state.recipeContents == null) {
                state.recipeContents = new ItemStack[27];
            }
            this.altars.put(state.key, state);
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                state.display.purgeNearbyDisplays();
                state.display.startOrRefresh(state.resultItem, this.computeRequirements(state.recipeContents));
            });
        }
    }

    private void saveToYaml() {
        if (this.altarsFile == null) {
            return;
        }
        if (!this.plugin.getDataFolder().exists() && !this.plugin.getDataFolder().mkdirs()) {
            this.plugin.getLogger().severe("Could not create plugin data folder.");
            return;
        }

        YamlConfiguration yaml = new YamlConfiguration();
        int idx = 0;
        for (AltarState altar : this.altars.values()) {
            if (altar.loc == null || altar.loc.getWorld() == null || altar.resultItem == null || altar.resultItem.getType().isAir()) {
                continue;
            }
            String path = "altars." + idx++;
            yaml.set(path + ".world", altar.loc.getWorld().getName());
            yaml.set(path + ".worldId", altar.loc.getWorld().getUID().toString());
            yaml.set(path + ".x", altar.loc.getBlockX());
            yaml.set(path + ".y", altar.loc.getBlockY());
            yaml.set(path + ".z", altar.loc.getBlockZ());
            yaml.set(path + ".result", encodeItem(altar.resultItem));
            yaml.set(path + ".recipe", encodeItemArray(altar.recipeContents));
        }

        try {
            yaml.save(this.altarsFile);
        } catch (Throwable t) {
            this.plugin.getLogger().severe("Failed to write altars.yml: " + t.getMessage());
        }
    }

    // ── Ritual ──

    public boolean tryStartRitual(Player player, Location altarBlockLocation) {
        if (player == null || altarBlockLocation == null) {
            return false;
        }
        AltarState altar = this.getAt(altarBlockLocation);
        if (altar == null) {
            player.sendMessage(ChatColor.RED + "That is not an altar.");
            return false;
        } else if (altar.ritualActive) {
            player.sendMessage(ChatColor.RED + "A ritual is already in progress at this altar.");
            return false;
        } else if (altar.resultItem == null || altar.resultItem.getType().isAir()) {
            player.sendMessage(ChatColor.RED + "This altar has no forged item set.");
            return false;
        }

        List<RequiredIngredient> requirements = this.computeRequirements(altar.recipeContents);
        if (requirements.isEmpty()) {
            player.sendMessage(ChatColor.RED + "This altar has no recipe set.");
            return false;
        }

        for (RequiredIngredient req : requirements) {
            if (!this.hasAtLeast(player, req.item, req.amount)) {
                player.sendMessage(ChatColor.RED + "Missing: " + req.amount + "x " + itemNameForChat(req.item));
                return false;
            }
        }

        for (RequiredIngredient req : requirements) {
            this.removeAmount(player, req.item, req.amount);
        }

        altar.ritualActive = true;
        altar.ritualOwner = player.getUniqueId();
        int seconds = Math.max(1, this.plugin.getConfig().getInt("altar.ritual-seconds", 900));
        this.announceRitualStart(player, altar.resultItem, altar.loc, seconds);
        this.startBossBar(altar, altar.resultItem, seconds);
        altar.display.onRitualStartedVfx();
        if (seconds > 5) {
            altar.finishWarningTask = Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                altar.finishWarningTask = null;
                altar.display.startFinishWarningVfx();
            }, ((long) seconds - 5L) * 20L);
        } else {
            altar.display.startFinishWarningVfx();
        }

        altar.ritualTask = Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
            altar.ritualTask = null;
            if (this.altars.containsKey(altar.key)) {
                altar.ritualActive = false;
                this.cancelFinishWarningTask(altar);
                this.stopBossBar(altar);
                altar.display.playFinishSpark();
                World w = altar.loc.getWorld();
                if (w == null) {
                    altar.ritualOwner = null;
                    this.destroyAndRemoveAltar(altar);
                    this.saveToYaml();
                } else {
                    Location spawnLoc = altar.loc.clone().add(0.5F, 1.05, 0.5F);
                    w.strikeLightningEffect(spawnLoc);
                    w.playSound(spawnLoc, Sound.ENTITY_GENERIC_EXPLODE, 2.2F, 0.9F);
                    w.playSound(spawnLoc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 2.5F, 1.0F);
                    ItemStack reward = altar.resultItem.clone();
                    UUID owner = altar.ritualOwner;
                    w.dropItem(spawnLoc, reward, (item) -> {
                        item.setVelocity(new Vector(0, 0, 0));
                        item.setPickupDelay(20);
                        if (owner != null) {
                            item.setOwner(owner);
                        }
                    });
                    Bukkit.broadcastMessage(ChatColor.DARK_RED + "" + ChatColor.BOLD + "ALTAR" + ChatColor.GRAY + " ➜ " + ChatColor.GREEN + itemNameForChat(reward) + ChatColor.GRAY + " has been forged at " + ChatColor.YELLOW + w.getName() + ChatColor.GRAY + " " + ChatColor.YELLOW + altar.loc.getBlockX() + " " + altar.loc.getBlockY() + " " + altar.loc.getBlockZ());
                    Player ownerPlayer = owner == null ? null : Bukkit.getPlayer(owner);
                    altar.ritualOwner = null;
                    if (ownerPlayer != null && ownerPlayer.isOnline()) {
                        ownerPlayer.playSound(ownerPlayer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.0F);
                    }

                    this.destroyAndRemoveAltar(altar);
                    this.saveToYaml();
                }
            }
        }, (long) seconds * 20L);
        return true;
    }

    public void refreshVisuals(Location loc) {
        AltarState altar = this.getAt(loc);
        if (altar != null) {
            if (altar.ritualActive) {
                altar.display.onRitualStartedVfx();
            } else {
                altar.display.startOrRefresh(altar.resultItem, this.computeRequirements(altar.recipeContents));
            }
        }
    }

    private void startDisplayResetTask() {
        this.stopDisplayResetTask();
        this.displayResetTask = Bukkit.getScheduler().runTaskTimer(this.plugin, this::resetAllDisplays, DISPLAY_RESET_INTERVAL_TICKS, DISPLAY_RESET_INTERVAL_TICKS);
    }

    private void stopDisplayResetTask() {
        if (this.displayResetTask != null) {
            this.displayResetTask.cancel();
            this.displayResetTask = null;
        }
    }

    private void resetAllDisplays() {
        for (AltarState altar : this.altars.values()) {
            if (altar != null && !altar.ritualActive && altar.loc != null && altar.loc.getWorld() != null) {
                this.refreshVisuals(altar.loc);
            }
        }
    }

    private AltarState getAt(Location loc) {
        return loc != null && loc.getWorld() != null ? this.altars.get(AltarKey.of(loc.getBlock().getLocation())) : null;
    }

    public boolean isAltarBlock(Location loc) {
        return loc != null && loc.getWorld() != null && this.altars.containsKey(AltarKey.of(loc.getBlock().getLocation()));
    }

    public boolean isRitualActive(Location loc) {
        AltarState altar = this.getAt(loc);
        return altar != null && altar.ritualActive;
    }

    public void cancelRitual(Location loc, String reason) {
        AltarState altar = this.getAt(loc);
        if (altar != null) {
            this.cancelRitual(altar, reason);
        }
    }

    @Override
    public boolean isAltarSet() {
        return !this.altars.isEmpty();
    }

    @Override
    public Location getAltarLocation() {
        return this.altars.values().stream().findFirst().map((a) -> a.loc).orElse(null);
    }

    private void announceRitualStart(Player starter, ItemStack result, Location loc, int seconds) {
        String world = loc.getWorld() == null ? "world" : loc.getWorld().getName();
        Bukkit.broadcastMessage(ChatColor.DARK_RED + "" + ChatColor.BOLD + "ALTAR" + ChatColor.GRAY + " ➜ " + ChatColor.RED + starter.getName() + ChatColor.GRAY + " has begun forging " + ChatColor.RED + itemNameForChat(result) + ChatColor.GRAY + " at " + ChatColor.YELLOW + world + ChatColor.GRAY + " " + ChatColor.YELLOW + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ() + ChatColor.GRAY + " (" + ChatColor.RED + seconds + "s" + ChatColor.GRAY + ")");
    }

    private void startBossBar(final AltarState altar, final ItemStack result, int seconds) {
        this.stopBossBar(altar);
        String title = ChatColor.DARK_RED + "" + ChatColor.BOLD + "Forging: " + ChatColor.RED + itemNameForChat(result);
        altar.ritualBar = Bukkit.createBossBar(title, BarColor.RED, BarStyle.SOLID, new BarFlag[0]);
        altar.ritualBar.setVisible(true);

        for (Player p : Bukkit.getOnlinePlayers()) {
            altar.ritualBar.addPlayer(p);
        }

        final int total = Math.max(1, seconds);
        altar.ritualBar.setProgress(1.0F);
        altar.ritualBarTask = Bukkit.getScheduler().runTaskTimer(this.plugin, new Runnable() {
            int remaining = total;

            public void run() {
                if (altar.ritualBar == null) {
                    this.cancelSelf();
                } else {
                    altar.ritualBar.setTitle(ChatColor.DARK_RED + "" + ChatColor.BOLD + "Forging: " + ChatColor.RED + itemNameForChat(result) + ChatColor.GRAY + " (" + ChatColor.RED + this.remaining + "s" + ChatColor.GRAY + ")");
                    double progress = Math.max(0.0F, Math.min(1.0F, (double) this.remaining / total));
                    altar.ritualBar.setProgress(progress);
                    --this.remaining;
                    if (this.remaining < 0) {
                        this.cancelSelf();
                    }
                }
            }

            private void cancelSelf() {
                if (altar.ritualBarTask != null) {
                    altar.ritualBarTask.cancel();
                    altar.ritualBarTask = null;
                }
            }
        }, 0L, 20L);
    }

    private void stopBossBar(AltarState altar) {
        if (altar.ritualBarTask != null) {
            altar.ritualBarTask.cancel();
            altar.ritualBarTask = null;
        }

        if (altar.ritualBar != null) {
            altar.ritualBar.removeAll();
            altar.ritualBar.setVisible(false);
            altar.ritualBar = null;
        }
    }

    private void cancelFinishWarningTask(AltarState altar) {
        if (altar.finishWarningTask != null) {
            altar.finishWarningTask.cancel();
            altar.finishWarningTask = null;
        }
    }

    private void cancelRitual(AltarState altar, String reason) {
        if (altar.ritualActive) {
            if (altar.ritualTask != null) {
                altar.ritualTask.cancel();
                altar.ritualTask = null;
            }

            this.cancelFinishWarningTask(altar);
            altar.ritualActive = false;
            this.stopBossBar(altar);
            altar.display.stopFinishWarningOnly();
            Player ownerPlayer = altar.ritualOwner == null ? null : Bukkit.getPlayer(altar.ritualOwner);
            altar.ritualOwner = null;
            if (ownerPlayer != null && ownerPlayer.isOnline()) {
                ownerPlayer.sendMessage(ChatColor.RED + "Ritual cancelled. " + ChatColor.GRAY + reason);
                ownerPlayer.playSound(ownerPlayer.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0F, 0.7F);
            }

            Bukkit.broadcastMessage(ChatColor.DARK_RED + "" + ChatColor.BOLD + "ALTAR" + ChatColor.GRAY + " ➜ " + ChatColor.RED + "Ritual cancelled." + ChatColor.GRAY + " " + reason);
        }
    }

    private void destroyAndRemoveAltar(AltarState altar) {
        this.cancelFinishWarningTask(altar);
        this.stopBossBar(altar);
        altar.display.stop();
        altar.display.purgeNearbyDisplays();
        if (altar.loc != null && altar.loc.getWorld() != null) {
            Location fx = altar.loc.clone().add(0.5F, 1.0F, 0.5F);
            altar.loc.getWorld().spawnParticle(Particle.PORTAL, fx, 80, 0.3, 0.5F, 0.3, 0.05);
            altar.loc.getWorld().playSound(fx, Sound.ENTITY_WITHER_SPAWN, 0.6F, 1.8F);
        }

        this.altars.remove(altar.key);
    }

    private void stopEverythingFor(AltarState altar) {
        try {
            this.cancelRitual(altar, "Reloading.");
        } catch (Throwable t) {
            this.plugin.getLogger().warning("Failed to cancel altar ritual during reload: " + t.getMessage());
        }

        try {
            altar.display.stop();
        } catch (Throwable t) {
            this.plugin.getLogger().warning("Failed to stop altar display during reload: " + t.getMessage());
        }

        try {
            this.stopBossBar(altar);
        } catch (Throwable t) {
            this.plugin.getLogger().warning("Failed to stop altar bossbar during reload: " + t.getMessage());
        }
    }

    public void shutdownAndPurge() {
        for (AltarState altar : new ArrayList<>(this.altars.values())) {
            try {
                this.cancelRitual(altar, "Server shutting down.");
            } catch (Throwable t) {
                this.plugin.getLogger().warning("Failed to cancel ritual on shutdown: " + t.getMessage());
            }

            try {
                altar.display.stop();
            } catch (Throwable t) {
                this.plugin.getLogger().warning("Failed to stop display on shutdown: " + t.getMessage());
            }

            try {
                altar.display.purgeNearbyDisplays();
            } catch (Throwable t) {
                this.plugin.getLogger().warning("Failed to purge displays on shutdown: " + t.getMessage());
            }

            try {
                this.stopBossBar(altar);
            } catch (Throwable t) {
                this.plugin.getLogger().warning("Failed to stop bossbar on shutdown: " + t.getMessage());
            }
        }

        this.saveToYaml();
    }

    private List<RequiredIngredient> computeRequirements(ItemStack[] contents) {
        List<RequiredIngredient> req = new ArrayList<>();
        if (contents == null) {
            return req;
        }

        for (ItemStack it : contents) {
            if (it != null && !it.getType().isAir()) {
                RequiredIngredient existing = null;

                for (RequiredIngredient r : req) {
                    if (this.matchesRecipeItem(r.item, it)) {
                        existing = r;
                        break;
                    }
                }

                if (existing != null) {
                    existing.amount += it.getAmount();
                } else {
                    req.add(new RequiredIngredient(it.clone(), it.getAmount()));
                }
            }
        }

        return req;
    }

    private boolean hasAtLeast(Player player, ItemStack required, int amount) {
        int count = 0;

        for (ItemStack it : player.getInventory().getContents()) {
            if (it != null && !it.getType().isAir() && this.matchesRecipeItem(it, required)) {
                count += it.getAmount();
                if (count >= amount) {
                    return true;
                }
            }
        }

        return false;
    }

    private void removeAmount(Player player, ItemStack required, int amount) {
        int toRemove = amount;
        ItemStack[] contents = player.getInventory().getContents();

        for (int i = 0; i < contents.length; ++i) {
            ItemStack it = contents[i];
            if (it != null && !it.getType().isAir() && this.matchesRecipeItem(it, required)) {
                int take = Math.min(it.getAmount(), toRemove);
                it.setAmount(it.getAmount() - take);
                toRemove -= take;
                if (it.getAmount() <= 0) {
                    contents[i] = null;
                }

                if (toRemove <= 0) {
                    break;
                }
            }
        }

        player.getInventory().setContents(contents);
        player.updateInventory();
    }

    private boolean matchesRecipeItem(ItemStack playerItem, ItemStack required) {
        if (playerItem == null || required == null) {
            return false;
        }
        if (playerItem.getType().isAir() || required.getType().isAir()) {
            return false;
        }
        if (playerItem.getType() != required.getType()) {
            return false;
        }
        if (playerItem.getType() == Material.PLAYER_HEAD) {
            return this.isNormalisePlayerHeads() || playerItem.isSimilar(required);
        }

        ItemMeta pm = playerItem.getItemMeta();
        ItemMeta rm = required.getItemMeta();
        String playerName = pm != null && pm.hasDisplayName() ? pm.getDisplayName() : null;
        String requiredName = rm != null && rm.hasDisplayName() ? rm.getDisplayName() : null;
        if (!Objects.equals(playerName, requiredName)) {
            return false;
        }

        PersistentDataContainer pc = pm == null ? null : pm.getPersistentDataContainer();
        PersistentDataContainer rc = rm == null ? null : rm.getPersistentDataContainer();
        return this.pdcMatches(pc, rc);
    }

    // ── PDC ingredient matching ──

    /**
     * Types probed when reading a PDC value whose type we don't know up front. A container is
     * typed, so a value cannot be read without naming its {@link PersistentDataType}; we try each
     * in turn until one reports the key present. The failure mode is a missed exotic type rather
     * than a silently wrong comparison.
     */
    private static final PersistentDataType<?, ?>[] PROBE_TYPES = {
            PersistentDataType.STRING, PersistentDataType.INTEGER, PersistentDataType.BYTE,
            PersistentDataType.DOUBLE, PersistentDataType.LONG, PersistentDataType.FLOAT,
            PersistentDataType.SHORT, PersistentDataType.BYTE_ARRAY,
            PersistentDataType.INTEGER_ARRAY, PersistentDataType.LONG_ARRAY,
            PersistentDataType.TAG_CONTAINER
    };

    /**
     * Whether the player's item carries everything the recipe's item demands in its PDC, so that
     * items tagged by <em>any</em> plugin can be required as altar ingredients — not just ones
     * using a key of ours.
     *
     * <p>The comparison is deliberately <b>asymmetric</b>: the rule is "the player's item must
     * carry at least what the recipe demands", not "the two containers must be identical". An
     * empty requirement therefore matches anything. That is the compatibility rule that keeps
     * every existing vanilla-ingredient altar working — if an empty requirement demanded an empty
     * player container, any ingredient that had ever picked up a tag from another plugin (a shop
     * tag, a soulbound marker, an auction key) would stop matching.</p>
     */
    private boolean pdcMatches(PersistentDataContainer player, PersistentDataContainer required) {
        if (required == null || required.isEmpty()) {
            return true;
        }
        if (player == null) {
            return false;
        }
        for (NamespacedKey key : required.getKeys()) {
            if (this.isIgnored(key)) {
                continue;
            }
            if (!copyValueEquals(player, required, key)) {
                return false;
            }
        }
        return true;
    }

    /** Compares one key's value across both containers, probing for its type. */
    private static boolean copyValueEquals(PersistentDataContainer player, PersistentDataContainer required,
                                           NamespacedKey key) {
        for (PersistentDataType<?, ?> type : PROBE_TYPES) {
            Object requiredValue = readOrNull(required, key, type);
            if (requiredValue == null) {
                continue;
            }
            Object playerValue = readOrNull(player, key, type);
            // deepEquals, not equals: equals on a byte[] compares identity and would never match.
            return playerValue != null && Objects.deepEquals(requiredValue, playerValue);
        }
        // A type we can't probe. Require the player's item to at least carry the key rather than
        // silently accepting anything.
        return player.has(key);
    }

    /** Reads a value, or null when the key is absent or stored under a different type. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object readOrNull(PersistentDataContainer container, NamespacedKey key,
                                     PersistentDataType<?, ?> type) {
        try {
            PersistentDataType raw = type;
            return container.has(key, raw) ? container.get(key, raw) : null;
        } catch (IllegalArgumentException | ClassCastException ex) {
            return null; // stored under an incompatible type
        }
    }

    /** True if this key is on the configured skip list (exact match or a namespace wildcard). */
    private boolean isIgnored(NamespacedKey key) {
        if (key == null) {
            return false;
        }
        return this.ignoredPdcNamespaces.contains(key.getNamespace())
                || this.ignoredPdcKeys.contains(key.toString());
    }

    /**
     * (Re)parses {@code altar.ignored-pdc-keys}. Entries are {@code namespace:key} or
     * {@code namespace:*}; malformed entries are logged as a WARNING and skipped rather than
     * throwing, so one bad line can't take the altar system down.
     */
    public void reloadIgnoredPdcKeys() {
        this.ignoredPdcKeys.clear();
        this.ignoredPdcNamespaces.clear();
        for (String raw : this.plugin.getConfig().getStringList("altar.ignored-pdc-keys")) {
            if (raw == null || raw.trim().isEmpty()) {
                continue;
            }
            String entry = raw.trim().toLowerCase(Locale.ROOT);
            int colon = entry.indexOf(':');
            String key = colon < 0 ? "" : entry.substring(colon + 1);
            if (colon <= 0 || key.isEmpty() || key.indexOf(':') >= 0) {
                this.plugin.getLogger().warning("Ignoring malformed altar.ignored-pdc-keys entry \""
                        + raw + "\" — expected \"namespace:key\" or \"namespace:*\".");
                continue;
            }
            String namespace = entry.substring(0, colon);
            if (key.equals("*")) {
                this.ignoredPdcNamespaces.add(namespace);
            } else {
                this.ignoredPdcKeys.add(namespace + ":" + key);
            }
        }
    }

    // ── Item (de)serialisation ──

    private static String encodeItem(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             BukkitObjectOutputStream oos = new BukkitObjectOutputStream(baos)) {
            oos.writeObject(item);
            oos.flush();
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Throwable t) {
            return null;
        }
    }

    private static ItemStack decodeItem(String b64) {
        if (b64 == null || b64.isEmpty()) {
            return null;
        }
        try (ByteArrayInputStream bais = new ByteArrayInputStream(Base64.getDecoder().decode(b64));
             BukkitObjectInputStream ois = new BukkitObjectInputStream(bais)) {
            Object o = ois.readObject();
            return o instanceof ItemStack ? (ItemStack) o : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static List<String> encodeItemArray(ItemStack[] items) {
        List<String> out = new ArrayList<>();
        if (items == null) {
            return out;
        }
        for (ItemStack it : items) {
            String enc = encodeItem(it);
            out.add(enc == null ? "" : enc);
        }
        return out;
    }

    private static ItemStack[] decodeItemArray(List<String> list, int size) {
        if (list == null) {
            return null;
        }
        ItemStack[] out = new ItemStack[size];
        for (int i = 0; i < out.length; ++i) {
            if (list.size() > i) {
                out[i] = decodeItem(list.get(i));
            }
        }
        return out;
    }

    private static String pretty(Material mat) {
        String s = mat.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        String[] parts = s.split(" ");
        StringBuilder out = new StringBuilder();

        for (String part : parts) {
            if (!part.isEmpty()) {
                out.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)).append(" ");
            }
        }

        return out.toString().trim();
    }

    public static String itemNameForChat(ItemStack item) {
        if (item == null) {
            return "item";
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.hasDisplayName() ? ChatColor.stripColor(meta.getDisplayName()) : pretty(item.getType());
    }

    // ── Boss bar membership (called from the listener on join/quit) ──

    public void bossBarAddPlayer(Player p) {
        if (p != null) {
            for (AltarState altar : this.altars.values()) {
                if (altar.ritualBar != null) {
                    altar.ritualBar.addPlayer(p);
                }
            }
        }
    }

    public void bossBarRemovePlayer(Player p) {
        if (p != null) {
            for (AltarState altar : this.altars.values()) {
                if (altar.ritualBar != null) {
                    altar.ritualBar.removePlayer(p);
                }
            }
        }
    }

    private static String safeLoc(Location loc) {
        if (loc != null && loc.getWorld() != null) {
            return loc.getWorld().getName() + " " + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ();
        }
        return "unknown";
    }

    private void purgeAllTaggedDisplays() {
        for (World world : Bukkit.getWorlds()) {
            world.getEntities().stream()
                    .filter((ent) -> ent instanceof ItemDisplay || ent instanceof TextDisplay)
                    .filter((ent) -> {
                        var tags = ent.getScoreboardTags();
                        return tags.contains("enyo_altar_display") || tags.contains("enyo_altar_item_display") || tags.contains("enyo_altar_text_display");
                    })
                    .forEach((ent) -> {
                        try {
                            ent.remove();
                        } catch (Throwable ignored) {
                        }
                    });
        }
    }

    // ── Nested types ──

    static final class AltarState {
        final AltarKey key;
        Location loc;
        ItemStack resultItem;
        ItemStack[] recipeContents;
        boolean ritualActive = false;
        UUID ritualOwner;
        BukkitTask ritualTask;
        BukkitTask finishWarningTask;
        BossBar ritualBar;
        BukkitTask ritualBarTask;
        final AltarDisplayController display;

        AltarState(JavaPlugin plugin, Location loc) {
            this.loc = loc;
            this.key = AltarKey.of(loc);
            this.display = new AltarDisplayController(plugin, new PerAltarView(this));
        }
    }

    static final class PerAltarView implements AltarView {
        private final AltarState altar;

        PerAltarView(AltarState altar) {
            this.altar = altar;
        }

        public boolean isAltarSet() {
            return this.altar.loc != null && this.altar.loc.getWorld() != null;
        }

        public Location getAltarLocation() {
            return this.altar.loc;
        }
    }

    static final class RequiredIngredient {
        final ItemStack item;
        int amount;

        RequiredIngredient(ItemStack item, int amount) {
            this.item = item;
            this.amount = amount;
        }
    }

    public record AltarKey(UUID worldId, int x, int y, int z) {
        public static AltarKey of(Location l) {
            Objects.requireNonNull(l, "location");
            Objects.requireNonNull(l.getWorld(), "world");
            return new AltarKey(l.getWorld().getUID(), l.getBlockX(), l.getBlockY(), l.getBlockZ());
        }
    }
}
