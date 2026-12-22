package me.Beheld.smpUtils.altar;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

/**
 * Core altar logic: per-block altars that forge a result item from a recipe of ingredients via a
 * timed ritual. Persisted to altars.yml, including rituals in progress, which pause while the
 * server is down and carry on afterwards. Items are Base64-encoded with {@link BukkitObjectOutputStream}.
 */
public final class AltarManager {

    /** Longest ritual that can be set, in seconds (one day). */
    public static final int MAX_SECONDS = 86400;
    /** How often a running ritual's remaining time is written to disk, in seconds. */
    private static final int SAVE_EVERY = 30;
    /** How close a player has to be to start a ritual. */
    private static final double START_REACH = 8.0;
    /** Largest "stay nearby" radius that can be set. */
    public static final int MAX_STAY_RADIUS = 64;
    /** Seconds the starter may be away before a stay-nearby ritual is cancelled. */
    public static final int STAY_GRACE = 5;

    private final JavaPlugin plugin;
    private final Map<AltarKey, AltarState> altars = new LinkedHashMap<>();
    /** Altars whose world isn't loaded or whose item can't be read: written back untouched. */
    private final List<Map<String, Object>> unreadable = new ArrayList<>();
    private File altarsFile;
    // PDC keys skipped when matching altar ingredients: exact "namespace:key" entries and
    // "namespace:*" wildcard namespaces. Parsed once on enable from altar.ignored-pdc-keys.
    private final Set<String> ignoredPdcKeys = new HashSet<>();
    private final Set<String> ignoredPdcNamespaces = new HashSet<>();

