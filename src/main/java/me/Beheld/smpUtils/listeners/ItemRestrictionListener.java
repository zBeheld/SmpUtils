package me.Beheld.smpUtils.listeners;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import me.Beheld.smpUtils.CombatManager;
import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.LingeringPotionSplashEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;

import java.util.*;

public class ItemRestrictionListener implements Listener {

    private final ConfigManager configManager;
    private final CombatManager combatManager;
    private final BypassManager bypass;

    // All spear material types (tiered weapons added in 1.21.11)
    private static final Set<Material> SPEAR_MATERIALS;
    static {
        Set<Material> spears = new HashSet<>();
        for (String name : List.of(
                "WOODEN_SPEAR", "STONE_SPEAR", "COPPER_SPEAR",
                "IRON_SPEAR", "DIAMOND_SPEAR", "GOLDEN_SPEAR", "NETHERITE_SPEAR")) {
            try {
                spears.add(Material.valueOf(name));
            } catch (IllegalArgumentException ignored) {
                // Material doesn't exist in this version, skip
            }
        }
        SPEAR_MATERIALS = Collections.unmodifiableSet(spears);
    }

    // Track players whose next velocity event should be blocked (lunge cooldown)
    private final Set<UUID> blockNextVelocity = new HashSet<>();

    // Track players who just right-clicked (to avoid applying cooldown on right-click animation)
    private final Set<UUID> justRightClicked = new HashSet<>();

    public ItemRestrictionListener(ConfigManager configManager, CombatManager combatManager,
                                  BypassManager bypass) {
        this.configManager = configManager;
        this.combatManager = combatManager;
        this.bypass = bypass;
    }

    // ═══════════════════════════════════════════════════════
    //  Bypass helpers
    // ═══════════════════════════════════════════════════════

    /** Players excused from cooldowns never have one applied, and are never blocked by a stale one. */
    private boolean bypassesCooldowns(Player player) {
        return bypass.has(player, BypassType.COOLDOWNS);
    }

    /** Players excused from item restrictions ignore the bans and in-combat lockouts below. */
    private boolean bypassesRestrictions(Player player) {
        return bypass.has(player, BypassType.RESTRICTIONS);
    }

    /**
     * Whether a vanilla item cooldown should stop this player acting. Kept separate from
     * {@link #isOnCooldown} because the spear and mace paths read {@code hasCooldown} directly.
     */
    private boolean blockedByCooldown(Player player, Material material) {
        return !bypassesCooldowns(player) && player.hasCooldown(material);
    }

    // ═══════════════════════════════════════════════════════
    //  PlayerInteractEvent - blocks items BEFORE they're used
    // ═══════════════════════════════════════════════════════

