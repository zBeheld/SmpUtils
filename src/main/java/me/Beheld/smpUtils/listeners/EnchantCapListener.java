package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import me.Beheld.smpUtils.customgear.CustomGear;
import org.bukkit.Bukkit;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashSet;

/**
 * Enforces per-enchantment level limits and bans via a per-second inventory scan (the same
 * "strip down levels" approach the mace limiter uses): any enchantment above its configured
 * max is downgraded to that max, and any banned enchantment is removed entirely. Applies to
 * both normal item enchantments and stored book enchantments. Limits are read live from config.
 */
public class EnchantCapListener implements Listener {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final BypassManager bypass;

    public EnchantCapListener(JavaPlugin plugin, ConfigManager configManager, BypassManager bypass) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.bypass = bypass;
        startScan(plugin);
    }

    private void startScan(JavaPlugin plugin) {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    // The sweep is the only thing that enforces caps, so skipping an excused
                    // player here leaves their over-cap enchants and banned enchants alone.
                    if (bypass.has(player, BypassType.ENCHANT_CAP)) continue;
                    for (ItemStack item : player.getInventory().getContents()) {
                        if (item != null) {
                            applyLimits(item);
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void applyLimits(ItemStack item) {
        if (!item.hasItemMeta()) return;
        // Custom "Leviathan" gear keeps its over-cap enchants (e.g. Protection 10, Swift Sneak 3).
        if (CustomGear.isProtected(plugin, item)) return;
        ItemMeta meta = item.getItemMeta();
        boolean changed = false;

        // Normal item enchantments
        for (Enchantment enchantment : new HashSet<>(meta.getEnchants().keySet())) {
            if (configManager.isEnchantBanned(enchantment)) {
                meta.removeEnchant(enchantment);
                changed = true;
            } else {
                int max = configManager.getEnchantMax(enchantment);
                if (meta.getEnchantLevel(enchantment) > max) {
                    meta.removeEnchant(enchantment);
                    meta.addEnchant(enchantment, max, true);
                    changed = true;
                }
            }
        }

        // Stored enchantments on enchanted books
        if (meta instanceof EnchantmentStorageMeta book) {
            for (Enchantment enchantment : new HashSet<>(book.getStoredEnchants().keySet())) {
                if (configManager.isEnchantBanned(enchantment)) {
                    book.removeStoredEnchant(enchantment);
                    changed = true;
                } else {
                    int max = configManager.getEnchantMax(enchantment);
                    if (book.getStoredEnchantLevel(enchantment) > max) {
                        book.removeStoredEnchant(enchantment);
                        book.addStoredEnchant(enchantment, max, true);
                        changed = true;
                    }
                }
            }
        }

        if (changed) item.setItemMeta(meta);
    }
}
