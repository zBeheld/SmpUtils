package me.Beheld.smpUtils;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;

/**
 * Tracks the registered-mace count and ritual state (persisted in mace_data.yml, the same way
 * MaceLimiter uses mace_storage.yml), enforces mace enchantment toggles, and runs the mace ritual.
 * The count increments whenever a player newly equips a mace in their main hand or off hand.
 */
public class MaceManager {

    private static final String TOTAL_MACES_KEY = "total-maces";
    private static final String RITUAL_COMPLETED_KEY = "ritual-completed";

    /** How often (ticks) the ritual task runs - fast enough for a smooth beacon beam. */
    private static final long RITUAL_PERIOD_TICKS = 5L;

    private final SmpUtils plugin;
    private final ConfigManager configManager;

    private File dataFile;
    private FileConfiguration dataConfig;
    private int totalMaces;
    private boolean ritualCompleted;

    private BukkitTask scanTask;

    // Ritual state (transient)
    private boolean ritualInProgress;
    private BossBar ritualBossBar;
    private BukkitTask ritualTask;
    private EnderCrystal ritualBeam;
    private Location ritualAnchorBlock; // the crafting-table block the active ritual is anchored on

    public MaceManager(SmpUtils plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        setupStorage();
        startScanTask();
    }

    // ═══════════════════════════════════════════════════════
    //  Storage (mace_data.yml)
    // ═══════════════════════════════════════════════════════

    private void setupStorage() {
        dataFile = new File(plugin.getDataFolder(), "mace_data.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.getParentFile().mkdirs();
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().warning("Could not create mace_data.yml: " + e.getMessage());
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        totalMaces = dataConfig.getInt(TOTAL_MACES_KEY, 0);
        ritualCompleted = dataConfig.getBoolean(RITUAL_COMPLETED_KEY, false);
        if (!dataConfig.contains(TOTAL_MACES_KEY) || !dataConfig.contains(RITUAL_COMPLETED_KEY)) {
            save();
        }
    }

    private void save() {
        dataConfig.set(TOTAL_MACES_KEY, totalMaces);
        dataConfig.set(RITUAL_COMPLETED_KEY, ritualCompleted);
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save mace_data.yml: " + e.getMessage());
        }
    }

    public int getTotalMaces() {
        return totalMaces;
    }

    /** Records one more crafted mace toward the registry limit. */
    public void incrementMaceCount() {
        totalMaces++;
        save();
    }

    /**
     * Zeroes the registered mace count and clears the ritual state (mirroring
     * /macelimiter reset), without removing any maces from players.
     */
    public void resetRegistry() {
        totalMaces = 0;
        ritualCompleted = false;
        save();
    }

    // ═══════════════════════════════════════════════════════
    //  Ritual state
    // ═══════════════════════════════════════════════════════

    public boolean isRitualCompleted() {
        return ritualCompleted;
    }

    public void setRitualCompleted() {
        ritualCompleted = true;
        save();
    }

    public boolean isRitualInProgress() {
        return ritualInProgress;
    }

    /**
     * Adds a (joining) player to the active ritual boss bar, if one is running.
     */
    public void addRitualViewer(Player player) {
        if (ritualBossBar != null) {
            ritualBossBar.addPlayer(player);
        }
    }