    // Not ignoreCancelled: Bukkit fires every RIGHT_CLICK_AIR interact already cancelled (there is
    // no block to use), so ignoreCancelled would skip every pearl / wind charge / potion thrown at
    // the sky. Whether the item use itself was denied by someone else is what matters here.
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(org.bukkit.event.player.PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        if (item == null) return;
        if (event.useItemInHand() == org.bukkit.event.Event.Result.DENY) return;
        // Cooldown and restriction bypasses are checked per-branch below rather than returning here,
        // because a player may hold one bypass and not the other.
        boolean skipRestrictions = bypassesRestrictions(player);

        Material type = item.getType();

        // Track right-clicks for spears to prevent cooldown application
        org.bukkit.event.block.Action action = event.getAction();
        if (SPEAR_MATERIALS.contains(type) &&
            (action == org.bukkit.event.block.Action.RIGHT_CLICK_AIR ||
             action == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK)) {
            justRightClicked.add(player.getUniqueId());
            // Schedule removal after 2 ticks
            org.bukkit.Bukkit.getScheduler().runTaskLater(
                combatManager.getPlugin(),
                () -> justRightClicked.remove(player.getUniqueId()),
                2L
            );
        }

        // ── Ender Pearl ──
        if (type == Material.ENDER_PEARL) {
            if (!skipRestrictions
                    && configManager.isEnderPearlDisabledInCombat() && combatManager.isInCombat(player)) {
                event.setCancelled(true);
                player.sendMessage(disabledInCombatMessage("Ender Pearls"));
                return;
            }
            if (isOnCooldown(player, Material.ENDER_PEARL)) {
                event.setCancelled(true);
                return;
            }
            // Don't set cooldown here - wait for PlayerLaunchProjectileEvent
            return;
        }

        // ── Wind Charge ──
        if (type == Material.WIND_CHARGE) {
            if (!skipRestrictions
                    && configManager.isWindChargeDisabledInCombat() && combatManager.isInCombat(player)) {
                event.setCancelled(true);
                player.sendMessage(disabledInCombatMessage("Wind Charges"));
                return;
            }
            if (isOnCooldown(player, Material.WIND_CHARGE)) {
                event.setCancelled(true);
                return;
            }
            // Don't set cooldown here - wait for PlayerLaunchProjectileEvent
            return;
        }

        // ── Riptide Trident ──
        // Cancel the interaction BEFORE the riptide can charge/activate. PlayerRiptideEvent
        // fires too late to reliably stop the launch, so we intercept the right-click here
        // (matching the DisableRiptide reference plugin). Riptide is only blocked in combat.
        if (type == Material.TRIDENT && hasRiptide(item)) {
            if (!skipRestrictions
                    && configManager.isRiptideTridentDisabledInCombat() && combatManager.isInCombat(player)) {
                event.setCancelled(true);
                player.sendMessage(disabledInCombatMessage("Riptide Tridents"));
                return;
            }
            if (isOnCooldown(player, Material.TRIDENT)) {
                event.setCancelled(true);
                return;
            }
            // Allowed - cooldown is applied in PlayerRiptideEvent once the launch succeeds.
            return;
        }

        // ── Banned potions (splash / lingering, thrown on right-click) ──
        if ((type == Material.SPLASH_POTION || type == Material.LINGERING_POTION)
                && (action == org.bukkit.event.block.Action.RIGHT_CLICK_AIR
                    || action == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK)
                && !skipRestrictions && isBannedPotion(item)) {
            event.setCancelled(true);
            player.sendMessage(disabledPotionMessage());
            return;
        }

    }

    // ═══════════════════════════════════════════════════════
    //  PlayerLaunchProjectileEvent - last line of defence, then cooldowns AFTER throw
    // ═══════════════════════════════════════════════════════

