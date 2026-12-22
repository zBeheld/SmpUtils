package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TNT minecart controls. Ports CartNerfer's ignite-source tracking system (so a cart's ignition
 * cause - flint/steel, bow, crossbow, etc. - can be identified) and layers three GUI-controlled
 * options on top: a damage on/off toggle, a max-damage cap, and bow/crossbow insta-detonation.
 */
public class TntMinecartListener implements Listener {

    private final ConfigManager configManager;

    private final Map<UUID, IgniteContext> igniteSources = new ConcurrentHashMap<>();
    private final Map<UUID, ProjectileProfile> projectileProfiles = new ConcurrentHashMap<>();

    public TntMinecartListener(ConfigManager configManager) {
        this.configManager = configManager;
    }

    // ═══════════════════════════════════════════════════════
    //  CartNerfer ignite-source tracking (ported)
    // ═══════════════════════════════════════════════════════

    private enum IgniteSource {
        NON_PLAYER, PLAYER_LIGHTER, PLAYER_OTHER, CROSSBOW, BOW
    }

    private static final class IgniteContext {
        private final IgniteSource source;
        private final int bowChargeLevel;

        private IgniteContext(IgniteSource source, int bowChargeLevel) {
            this.source = source;
            this.bowChargeLevel = bowChargeLevel;
        }

        private static IgniteContext nonPlayer() {
            return new IgniteContext(IgniteSource.NON_PLAYER, 0);
        }

        private static IgniteContext playerLighter() {
            return new IgniteContext(IgniteSource.PLAYER_LIGHTER, 0);
        }

        private static IgniteContext playerOther() {
            return new IgniteContext(IgniteSource.PLAYER_OTHER, 0);
        }

        private static IgniteContext crossbow() {
            return new IgniteContext(IgniteSource.CROSSBOW, 0);
        }

        private static IgniteContext bow(int bowChargeLevel) {
            return new IgniteContext(IgniteSource.BOW, bowChargeLevel);
        }
    }

    private static final class ProjectileProfile {
        private final IgniteSource source;
        private final int bowChargeLevel;

        private ProjectileProfile(IgniteSource source, int bowChargeLevel) {
            this.source = source;
            this.bowChargeLevel = bowChargeLevel;
        }

        private static ProjectileProfile crossbow() {
            return new ProjectileProfile(IgniteSource.CROSSBOW, 0);
        }

        private static ProjectileProfile bow(int bowChargeLevel) {
            return new ProjectileProfile(IgniteSource.BOW, bowChargeLevel);
        }
    }

    @EventHandler
    public void onBowShot(EntityShootBowEvent event) {
        if (!(event.getProjectile() instanceof Projectile projectile)) return;
        if (!(event.getEntity() instanceof Player)) return;

        ItemStack bow = event.getBow();
        if (bow == null) return;

        if (bow.getType() == Material.CROSSBOW) {
            projectileProfiles.put(projectile.getUniqueId(), ProjectileProfile.crossbow());
            return;
        }
        if (bow.getType() == Material.BOW) {
            int level = mapBowForceToLevel(event.getForce());
            projectileProfiles.put(projectile.getUniqueId(), ProjectileProfile.bow(level));
        }
    }

    @EventHandler
    public void onPlayerInteractMinecart(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof ExplosiveMinecart minecart)) return;

        EquipmentSlot hand = event.getHand();
        if (hand == null) return;

        ItemStack item = event.getPlayer().getInventory().getItem(hand);
        if (item == null) return;

        Material type = item.getType();
        if (type == Material.FLINT_AND_STEEL || type == Material.FIRE_CHARGE) {
            igniteSources.put(minecart.getUniqueId(), IgniteContext.playerLighter());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectileHitMinecart(final ProjectileHitEvent event) {
        final Entity hitEntity = event.getHitEntity();
        if (!(hitEntity instanceof ExplosiveMinecart)) {
            return;
        }
        final ExplosiveMinecart minecart = (ExplosiveMinecart) hitEntity;
        final Projectile projectile = event.getEntity();
        final ProjectileSource shooter = projectile.getShooter();
        if (!(shooter instanceof Player)) {
            return;
        }
        final UUID cartId = minecart.getUniqueId();
        final ProjectileProfile profile =
            this.projectileProfiles.remove(projectile.getUniqueId());

        if (profile == null) {
            this.igniteSources.put(cartId, IgniteContext.playerOther());
            return;
        }
        if (profile.source == IgniteSource.CROSSBOW) {
            this.igniteSources.put(cartId, IgniteContext.crossbow());
            if (this.configManager.isXboxEnabled()) {
                minecart.setFuseTicks(0);
            }
            return;
        }
        if (profile.source == IgniteSource.BOW) {
            this.igniteSources.put(cartId, IgniteContext.bow(profile.bowChargeLevel));
            if (this.configManager.isInstaCartEnabled()) {
                minecart.setFuseTicks(0);
            }
            return;
        }
        this.igniteSources.put(cartId, IgniteContext.playerOther());
    }

    @EventHandler
    public void onMinecartDestroyed(VehicleDestroyEvent event) {
        if (event.getVehicle() instanceof ExplosiveMinecart minecart) {
            igniteSources.remove(minecart.getUniqueId());
        }
    }

    @EventHandler
    public void onEntityExplode(EntityExplodeEvent event) {
        if (event.getEntity() instanceof ExplosiveMinecart minecart) {
            igniteSources.remove(minecart.getUniqueId());
        }
    }

    private int mapBowForceToLevel(float force) {
        double clamped = Math.max(0.0, Math.min(1.0, force));
        int level = (int) Math.ceil(clamped * 5.0);
        return clampBowChargeLevel(Math.max(1, level));
    }

    private int clampBowChargeLevel(int level) {
        return Math.max(1, Math.min(5, level));
    }

    // ═══════════════════════════════════════════════════════
    //  Option 1 + 2 - damage toggle and max-damage cap
    // ═══════════════════════════════════════════════════════

    @EventHandler
    public void onMinecartDamagePlayer(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof ExplosiveMinecart)) return;
        if (!(event.getEntity() instanceof Player)) return;

        if (!configManager.isTntCartDamageEnabled()) {
            event.setDamage(0.0);
            return;
        }
        // Damage allowed - cap it
        event.setDamage(Math.min(event.getDamage(), configManager.getTntCartMaxDamage()));
    }

}