    /**
     * Starts the mace ritual on the nearest crafting table to the player: a server-wide boss-bar
     * countdown with a beacon beam + shrinking particle ring to mark the spot. On completion the
     * mace drops on top of the crafting table and the ritual is marked complete.
     */
    public void startRitual(Player player) {
        if (ritualInProgress) return;
        ritualInProgress = true;

        final Location anchor = RitualVisuals.findCraftingAnchor(player);
        ritualAnchorBlock = anchor.getBlock().getLocation(); // protect this crafting table while the ritual runs
        ritualBossBar = Bukkit.createBossBar(ChatColor.LIGHT_PURPLE + "Mace Ritual", BarColor.PINK, BarStyle.SOLID);
        for (Player online : Bukkit.getOnlinePlayers()) {
            ritualBossBar.addPlayer(online);
        }

        Bukkit.broadcastMessage(ChatColor.LIGHT_PURPLE + "A mace ritual has begun at " + ChatColor.GOLD
                + anchor.getBlockX() + ", " + anchor.getBlockY() + ", " + anchor.getBlockZ() + ChatColor.LIGHT_PURPLE + "!");
        RitualVisuals.playStart(anchor);
        ritualBeam = RitualVisuals.spawnBeam(anchor);

        final int totalTicks = Math.max(1, configManager.getMaceRitualDuration()) * 20;
        final BossBar bar = ritualBossBar;
        bar.setProgress(0.0);

        ritualTask = new BukkitRunnable() {
            int elapsedTicks = 0;

            @Override
            public void run() {
                elapsedTicks += RITUAL_PERIOD_TICKS;
                double progress = Math.min(1.0, (double) elapsedTicks / totalTicks);
                bar.setProgress(Math.max(0.0, progress));
                int secondsLeft = Math.max(0, (totalTicks - elapsedTicks + 19) / 20);
                bar.setTitle(ChatColor.LIGHT_PURPLE + "Mace Ritual " + ChatColor.GOLD + secondsLeft + "s");

                RitualVisuals.tick(anchor, progress, elapsedTicks);

                if (elapsedTicks >= totalTicks) {
                    Bukkit.broadcastMessage(ChatColor.LIGHT_PURPLE + "The mace ritual is complete!");
                    RitualVisuals.playComplete(anchor);
                    RitualVisuals.playClosingRings(plugin, anchor);
                    RitualVisuals.dropOnTable(anchor, new ItemStack(Material.MACE));
                    totalMaces++; // the ritual mace counts toward the registry limit
                    setRitualCompleted(); // persists totalMaces + ritualCompleted together
                    bar.removeAll();
                    ritualBossBar = null;
                    if (ritualBeam != null) {
                        ritualBeam.remove();
                        ritualBeam = null;
                    }
                    ritualInProgress = false;
                    ritualAnchorBlock = null;
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, RITUAL_PERIOD_TICKS);
    }

    /** The crafting-table block the active mace ritual is anchored on, or null when none is running. */
    public Location getRitualTableBlock() {
        return ritualAnchorBlock;
    }

    /** True if {@code loc} is the same block as the active mace ritual's crafting table. */
    public boolean isRitualTableBlock(Location loc) {
        if (ritualAnchorBlock == null || loc == null || loc.getWorld() == null
                || ritualAnchorBlock.getWorld() == null) return false;
        return ritualAnchorBlock.getWorld().equals(loc.getWorld())
                && ritualAnchorBlock.getBlockX() == loc.getBlockX()
                && ritualAnchorBlock.getBlockY() == loc.getBlockY()
                && ritualAnchorBlock.getBlockZ() == loc.getBlockZ();
    }

    // ═══════════════════════════════════════════════════════
    //  Equip scan task
    // ═══════════════════════════════════════════════════════

    private void startScanTask() {
        scanTask = Bukkit.getScheduler().runTaskTimer(plugin, this::scan, 20L, 10L);
    }

    private void scan() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerInventory inv = player.getInventory();
            ItemStack main = inv.getItemInMainHand();
            ItemStack off = inv.getItemInOffHand();

            // Strip disabled enchantments from any equipped mace
            if (isMace(main) && stripDisabledEnchantments(main)) inv.setItemInMainHand(main);
            if (isMace(off) && stripDisabledEnchantments(off)) inv.setItemInOffHand(off);
        }
    }

    private boolean isMace(ItemStack item) {
        return item != null && item.getType() == Material.MACE;
    }

    /**
     * Removes any managed mace enchantment that is currently toggled off.
     * Returns true if the item was modified.
     */
    private boolean stripDisabledEnchantments(ItemStack mace) {
        boolean changed = false;
        for (Enchantment enchantment : new HashSet<>(mace.getEnchantments().keySet())) {
            String key = enchantment.getKey().getKey().toUpperCase(Locale.ROOT);
            if (configManager.isManagedMaceEnchantment(key) && !configManager.isMaceEnchantmentEnabled(key)) {
                mace.removeEnchantment(enchantment);
                changed = true;
            }
        }
        return changed;
    }

    public void cleanup() {
        if (scanTask != null) {
            scanTask.cancel();
        }
        if (ritualTask != null) {
            ritualTask.cancel();
        }
        if (ritualBossBar != null) {
            ritualBossBar.removeAll();
            ritualBossBar = null;
        }
        if (ritualBeam != null) {
            ritualBeam.remove();
            ritualBeam = null;
        }
        ritualInProgress = false;
        ritualAnchorBlock = null;
    }
}
