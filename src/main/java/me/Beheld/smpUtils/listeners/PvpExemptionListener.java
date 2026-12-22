package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.api.PvpService;
import org.bukkit.Bukkit;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.projectiles.ProjectileSource;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enforces the exemptions held by {@link PvpService}: cancels player-versus-player damage whenever the
 * attacker or the victim is exempt.
 *
 * <h2>Why the damager is resolved</h2>
 * Cancelling on {@code event.getDamager() instanceof Player} alone would let anyone bypass an exemption
 * by shooting an arrow, lighting TNT, popping an end crystal or throwing a lingering potion - the
 * damager entity in those cases is the projectile/TNT/crystal/cloud, not the player. The real attacker
 * is resolved through all four before the check.
 *
 * <p>Conversely, damage with <em>no</em> player behind it is left alone: an exemption is a PvP
 * exemption, not invulnerability, so exempt players still take zombie hits, cactus and their own fall
 * damage. Damage a player deals to themselves is also left alone, so an exempt player can still blow
 * themselves up.</p>
 *
 * <h2>End crystals</h2>
 * A crystal explosion names the crystal as the damager and carries no owner, so placements are tracked
 * here via {@link EntityPlaceEvent} and the map is cleaned up when the crystal explodes or dies.
 * Crystals that existed before the plugin loaded - including the natural ones on the End pillars - have
 * no tracked placer and so count as environmental damage.
 *
 * <p>Runs at {@code LOW} so the cancellation lands before the normal-priority combat and damage
 * listeners see the hit.</p>
 */
public class PvpExemptionListener implements Listener {

    private final PvpService pvpService;

    /** end crystal UUID → the player who placed it. */
    private final Map<UUID, UUID> crystalPlacers = new ConcurrentHashMap<>();

    public PvpExemptionListener(PvpService pvpService) {
        this.pvpService = pvpService;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;

        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null) return;                                  // not PvP - leave it alone
        if (attacker.getUniqueId().equals(victim.getUniqueId())) return; // self-inflicted

        if (pvpService.isExempt(attacker.getUniqueId()) || pvpService.isExempt(victim.getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /** The player ultimately responsible for this damager, or null if nobody is. */
    private Player resolveAttacker(Entity damager) {
        if (damager instanceof Player direct) {
            return direct;
        }
        if (damager instanceof Projectile projectile) {
            return asPlayer(projectile.getShooter());
        }
        if (damager instanceof TNTPrimed tnt) {
            return tnt.getSource() instanceof Player igniter ? igniter : null;
        }
        if (damager instanceof AreaEffectCloud cloud) {
            return asPlayer(cloud.getSource());
        }
        if (damager instanceof EnderCrystal) {
            UUID placer = crystalPlacers.get(damager.getUniqueId());
            return placer == null ? null : Bukkit.getPlayer(placer);
        }
        return null;
    }

    private Player asPlayer(ProjectileSource source) {
        return source instanceof Player player ? player : null;
    }

    // ── End crystal placement tracking ─────────────────────────

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof EnderCrystal)) return;
        Player placer = event.getPlayer();
        if (placer == null) return;
        crystalPlacers.put(event.getEntity().getUniqueId(), placer.getUniqueId());
        purgeStaleCrystals();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onExplode(EntityExplodeEvent event) {
        crystalPlacers.remove(event.getEntity().getUniqueId());
    }

    /**
     * Crystals normally leave the map by exploding. One that is removed some other way (an admin
     * {@code /kill}, a world unload) would linger, so the map is swept of dead entries whenever it
     * grows past a threshold no honest amount of crystal PvP reaches.
     */
    private void purgeStaleCrystals() {
        if (crystalPlacers.size() < 512) return;
        crystalPlacers.keySet().removeIf(id -> {
            Entity entity = Bukkit.getEntity(id);
            return entity == null || !entity.isValid();
        });
    }

    // ── Exemptions are temporary: drop them when the player leaves ──

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        pvpService.clear(event.getPlayer().getUniqueId());
    }

    /** Called on plugin disable so no crystal references survive a reload. */
    public void cleanup() {
        crystalPlacers.clear();
    }
}
