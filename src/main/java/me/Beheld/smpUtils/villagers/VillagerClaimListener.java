package me.Beheld.smpUtils.villagers;

import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Witch;
import org.bukkit.entity.ZombieVillager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Claiming and protection for villagers. A claim protects the villager from damage and restricts who
 * may <b>pick it up</b> (the owner and players they trust); <b>trading is open to everyone</b> unless
 * {@code villagers.allow-trading-others-villagers} is disabled.
 *
 * <p>Deliberately scoped to claiming and protection — pickup-as-item
 * already exists separately in {@code VillagerPickupListener}, and villager hoppers, biome changing
 * and anchors are not built here.
 *
 * <h2>Sharing the sneak-right-click gesture with pickup</h2>
 * Pickup uses the same gesture and cancels the event at {@code NORMAL} priority, so this handler runs
 * at {@code LOW} — <em>before</em> pickup — and cancels only when it should:
 * <ul>
 *   <li>unclaimed → claim it, and cancel so pickup does not also fire;</li>
 *   <li>owned by someone who does not trust you → cancel, so you cannot pocket it;</li>
 *   <li>owned by you, or by someone who trusts you → do not cancel, letting pickup proceed.</li>
 * </ul>
 * Releasing a claim is therefore {@code /villager unclaim} rather than a second sneak-click, since that
 * gesture belongs to pickup.
 *
 * <p>Every handler is wrapped so a fault in one interaction cannot break unrelated villager behaviour;
 * failures are logged once with the feature and player named.</p>
 */
public class VillagerClaimListener implements Listener {

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final VillagerClaimManager claims;

    public VillagerClaimListener(JavaPlugin plugin, ConfigManager config, VillagerClaimManager claims) {
        this.plugin = plugin;
        this.config = config;
        this.claims = claims;
    }

    private void warn(String feature, Player player, Throwable t) {
        plugin.getLogger().warning("Villager claiming (" + feature + ") failed for "
                + (player == null ? "?" : player.getName()) + ": " + t);
    }

    // ═══════════════════════════════════════════════════════
    //  Claiming / trade gating
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (!config.isVillagerClaimingEnabled()) return;
        if (event.getHand() != EquipmentSlot.HAND) return; // otherwise this fires twice per click
        if (!VillagerClaimManager.isClaimable(event.getRightClicked())) return;
        if (!(event.getRightClicked() instanceof LivingEntity villager)) return;

        Player player = event.getPlayer();
        try {
            if (player.isSneaking()) {
                handleSneakClick(event, player, villager);
            } else {
                handleTradeClick(event, player, villager);
            }
        } catch (Exception e) {
            warn("interact", player, e);
        }
    }

    /** Sneak-click: claim if unclaimed, block pickup unless owner/trusted, else defer to pickup. */
    private void handleSneakClick(PlayerInteractEntityEvent event, Player player, LivingEntity villager) {
        if (!claims.hasOwner(villager)) {
            if (!player.hasPermission("smputils.villagers.claim")) {
                event.setCancelled(true);
                player.sendMessage(Component.text("You can't claim villagers.", NamedTextColor.RED));
                return;
            }
            int max = config.getMaxClaimsPerPlayer();
            if (max > 0 && claims.countClaimsInLoadedChunks(player) >= max) {
                event.setCancelled(true);
                player.sendMessage(Component.text("You've reached your villager claim limit of "
                        + max + ".", NamedTextColor.RED));
                return;
            }

            event.setCancelled(true); // don't let the trade menu open on the claiming click
            claims.setOwner(villager, player);
            player.sendMessage(Component.text("Claimed this villager.", NamedTextColor.GREEN)
                    .append(Component.text(" Release it with /villager unclaim.", NamedTextColor.GRAY)));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_YES, 1.0f, 1.2f);
            return;
        }

        if (!claims.isOwnerOrTrusted(villager, player)) {
            // Pickup is the restricted action: cancel before pickup runs at NORMAL so it can't fire.
            event.setCancelled(true);
            player.sendMessage(Component.text("You can't pick up ", NamedTextColor.RED)
                    .append(Component.text(claims.getOwnerName(villager), NamedTextColor.YELLOW))
                    .append(Component.text("'s villager — ask them to /villagertrust you.",
                            NamedTextColor.RED)));
        }
        // Yours, or you are trusted: leave the event alone so villager pickup can handle it.
    }

    /**
     * Normal click: trading a claimed villager is allowed for everybody, so this only surfaces who
     * owns it. Trading is blocked solely when an admin has turned
     * {@code allow-trading-others-villagers} off, which restores owner/trusted-only trading.
     */
    private void handleTradeClick(PlayerInteractEntityEvent event, Player player, LivingEntity villager) {
        if (!claims.hasOwner(villager)) return;
        if (claims.isOwner(villager, player)) return;

        boolean allowed = config.isAllowTradingOthersVillagers()
                || claims.isOwnerOrTrusted(villager, player);
        if (!allowed) {
            event.setCancelled(true);
        }
        if (config.isShowOwnerOnInteract()) {
            player.sendActionBar(Component.text("Owned by " + claims.getOwnerName(villager)
                    + (allowed ? "" : " — you can't trade here"),
                    allowed ? NamedTextColor.GRAY : NamedTextColor.RED));
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Protection
    // ═══════════════════════════════════════════════════════

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!config.isVillagerClaimingEnabled()) return;
        if (!VillagerClaimManager.isClaimable(event.getEntity())) return;
        if (!(event.getEntity() instanceof LivingEntity villager)) return;

        try {
            if (!claims.hasOwner(villager)) return;
            if (!config.isProtectClaimedVillagers()) return;
            // /kill stays effective by default, so a bugged claim can never become unremovable.
            if (event.getCause() == EntityDamageEvent.DamageCause.KILL
                    && !config.isClaimedVillagersImmuneToKill()) {
                return;
            }
            event.setCancelled(true);
        } catch (Exception e) {
            warn("damage", null, e);
        }
    }

    /** A claimed zombie villager that still mauls its own owner would be a trap; keep it passive. */
    @EventHandler(ignoreCancelled = true)
    public void onZombieAttack(EntityDamageByEntityEvent event) {
        if (!config.isVillagerClaimingEnabled()) return;
        if (!config.isClaimedZombiesPassive()) return;
        if (!(event.getDamager() instanceof ZombieVillager zombie)) return;

        try {
            if (claims.hasOwner(zombie)) event.setCancelled(true);
        } catch (Exception e) {
            warn("zombie-attack", null, e);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Transformations — curing, infection, lightning
    // ═══════════════════════════════════════════════════════

    /**
     * Curing and infection replace the entity, so ownership is copied to the replacement or every
     * conversion would silently release the claim.
     *
     * <p>A villager struck by lightning becomes a <b>witch</b>, which is a hostile mob rather than a
     * villager. Ownership is deliberately <em>dropped</em> there: carrying it over would leave a
     * damage-protected witch attacking players with no way to kill it.</p>
     */
    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (!config.isVillagerClaimingEnabled()) return;
        if (!(event.getEntity() instanceof LivingEntity original)) return;

        try {
            if (!claims.hasOwner(original)) return;
            for (Entity result : event.getTransformedEntities()) {
                if (result instanceof Witch) continue;               // hostile now — drop the claim
                if (!VillagerClaimManager.isClaimable(result)) continue;
                if (result instanceof LivingEntity living) {
                    claims.copyOwnership(original, living);
                }
            }
        } catch (Exception e) {
            warn("transform", null, e);
        }
    }
}
