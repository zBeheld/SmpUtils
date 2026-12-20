package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * When enabled, every item dropped by a dying player becomes "immortal": it never despawns and
 * can't be destroyed by fire, lava, explosions or other damage. The vanilla drops are replaced
 * with our own tagged item entities so only death drops are protected (not ordinary dropped items).
 */
public class ImmortalDropsListener implements Listener {

    /** Scoreboard tag marking an item entity as a protected death drop. */
    private static final String IMMORTAL_TAG = "smputils_immortal_drop";

    private final ConfigManager configManager;

    public ImmortalDropsListener(ConfigManager configManager) {
        this.configManager = configManager;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!configManager.isImmortalDeathDrops()) return;

        Player victim = event.getEntity();
        World world = victim.getWorld();
        Location loc = victim.getLocation();

        // Take over the drops so we can spawn item entities we control. Other plugins that modify
        // drops run at earlier priorities, so by HIGHEST the list is final.
        List<ItemStack> drops = new ArrayList<>(event.getDrops());
        if (drops.isEmpty()) return;
        event.getDrops().clear();

        for (ItemStack stack : drops) {
            if (stack == null || stack.getType().isAir()) continue;
            Item item = world.dropItemNaturally(loc, stack);
            protectItem(item);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemDespawn(ItemDespawnEvent event) {
        if (event.getEntity().getScoreboardTags().contains(IMMORTAL_TAG)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Item item
                && item.getScoreboardTags().contains(IMMORTAL_TAG)) {
            event.setCancelled(true);
        }
    }

    /** Tags an item entity as immortal and applies the engine-level protections we can set directly. */
    private void protectItem(Item item) {
        item.addScoreboardTag(IMMORTAL_TAG);
        item.setUnlimitedLifetime(true); // never despawn
        item.setWillAge(false);
        item.setInvulnerable(true);      // immune to fire/lava/explosion damage
    }
}