    /**
     * Backstop for the interact check: the launch itself is refused if the player is in combat
     * (or on cooldown), whatever path the throw took. Cancelling leaves the item unconsumed.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLaunchProjectileBlock(PlayerLaunchProjectileEvent event) {
        Player player = event.getPlayer();
        Material type = event.getItemStack().getType();
        boolean pearl = type == Material.ENDER_PEARL;
        if (!pearl && type != Material.WIND_CHARGE) return;

        boolean disabled = pearl ? configManager.isEnderPearlDisabledInCombat()
                : configManager.isWindChargeDisabledInCombat();
        if (disabled && !bypassesRestrictions(player) && combatManager.isInCombat(player)) {
            event.setCancelled(true);
            player.sendMessage(disabledInCombatMessage(pearl ? "Ender Pearls" : "Wind Charges"));
            return;
        }
        if (blockedByCooldown(player, type)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunchProjectile(PlayerLaunchProjectileEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItemStack();
        Material type = item.getType();

        // Apply cooldown AFTER the projectile is successfully launched
        if (type == Material.ENDER_PEARL) {
            int cooldown = getCooldown(configManager.getEnderPearlCooldownNormal(),
                    configManager.getEnderPearlCooldownCombat(), player);
            setCooldown(player, Material.ENDER_PEARL, cooldown);
        }
        else if (type == Material.WIND_CHARGE) {
            int cooldown = getCooldown(configManager.getWindChargeCooldownNormal(),
                    configManager.getWindChargeCooldownCombat(), player);
            setCooldown(player, Material.WIND_CHARGE, cooldown);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  EntityDamageByEntityEvent - spear cooldowns (MaceCD pattern)
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;

        ItemStack weapon = player.getInventory().getItemInMainHand();
        Material weaponType = weapon.getType();

        // Mace: a vanilla item cooldown alone does not stop attacking, so the swing itself is
        // blocked while on cooldown and the cooldown is applied after a hit that lands.
        if (weaponType == Material.MACE) {
            if (blockedByCooldown(player, weaponType)) {
                event.setCancelled(true);
                return;
            }
            setCooldown(player, Material.MACE, getCooldown(
                    configManager.getMaceCooldownNormal(), configManager.getMaceCooldownCombat(), player));
            return;
        }

        if (!SPEAR_MATERIALS.contains(weaponType)) return;

        // Block attack if on cooldown (cooldown is applied on lunge in PlayerInteractEvent)
        if (blockedByCooldown(player, weaponType)) {
            event.setCancelled(true);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  PlayerRiptideEvent - riptide tridents
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRiptide(PlayerRiptideEvent event) {
        Player player = event.getPlayer();

        // Primary gating happens in onPlayerInteract (cancelling the right-click before the
        // riptide charges). PlayerRiptideEvent isn't reliably cancellable, so for any launch
        // that slips through while in combat we zero out the player's velocity on the next
        // tick - after the riptide impulse has been applied - snapping them back in place.
        if (!bypassesRestrictions(player)
                && configManager.isRiptideTridentDisabledInCombat() && combatManager.isInCombat(player)) {
            Bukkit.getScheduler().runTask(combatManager.getPlugin(), () -> {
                if (player.isOnline()) {
                    player.setVelocity(new Vector(0, 0, 0));
                }
            });
            return;
        }

        // Apply the cooldown after a successful riptide so the next attempt is blocked.
        int cooldown = getCooldown(configManager.getRiptideTridentCooldownNormal(),
                configManager.getRiptideTridentCooldownCombat(), player);
        setCooldown(player, Material.TRIDENT, cooldown);
    }

    // ═══════════════════════════════════════════════════════
    //  Elytra
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityToggleGlide(EntityToggleGlideEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        if (!event.isGliding()) return;
        if (bypassesRestrictions(player)) return;

        if (!configManager.isElytraEnabled()) {
            event.setCancelled(true);
            player.sendMessage(disabledMessage("Elytra"));
            return;
        }
        // Elytra is disabled in combat
        if (combatManager.isInCombat(player) && configManager.isElytraDisabledInCombat()) {
            event.setCancelled(true);
            player.sendMessage(disabledMessage("Elytra (disabled in combat)"));
            return;
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Banned Potions (drinking)
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        if (event.getItem().getType() == Material.POTION && !bypassesRestrictions(player)
                && isBannedPotion(event.getItem())) {
            event.setCancelled(true);
            player.sendMessage(disabledPotionMessage());
            return;
        }

        // Enchanted golden apple eat cooldown (separate in/out of combat values)
        if (event.getItem().getType() == Material.ENCHANTED_GOLDEN_APPLE) {
            if (isOnCooldown(player, Material.ENCHANTED_GOLDEN_APPLE)) {
                event.setCancelled(true);
                player.sendMessage(Component.text("Enchanted golden apples are on cooldown!", NamedTextColor.RED));
                return;
            }
            // Apply the cooldown (combat-aware) after this apple is eaten; setCooldown no-ops if 0
            int cooldownSeconds = getCooldown(configManager.getEnchantedGappleCooldownNormal(),
                    configManager.getEnchantedGappleCooldownCombat(), player);
            setCooldown(player, Material.ENCHANTED_GOLDEN_APPLE, cooldownSeconds);
        }
    }

    /**
     * Returns true if the item is a banned potion, resolving its base potion type and tier
     * against the configured tier-1 / tier-2 bans.
     */
    private boolean isBannedPotion(ItemStack item) {
        if (item == null) return false;
        if (item.getItemMeta() instanceof PotionMeta potionMeta) {
            return configManager.isPotionTypeBanned(potionMeta.getBasePotionType());
        }
        return false;
    }

