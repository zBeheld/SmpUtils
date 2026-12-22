package me.Beheld.smpUtils.listeners;

import io.papermc.paper.datacomponent.DataComponentTypes;
import me.Beheld.smpUtils.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * When enabled, splash Strength II potions last the configured duration instead of vanilla's 1:30.
 * Only the plain strong-strength potion is affected; custom/other potions are untouched. Checks the
 * config live so the GUI toggle takes effect without a restart.
 *
 * <p>Runs at MONITOR without touching the event itself. Vanilla applies the potion's own effects
 * after the event, and will not shorten an existing effect of the same amplifier, so the longer
 * duration applied here survives.</p>
 *
 * <p>The potions themselves also carry a matching {@code potion_duration_scale}, so their tooltip
 * shows the real duration. A once-a-second pass over what players can see keeps it in line with the
 * config, and removes it again when the buff is turned off.</p>
 */
public class SplashStrengthListener implements Listener {

    private static final int STRENGTH_II_AMPLIFIER = 1;

    private final ConfigManager configManager;

    public SplashStrengthListener(JavaPlugin plugin, ConfigManager configManager) {
        this.configManager = configManager;
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                refresh(player.getInventory());
                // Only real containers: plugin menus have no location.
                Inventory top = player.getOpenInventory().getTopInventory();
                if (top.getLocation() != null) refresh(top);
            }
        }, 20L, 20L);
    }

    private void refresh(Inventory inventory) {
        if (!inventory.contains(Material.SPLASH_POTION)) return;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (refresh(item)) inventory.setItem(slot, item);
        }
    }

    /** Makes a splash Strength II potion's own duration match the config. Returns whether it changed. */
    private boolean refresh(ItemStack item) {
        if (item == null || item.getType() != Material.SPLASH_POTION) return false;
        if (!(item.getItemMeta() instanceof PotionMeta meta)) return false;
        // The scale would stretch custom effects too, so potions that have any are left alone.
        if (meta.getBasePotionType() != PotionType.STRONG_STRENGTH || meta.hasCustomEffects()) return false;

        Float current = item.getData(DataComponentTypes.POTION_DURATION_SCALE);
        if (!configManager.isSplashStrengthBuffEnabled()) {
            if (current == null) return false;
            item.resetData(DataComponentTypes.POTION_DURATION_SCALE);
            return true;
        }
        int vanillaTicks = PotionType.STRONG_STRENGTH.getPotionEffects().getFirst().getDuration();
        // Half a tick extra, so float rounding can't show 7:59 instead of 8:00.
        float scale = (configManager.getSplashStrengthDurationSeconds() * 20 + 0.5f) / vanillaTicks;
        if (current != null && current == scale) return false;
        item.setData(DataComponentTypes.POTION_DURATION_SCALE, scale);
        return true;
    }

    /** Potions thrown right after a config change, or by a dispenser, may not be up to date yet. */
    @EventHandler(ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof ThrownPotion potion)) return;
        ItemStack item = potion.getItem();
        if (refresh(item)) potion.setItem(item);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPotionSplash(PotionSplashEvent event) {
        if (!configManager.isSplashStrengthBuffEnabled()) return;

        ItemStack potion = event.getEntity().getItem();
        if (!(potion.getItemMeta() instanceof PotionMeta meta)) return;
        if (meta.getBasePotionType() != PotionType.STRONG_STRENGTH) return;

        int fullTicks = configManager.getSplashStrengthDurationSeconds() * 20;
        for (LivingEntity affected : event.getAffectedEntities()) {
            // Scale by splash intensity exactly as vanilla does, so edge-of-cloud hits get less.
            double intensity = event.getIntensity(affected);
            if (intensity <= 0.0) continue;
            int ticks = (int) Math.round(fullTicks * intensity);
            if (ticks <= 0) continue;
            affected.addPotionEffect(new PotionEffect(
                    PotionEffectType.STRENGTH, ticks, STRENGTH_II_AMPLIFIER, false, true, true));
        }
    }
}