    public AltarManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        this.reloadIgnoredPdcKeys();
        this.altarsFile = new File(this.plugin.getDataFolder(), "altars.yml");
        AltarDisplayController.purgeLoaded();
        this.loadFromYaml();
    }

    /** Saves running rituals with their remaining time, then removes every display and boss bar. */
    public void disable() {
        this.saveToYaml();
        this.altars.values().forEach(this::stopQuietly);
    }

    AltarState getState(AltarKey key) {
        return this.altars.get(key);
    }

    // ── Accessors for the menus ──

    public Collection<AltarKey> getAltarKeys() {
        return new ArrayList<>(this.altars.keySet());
    }

    public ItemStack getResultItem(AltarKey key) {
        AltarState s = this.altars.get(key);
        return s == null ? null : s.resultItem.clone();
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
        return s != null && s.ritual != null;
    }

    /** How long this altar's ritual takes: its own setting, or the server default. */
    public int getSeconds(AltarKey key) {
        AltarState s = this.altars.get(key);
        return s != null && s.seconds > 0 ? s.seconds : this.defaultSeconds();
    }

    private int defaultSeconds() {
        return Math.clamp(this.plugin.getConfig().getInt("altar.ritual-seconds", 900), 1, MAX_SECONDS);
    }

    public void setSeconds(AltarKey key, int seconds) {
        AltarState s = this.altars.get(key);
        if (s == null) return;
        s.seconds = Math.clamp(seconds, 1, MAX_SECONDS);
        this.saveToYaml();
    }

    /** How close the starter must stay during the ritual, in blocks; 0 means they can leave. */
    public int getStayRadius(AltarKey key) {
        AltarState s = this.altars.get(key);
        return s == null ? 0 : s.stayRadius;
    }

    public void setStayRadius(AltarKey key, int blocks) {
        AltarState s = this.altars.get(key);
        if (s == null) return;
        s.stayRadius = Math.clamp(blocks, 0, MAX_STAY_RADIUS);
        this.saveToYaml();
    }

    /** Whether the altar stays after forging. Otherwise it is used up. */
    public boolean isReusable(AltarKey key) {
        AltarState s = this.altars.get(key);
        return s != null && s.reusable;
    }

    public void setReusable(AltarKey key, boolean reusable) {
        AltarState s = this.altars.get(key);
        if (s == null) return;
        s.reusable = reusable;
        this.saveToYaml();
    }

    public void setRecipe(AltarKey key, ItemStack[] contents) {
        AltarState altar = this.altars.get(key);
        if (altar != null && altar.ritual == null) {
            ItemStack[] copy = new ItemStack[27];

            for (int i = 0; i < copy.length; ++i) {
                if (contents != null && contents.length > i && contents[i] != null && !contents[i].getType().isAir()) {
                    copy[i] = contents[i].clone();
                }
            }

            altar.recipeContents = copy;
            this.showIdle(altar);
            this.saveToYaml();
        }
    }

    public boolean isNormalisePlayerHeads() {
        return this.plugin.getConfig().getBoolean("altar.normalise-player-heads", true);
    }

    public AltarKey saveOrUpdateAltar(Location loc, ItemStack resultItem) {
        if (loc == null || loc.getWorld() == null || resultItem == null || resultItem.getType().isAir()) {
            return null;
        }
        Location blockLoc = loc.getBlock().getLocation();
        AltarState altar = this.altars.computeIfAbsent(AltarKey.of(blockLoc), k -> new AltarState(this.plugin, blockLoc));
        if (altar.ritual != null) {
            return null;
        }
        altar.resultItem = resultItem.clone();
        this.showIdle(altar);
        this.saveToYaml();
        return altar.key;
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

    private void loadFromYaml() {
        if (!this.altarsFile.exists()) {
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
            World w = worldName != null ? Bukkit.getWorld(worldName) : null;
            if (w == null) {
                UUID worldId = parseUuid(sec.getString("worldId"));
                w = worldId == null ? null : Bukkit.getWorld(worldId);
            }
            if (w == null) {
                this.plugin.getLogger().warning("Altar world '" + worldName + "' is not loaded. Keeping its altar for later.");
                this.unreadable.add(sec.getValues(true));
                continue;
            }

            Location loc = new Location(w, sec.getInt("x"), sec.getInt("y"), sec.getInt("z"));
            ItemStack result = decodeItem(sec.getString("result"));
            if (result == null || result.getType().isAir()) {
                this.plugin.getLogger().warning("Skipping altar at " + safeLoc(loc) + " because result item could not be decoded.");
                this.unreadable.add(sec.getValues(true));
                continue;
            }

            AltarState state = new AltarState(this.plugin, loc);
            state.resultItem = result;
            state.recipeContents = decodeItemArray(sec.getStringList("recipe"), 27);
            state.seconds = Math.clamp(sec.getInt("seconds", 0), 0, MAX_SECONDS);
            state.reusable = sec.getBoolean("reusable", false);
            state.stayRadius = Math.clamp(sec.getInt("stay-radius", 0), 0, MAX_STAY_RADIUS);
            this.altars.put(state.key, state);

            ConfigurationSection saved = sec.getConfigurationSection("ritual");
            if (saved == null) {
                this.showIdle(state);
                continue;
            }
            List<String> items = saved.getStringList("items");
            List<ItemStack> consumed = new ArrayList<>();
            for (ItemStack item : decodeItemArray(items, items.size())) {
                if (item != null) consumed.add(item);
            }
            int total = Math.max(1, saved.getInt("total", 1));
            state.ritual = new Ritual(parseUuid(saved.getString("owner")), saved.getString("owner-name", "Someone"),
                    total, consumed);
            state.ritual.remaining = Math.clamp(saved.getInt("remaining", 1), 1, total);
            this.runRitual(state, false);
            this.plugin.getLogger().info("Resumed the altar ritual at " + safeLoc(loc) + " with "
                    + formatTime(state.ritual.remaining) + " left.");
        }
    }

    private static UUID parseUuid(String text) {
        try {
            return text == null ? null : UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            return null;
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
            String path = "altars." + idx++;
            yaml.set(path + ".world", altar.loc.getWorld().getName());
            yaml.set(path + ".worldId", altar.loc.getWorld().getUID().toString());
            yaml.set(path + ".x", altar.loc.getBlockX());
            yaml.set(path + ".y", altar.loc.getBlockY());
            yaml.set(path + ".z", altar.loc.getBlockZ());
            yaml.set(path + ".result", encodeItem(altar.resultItem));
            yaml.set(path + ".recipe", encodeItemArray(altar.recipeContents));
            yaml.set(path + ".seconds", altar.seconds);
            yaml.set(path + ".reusable", altar.reusable);
            yaml.set(path + ".stay-radius", altar.stayRadius);
            Ritual ritual = altar.ritual;
            if (ritual != null) {
                yaml.set(path + ".ritual.owner", ritual.owner == null ? null : ritual.owner.toString());
                yaml.set(path + ".ritual.owner-name", ritual.ownerName);
                yaml.set(path + ".ritual.total", ritual.total);
                yaml.set(path + ".ritual.remaining", ritual.remaining);
                yaml.set(path + ".ritual.items", encodeItemArray(ritual.consumed.toArray(ItemStack[]::new)));
            }
        }
        for (Map<String, Object> raw : this.unreadable) {
            String path = "altars." + idx++;
            raw.forEach((key, value) -> {
                if (!(value instanceof ConfigurationSection)) yaml.set(path + "." + key, value);
            });
        }

        try {
            yaml.save(this.altarsFile);
        } catch (Throwable t) {
            this.plugin.getLogger().severe("Failed to write altars.yml: " + t.getMessage());
        }
    }

    // ── Ritual ──

    /** What a player has towards one ingredient of an altar's recipe. */
    public record Progress(ItemStack item, int have, int need) {
        public boolean complete() {
            return this.have >= this.need;
        }
    }

    public List<Progress> progress(Player player, AltarKey key) {
        AltarState altar = this.altars.get(key);
        if (altar == null) {
            return List.of();
        }
        List<RequiredIngredient> requirements = this.computeRequirements(altar.recipeContents);
        int[] have = this.allocate(player, requirements, null);
        List<Progress> out = new ArrayList<>();
        for (int i = 0; i < have.length; i++) {
            out.add(new Progress(requirements.get(i).item.clone(), have[i], requirements.get(i).amount));
        }
        return out;
    }

    /** One line about the ritual running at an altar, or null when there is none. */
    public Component ritualStatus(AltarKey key) {
        AltarState altar = this.altars.get(key);
        if (altar == null || altar.ritual == null) {
            return null;
        }
        return Component.text(altar.ritual.ownerName + " is forging ", NamedTextColor.GRAY)
                .append(Component.text(itemNameForChat(altar.resultItem), NamedTextColor.RED))
                .append(Component.text(" here: " + formatTime(altar.ritual.remaining) + " left.", NamedTextColor.GRAY));
    }

    public boolean tryStartRitual(Player player, Location altarBlockLocation) {
        AltarState altar = this.getAt(altarBlockLocation);
        if (altar == null) {
            player.sendMessage(Component.text("That is not an altar.", NamedTextColor.RED));
            return false;
        }
        if (altar.ritual != null) {
            player.sendMessage(this.ritualStatus(altar.key));
            return false;
        }
        if (!player.getWorld().equals(altar.loc.getWorld())
                || player.getLocation().distanceSquared(center(altar, 0.5)) > START_REACH * START_REACH) {
            player.sendMessage(Component.text("You are too far away from the altar.", NamedTextColor.RED));
            return false;
        }

        List<RequiredIngredient> requirements = this.computeRequirements(altar.recipeContents);
        if (requirements.isEmpty()) {
            player.sendMessage(Component.text("This altar has no recipe set.", NamedTextColor.RED));
            return false;
        }

        int[] have = this.allocate(player, requirements, null);
        boolean missing = false;
        for (int i = 0; i < have.length; i++) {
            RequiredIngredient req = requirements.get(i);
            if (have[i] < req.amount) {
                if (!missing) player.sendMessage(Component.text("You are missing:", NamedTextColor.RED));
                missing = true;
                player.sendMessage(Component.text(" • " + (req.amount - have[i]) + "x ", NamedTextColor.GRAY)
                        .append(Component.text(itemNameForChat(req.item), NamedTextColor.WHITE)));
            }
        }
        if (missing) {
            return false;
        }

        List<ItemStack> consumed = new ArrayList<>();
        this.allocate(player, requirements, consumed);
        altar.ritual = new Ritual(player.getUniqueId(), player.getName(), this.getSeconds(altar.key), consumed);
        this.saveToYaml();
        this.runRitual(altar, true);
        broadcast(Component.text(player.getName(), NamedTextColor.RED)
                .append(Component.text(" has begun forging ", NamedTextColor.GRAY))
                .append(Component.text(itemNameForChat(altar.resultItem), NamedTextColor.RED))
                .append(at(altar))
                .append(Component.text(" (" + formatTime(altar.ritual.total) + ")", NamedTextColor.GRAY)));
        return true;
    }

    /** Shows and ticks {@code altar.ritual}, whether it has just begun or is being resumed. */
    private void runRitual(AltarState altar, boolean begun) {
        Ritual ritual = altar.ritual;
        ritual.bar = BossBar.bossBar(Component.empty(), 1.0f, BossBar.Color.RED, BossBar.Overlay.PROGRESS);
        this.updateBar(altar);
        Bukkit.getOnlinePlayers().forEach(p -> p.showBossBar(ritual.bar));
        altar.display.showRitual(altar.resultItem, this.computeRequirements(altar.recipeContents),
                ritual.ownerName, ritual.total, ritual.remaining, begun);
        ritual.task = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> this.tickRitual(altar), 20L, 20L);
    }

    private void tickRitual(AltarState altar) {
        Ritual ritual = altar.ritual;
        ritual.remaining--;
        if (ritual.remaining <= 0) {
            this.completeRitual(altar);
            return;
        }
        if (!this.starterStayed(altar)) {
            return;
        }
        this.updateBar(altar);
        altar.display.setRemaining(ritual.remaining);
        if (ritual.remaining == 60 && ritual.total > 120) {
            broadcast(Component.text(itemNameForChat(altar.resultItem), NamedTextColor.RED)
                    .append(Component.text(" will be forged in 1 minute", NamedTextColor.GRAY))
                    .append(at(altar)));
        }
        if (ritual.remaining % SAVE_EVERY == 0) {
            this.saveToYaml();
        }
    }

    /**
     * For altars that need their starter nearby: counts the seconds they are away (offline, dead or
     * too far) and cancels the ritual once that passes {@link #STAY_GRACE}. The grace also covers the
     * blast that throws everyone back when a ritual begins. Returns false if the ritual was cancelled.
     */
    private boolean starterStayed(AltarState altar) {
        Ritual ritual = altar.ritual;
        int radius = altar.stayRadius;
        if (radius <= 0) {
            return true;
        }
        Player starter = ritual.owner == null ? null : Bukkit.getPlayer(ritual.owner);
        boolean near = starter != null && !starter.isDead() && starter.getWorld().equals(altar.loc.getWorld())
                && starter.getLocation().distanceSquared(center(altar, 0.5)) <= (double) radius * radius;
        if (near) {
            if (ritual.away > 0 && starter != null) {
                starter.sendActionBar(Component.text("Back at the altar", NamedTextColor.GREEN));
            }
            ritual.away = 0;
            return true;
        }
        ritual.away++;
        if (ritual.away > STAY_GRACE) {
            this.cancelRitual(altar, ritual.ownerName + " left the altar.");
            this.showIdle(altar);
            this.saveToYaml();
            return false;
        }
        if (starter != null) {
            starter.sendActionBar(Component.text("Get back within " + radius + " blocks of the altar: "
                    + (STAY_GRACE - ritual.away + 1) + "s", NamedTextColor.RED));
        }
        return true;
    }

    private void updateBar(AltarState altar) {
        Ritual ritual = altar.ritual;
        ritual.bar.name(Component.text("Forging: ", NamedTextColor.DARK_RED, TextDecoration.BOLD)
                .append(Component.text(itemNameForChat(altar.resultItem), NamedTextColor.RED))
                .append(Component.text(" (" + formatTime(ritual.remaining) + ")", NamedTextColor.GRAY)
                        .decoration(TextDecoration.BOLD, false)));
        ritual.bar.progress(Math.clamp((float) ritual.remaining / ritual.total, 0.0f, 1.0f));
    }

    private void completeRitual(AltarState altar) {
        UUID owner = altar.ritual.owner;
        this.endRitual(altar);

        World w = altar.loc.getWorld();
        Location spawnLoc = center(altar, 1.05);
        altar.display.playFinishSpark();
        w.strikeLightningEffect(spawnLoc);
        w.playSound(spawnLoc, Sound.ENTITY_GENERIC_EXPLODE, 2.2F, 0.9F);
        w.playSound(spawnLoc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 2.5F, 1.0F);
        drop(spawnLoc, altar.resultItem.clone(), owner);
        broadcast(Component.text(itemNameForChat(altar.resultItem), NamedTextColor.GREEN)
                .append(Component.text(" has been forged", NamedTextColor.GRAY))
                .append(at(altar)));
        Player ownerPlayer = owner == null ? null : Bukkit.getPlayer(owner);
        if (ownerPlayer != null) {
            ownerPlayer.playSound(ownerPlayer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.0F);
        }

        if (altar.reusable) {
            this.showIdle(altar);
        } else {
            this.destroyAndRemoveAltar(altar);
        }
        this.saveToYaml();
    }

    /** Drops an item that only {@code owner} can take, and that can't despawn or be destroyed. */
    private static void drop(Location where, ItemStack stack, UUID owner) {
        where.getWorld().dropItem(where, stack, (item) -> {
            item.setVelocity(new Vector(0, 0, 0));
            item.setPickupDelay(20);
            item.setUnlimitedLifetime(true);
            item.setInvulnerable(true);
            if (owner != null) {
                item.setOwner(owner);
            }
        });
    }

    /** Clears a ritual's timer and boss bar without deciding what happens to its items. */
    private void endRitual(AltarState altar) {
        Ritual ritual = altar.ritual;
        altar.ritual = null;
        ritual.task.cancel();
        Bukkit.getOnlinePlayers().forEach(p -> p.hideBossBar(ritual.bar));
    }

    /** Stops a ritual early and gives its ingredients back. */
    private void cancelRitual(AltarState altar, String reason) {
        Ritual ritual = altar.ritual;
        if (ritual == null) {
            return;
        }
        this.endRitual(altar);
        Player owner = ritual.owner == null ? null : Bukkit.getPlayer(ritual.owner);
        for (ItemStack item : ritual.consumed) {
            if (owner == null) {
                drop(center(altar, 1.05), item, ritual.owner);
            } else {
                for (ItemStack left : owner.getInventory().addItem(item).values()) {
                    drop(owner.getLocation(), left, ritual.owner);
                }
            }
        }
        if (owner != null) {
            owner.sendMessage(Component.text("Your ingredients were returned.", NamedTextColor.GREEN));
            owner.playSound(owner.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1.0F, 0.7F);
        }
        broadcast(Component.text("Ritual cancelled. ", NamedTextColor.RED)
                .append(Component.text(reason, NamedTextColor.GRAY)));
    }

    private void showIdle(AltarState altar) {
        altar.display.showIdle(altar.resultItem, this.computeRequirements(altar.recipeContents));
    }

    private AltarState getAt(Location loc) {
        return loc != null && loc.getWorld() != null ? this.altars.get(AltarKey.of(loc)) : null;
    }

    public boolean isAltarBlock(Location loc) {
        return this.getAt(loc) != null;
    }

    public boolean isRitualActive(Location loc) {
        AltarState altar = this.getAt(loc);
        return altar != null && altar.ritual != null;
    }

    private static void broadcast(Component message) {
        Bukkit.broadcast(Component.text()
                .append(Component.text("ALTAR", NamedTextColor.DARK_RED, TextDecoration.BOLD))
                .append(Component.text(" ➜ ", NamedTextColor.GRAY))
                .append(message)
                .build());
    }

    /** " at world x y z" */
    private static Component at(AltarState altar) {
        return Component.text(" at ", NamedTextColor.GRAY)
                .append(Component.text(safeLoc(altar.loc), NamedTextColor.YELLOW));
    }

    private static Location center(AltarState altar, double height) {
        return altar.loc.clone().add(0.5, height, 0.5);
    }

    /** 45s, 12:05 or 1:02:05. */
    public static String formatTime(int seconds) {
        if (seconds < 60) return seconds + "s";
        if (seconds < 3600) return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
        return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }

    private void destroyAndRemoveAltar(AltarState altar) {
        altar.display.stop();
        Location fx = center(altar, 1.0);
        fx.getWorld().spawnParticle(Particle.PORTAL, fx, 80, 0.3, 0.5F, 0.3, 0.05);
        fx.getWorld().playSound(fx, Sound.ENTITY_WITHER_SPAWN, 0.6F, 1.8F);
        this.altars.remove(altar.key);
    }

    private void stopQuietly(AltarState altar) {
        if (altar.ritual != null) this.endRitual(altar);
        altar.display.stop();
    }

    // ── Ingredients ──

    private List<RequiredIngredient> computeRequirements(ItemStack[] contents) {
        List<RequiredIngredient> req = new ArrayList<>();
        for (ItemStack it : contents) {
            if (it != null && !it.getType().isAir()) {
                RequiredIngredient existing = null;

                for (RequiredIngredient r : req) {
                    // Both ways round: a plain item must not be folded into a tagged one.
                    if (this.matchesRecipeItem(r.item, it) && this.matchesRecipeItem(it, r.item)) {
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

    /**
     * Assigns the player's items to the requirements, each item counting once. The most specific
     * requirements choose first, so a plain ingredient can't use up a tagged item that another one
     * needs. Worn armour is never used. With a non-null {@code consumed} the items are also taken
     * from the player and added to it.
     *
     * @return how many of each requirement the player has, at most the amount needed
     */
    private int[] allocate(Player player, List<RequiredIngredient> requirements, List<ItemStack> consumed) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] storage = inventory.getStorageContents();
        int offHand = storage.length;
        ItemStack[] items = Arrays.copyOf(storage, offHand + 1);
        items[offHand] = inventory.getItemInOffHand();
        int[] left = new int[items.length];
        for (int i = 0; i < items.length; i++) {
            left[i] = items[i] == null || items[i].getType().isAir() ? 0 : items[i].getAmount();
        }

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < requirements.size(); i++) order.add(i);
        order.sort(Comparator.comparingInt((Integer i) -> tagCount(requirements.get(i).item)).reversed());

        int[] have = new int[requirements.size()];
        for (int r : order) {
            RequiredIngredient req = requirements.get(r);
            for (int i = 0; i < items.length && have[r] < req.amount; i++) {
                if (left[i] == 0 || !this.matchesRecipeItem(items[i], req.item)) continue;
                int take = Math.min(left[i], req.amount - have[r]);
                left[i] -= take;
                have[r] += take;
                if (consumed != null) consumed.add(items[i].asQuantity(take));
            }
        }

        if (consumed != null) {
            for (int i = 0; i < items.length; i++) {
                items[i] = left[i] == 0 ? null : items[i].asQuantity(left[i]);
            }
            inventory.setStorageContents(Arrays.copyOf(items, offHand));
            inventory.setItemInOffHand(items[offHand]);
        }
        return have;
    }

    private static int tagCount(ItemStack item) {
        return item.getPersistentDataContainer().getKeys().size();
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
        Component playerName = pm != null && pm.hasDisplayName() ? pm.displayName() : null;
        Component requiredName = rm != null && rm.hasDisplayName() ? rm.displayName() : null;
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
     * items tagged by <em>any</em> plugin can be required as altar ingredients - not just ones
     * using a key of ours.
     *
     * <p>The comparison is deliberately <b>asymmetric</b>: the rule is "the player's item must
     * carry at least what the recipe demands", not "the two containers must be identical". An
     * empty requirement therefore matches anything. That is the compatibility rule that keeps
     * every existing vanilla-ingredient altar working - if an empty requirement demanded an empty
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
                        + raw + "\". Expected \"namespace:key\" or \"namespace:*\".");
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
        return meta != null && meta.hasDisplayName()
                ? PlainTextComponentSerializer.plainText().serialize(meta.displayName())
                : pretty(item.getType());
    }

    /** Boss bars are per player, so anyone joining mid-ritual has to be shown them. */
    void showBossBars(Player p) {
        for (AltarState altar : this.altars.values()) {
            if (altar.ritual != null) p.showBossBar(altar.ritual.bar);
        }
    }

    private static String safeLoc(Location loc) {
        return loc.getWorld().getName() + " " + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ();
    }

    // ── Nested types ──

    static final class AltarState {
        final AltarKey key;
        final Location loc;
        ItemStack resultItem;
        ItemStack[] recipeContents = new ItemStack[27];
        /** This altar's own ritual length, or 0 for the server default. */
        int seconds;
        boolean reusable;
        /** How close the starter must stay during the ritual; 0 means they can leave. */
        int stayRadius;
        /** The ritual in progress, or null. */
        Ritual ritual;
        final AltarDisplayController display;

        AltarState(JavaPlugin plugin, Location loc) {
            this.loc = loc;
            this.key = AltarKey.of(loc);
            this.display = new AltarDisplayController(plugin, loc);
        }
    }

    static final class Ritual {
        final UUID owner;
        final String ownerName;
        final int total;
        /** What was taken from the player, so it can be returned if the ritual is cancelled. */
        final List<ItemStack> consumed;
        int remaining;
        /** Seconds in a row the starter has been away from a stay-nearby altar. */
        int away;
        BossBar bar;
        BukkitTask task;

        Ritual(UUID owner, String ownerName, int total, List<ItemStack> consumed) {
            this.owner = owner;
            this.ownerName = ownerName;
            this.total = total;
            this.remaining = total;
            this.consumed = consumed;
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