    // ═══════════════════════════════════════════════════════
    //  Arrows
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityShootBow(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (bypassesRestrictions(player)) return;

        if (!configManager.isArrowsEnabled()) {
            event.setCancelled(true);
            player.sendMessage(disabledMessage("Arrows"));
            return;
        }

        // Disabled tipped arrows (by base potion type + tier)
        if (event.getProjectile() instanceof Arrow arrow
                && configManager.isPotionTypeBanned(arrow.getBasePotionType())) {
            event.setCancelled(true);
            player.sendMessage(disabledPotionMessage());
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Banned Potions - splash / lingering / dispense / brew
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPotionSplash(PotionSplashEvent event) {
        if (!(event.getPotion().getShooter() instanceof Player player)) return;
        if (bypassesRestrictions(player)) return;
        if (!isBannedPotion(event.getPotion().getItem())) return;

        boolean affectsPlayer = false;
        for (LivingEntity entity : event.getAffectedEntities()) {
            if (entity instanceof Player) {
                event.setIntensity(entity, 0.0);
                affectsPlayer = true;
            }
        }

        if (affectsPlayer) {
            // Let the splash happen but neutralise it for players
            player.sendMessage(disabledPotionMessage());
        } else {
            event.setCancelled(true);
            player.getInventory().addItem(event.getPotion().getItem());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLingeringPotionSplash(LingeringPotionSplashEvent event) {
        if (!(event.getEntity().getShooter() instanceof Player player)) return;
        if (bypassesRestrictions(player)) return;
        if (!isBannedPotion(event.getEntity().getItem())) return;

        event.setCancelled(true);
        player.getInventory().addItem(event.getEntity().getItem());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockDispense(BlockDispenseEvent event) {
        if (isBannedPotion(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBrew(BrewEvent event) {
        for (ItemStack result : event.getResults()) {
            if (isBannedPotion(result)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Cooldown System
    // ═══════════════════════════════════════════════════════

    /**
     * Checks if the player has an active vanilla cooldown on the given material.
     */
    private boolean isOnCooldown(Player player, Material material) {
        if (bypassesCooldowns(player)) return false;
        return player.getCooldown(material) > 0;
    }

    /**
     * Sets a vanilla cooldown using Math.max() to ensure our cooldown takes precedence.
     * Scheduled on the next tick to avoid timing conflicts, matching CustomCooldownsPlus pattern.
     *
     * @param player   The player to apply the cooldown to
     * @param material The material to apply the cooldown to
     * @param seconds  Cooldown duration in seconds
     */
    private void setCooldown(Player player, Material material, int seconds) {
        if (seconds <= 0) return;
        // Gated here rather than at each call site, so every cooldown this plugin applies - pearl,
        // wind charge, trident, gapple, mace - is covered by the one check.
        if (bypassesCooldowns(player)) return;

        final int cooldownTicks = (int)(seconds * 20.0);
        org.bukkit.Bukkit.getScheduler().runTask(combatManager.getPlugin(), () -> {
            int currentVanillaCooldown = player.getCooldown(material);
            player.setCooldown(material, Math.max(cooldownTicks, currentVanillaCooldown));
        });
    }

    private int getCooldown(int normalCooldown, int combatCooldown, Player player) {
        if (combatManager.isInCombat(player)) {
            return combatCooldown;
        }
        return normalCooldown;
    }

    private Component disabledMessage(String itemName) {
        return Component.text(itemName + " are currently disabled!", NamedTextColor.RED);
    }

    private Component disabledInCombatMessage(String itemName) {
        return Component.text(itemName + " are disabled while in combat!", NamedTextColor.RED);
    }

    private Component disabledPotionMessage() {
        return Component.text("That potion is currently disabled!", NamedTextColor.RED);
    }

    /**
     * Returns true if the item is enchanted with Riptide.
     */
    private boolean hasRiptide(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return false;
        for (Enchantment enchantment : item.getEnchantments().keySet()) {
            if (enchantment.getKey().getKey().equalsIgnoreCase("riptide")) {
                return true;
            }
        }
        return false;
    }

    // ═══════════════════════════════════════════════════════
    //  PlayerItemHeldEvent - prevent switching to spears while on cooldown (MaceCD pattern)
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerItemHeld(org.bukkit.event.player.PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        int newSlot = event.getNewSlot();
        ItemStack newItem = player.getInventory().getItem(newSlot);

        if (newItem == null || newItem.getType() == Material.AIR) return;

        // Check if switching to a spear while on cooldown
        if (SPEAR_MATERIALS.contains(newItem.getType()) && blockedByCooldown(player, newItem.getType())) {
            event.setCancelled(true);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  PlayerAnimationEvent - detect spear lunge via arm swing
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerAnimation(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;

        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();

        // Check if main hand has Lunge enchantment
        int lungeLevel = getLungeLevel(item);
        if (lungeLevel <= 0) return; // Not a lunge spear

        Material type = item.getType();

        // Skip if player just right-clicked (not a lunge)
        if (justRightClicked.contains(player.getUniqueId())) {
            return;
        }

        // Block the lunge entirely while in combat if configured
        if (!bypassesRestrictions(player)
                && configManager.isSpearDisabledInCombat() && combatManager.isInCombat(player)) {
            event.setCancelled(true);
            blockNextVelocity.add(player.getUniqueId());
            player.sendMessage(disabledInCombatMessage("Lunge spears"));
            return;
        }

        // Block if on cooldown
        if (blockedByCooldown(player, type)) {
            event.setCancelled(true);
            blockNextVelocity.add(player.getUniqueId()); // Flag for velocity cancellation
            return;
        }

        // Apply cooldown on arm swing (lunge activation). Set directly rather than through
        // setCooldown() because the lunge needs it this tick, so the bypass is checked here too.
        if (bypassesCooldowns(player)) return;
        int cooldown = getCooldown(configManager.getSpearCooldownNormal(),
                configManager.getSpearCooldownCombat(), player);
        player.setCooldown(type, cooldown * 20);
    }

    // ═══════════════════════════════════════════════════════
    //  PlayerVelocityEvent - cancel lunge velocity when on cooldown
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerVelocity(PlayerVelocityEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        if (!blockNextVelocity.remove(uuid)) return; // Not flagged

        Vector velocity = event.getVelocity();
        double horizontalSpeed = Math.sqrt(velocity.getX() * velocity.getX() + velocity.getZ() * velocity.getZ());

        // Only cancel if it's an actual lunge impulse (horizontal speed > 0.3)
        if (horizontalSpeed > 0.3) {
            org.bukkit.Bukkit.getScheduler().runTaskLater(
                combatManager.getPlugin(),
                () -> {
                    Player player = org.bukkit.Bukkit.getPlayer(uuid);
                    if (player != null && player.isOnline()) {
                        player.setVelocity(new Vector(0, 0, 0));
                    }
                },
                1L // 1 tick later
            );
        }
    }

    /**
     * Gets the Lunge enchantment level from an item.
     * Returns 0 if the item doesn't have Lunge.
     */
    private int getLungeLevel(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return 0;

        for (Map.Entry<Enchantment, Integer> entry : item.getEnchantments().entrySet()) {
            String key = entry.getKey().getKey().getKey().toLowerCase();
            if (key.contains("lunge")) {
                return entry.getValue();
            }
        }
        return 0;
    }
}
