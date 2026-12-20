package me.Beheld.smpUtils;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.Locale;

/**
 * Runs custom item rituals — the same beacon/ring/boss-bar ritual as the mace, but for any item
 * configured in the Item Rituals menu. One custom ritual runs at a time; on completion the item
 * drops on top of the crafting table the ritual was anchored to.
 */
public class RitualManager {

    private static final long RITUAL_PERIOD_TICKS = 5L;

    private final SmpUtils plugin;

    private boolean ritualInProgress;
    private BossBar ritualBossBar;
    private BukkitTask ritualTask;
    private EnderCrystal ritualBeam;
    private Location ritualAnchorBlock; // the crafting-table block the active ritual is anchored on

    public RitualManager(SmpUtils plugin) {
        this.plugin = plugin;
    }

    public boolean isRitualInProgress() {
        return ritualInProgress;
    }

    /** Adds a (joining) player to the active ritual boss bar, if one is running. */
    public void addRitualViewer(Player player) {
        if (ritualBossBar != null) {
            ritualBossBar.addPlayer(player);
        }
    }

    /**
     * Starts a ritual for the given item at the nearest crafting table to the player. On completion
     * the item drops on top of that table.
     */
    public void startRitual(Player player, Material material, int durationSeconds) {
        if (ritualInProgress) return;
        ritualInProgress = true;

        final Location anchor = RitualVisuals.findCraftingAnchor(player);
        ritualAnchorBlock = anchor.getBlock().getLocation(); // protect this crafting table while the ritual runs
        final String name = prettyName(material);
        ritualBossBar = Bukkit.createBossBar(ChatColor.LIGHT_PURPLE + name + " Ritual", BarColor.PINK, BarStyle.SOLID);
        for (Player online : Bukkit.getOnlinePlayers()) {
            ritualBossBar.addPlayer(online);
        }

        Bukkit.broadcastMessage(ChatColor.LIGHT_PURPLE + "A " + name + " ritual has begun at " + ChatColor.GOLD
                + anchor.getBlockX() + ", " + anchor.getBlockY() + ", " + anchor.getBlockZ() + ChatColor.LIGHT_PURPLE + "!");
        RitualVisuals.playStart(anchor);
        ritualBeam = RitualVisuals.spawnBeam(anchor);

        final int totalTicks = Math.max(1, durationSeconds) * 20;
        final BossBar bar = ritualBossBar;
        final Material reward = material;
        bar.setProgress(0.0);

        ritualTask = new BukkitRunnable() {
            int elapsedTicks = 0;

            @Override
            public void run() {
                elapsedTicks += RITUAL_PERIOD_TICKS;
                double progress = Math.min(1.0, (double) elapsedTicks / totalTicks);
                bar.setProgress(Math.max(0.0, progress));
                int secondsLeft = Math.max(0, (totalTicks - elapsedTicks + 19) / 20);
                bar.setTitle(ChatColor.LIGHT_PURPLE + name + " Ritual " + ChatColor.GOLD + secondsLeft + "s");

                RitualVisuals.tick(anchor, progress, elapsedTicks);

                if (elapsedTicks >= totalTicks) {
                    Bukkit.broadcastMessage(ChatColor.LIGHT_PURPLE + "The " + name + " ritual is complete!");
                    RitualVisuals.playComplete(anchor);
                    RitualVisuals.playClosingRings(plugin, anchor);
                    RitualVisuals.dropOnTable(anchor, new ItemStack(reward));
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

    /** The crafting-table block the active custom ritual is anchored on, or null when none is running. */
    public Location getRitualTableBlock() {
        return ritualAnchorBlock;
    }

    /** True if {@code loc} is the same block as the active custom ritual's crafting table. */
    public boolean isRitualTableBlock(Location loc) {
        if (ritualAnchorBlock == null || loc == null || loc.getWorld() == null
                || ritualAnchorBlock.getWorld() == null) return false;
        return ritualAnchorBlock.getWorld().equals(loc.getWorld())
                && ritualAnchorBlock.getBlockX() == loc.getBlockX()
                && ritualAnchorBlock.getBlockY() == loc.getBlockY()
                && ritualAnchorBlock.getBlockZ() == loc.getBlockZ();
    }

    public void cleanup() {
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

    /** "DIAMOND_SWORD" → "Diamond Sword". */
    private String prettyName(Material material) {
        String[] words = material.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return sb.toString();
    }
}
