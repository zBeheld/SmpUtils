package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

/**
 * When enabled, splash Strength II potions last the configured duration instead of vanilla's ~1:07.
 * Only the plain strong-strength potion is affected; custom/other potions are untouched. Checks the
 * config live so the GUI toggle takes effect without a restart.
 *
 * <p>Runs at MONITOR without touching the event itself. Vanilla applies the potion's own effects
 * after the event, and will not shorten an existing effect of the same amplifier, so the longer
 * duration applied here survives.</p>
 */
public class SplashStrengthListener implements Listener {

    private static final int STRENGTH_II_AMPLIFIER = 1;

    private final ConfigManager configManager;

    public SplashStrengthListener(ConfigManager configManager) {
        this.configManager = configManager;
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
