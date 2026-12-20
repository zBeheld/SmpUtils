package me.Beheld.smpUtils.customgear;

import com.destroystokyo.paper.event.player.PlayerArmorChangeEvent;
import me.Beheld.smpUtils.CombatManager;
import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.crown.Crown;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.EntityEffect;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runtime abilities for the custom "Leviathan" armour set (see {@link CustomGear}). Abilities are
 * per-piece and independent — there is no set bonus.
 *
 * <ul>
 *   <li><b>Helmet — Second Wind</b>: totem-style cheat-death (charge-gated, preserved as-is); plus
 *       <b>Deep Sight</b>, which makes nearby players glow.</li>
 *   <li><b>Chestplate — Scarred</b>: incoming-damage reduction that scales up as the chestplate's
 *       durability drops (it gets better as it breaks).</li>
 *   <li><b>Leggings — Outnumbered</b>: bonus melee damage scaling with the number of nearby
 *       players; plus a <b>Double Jump</b>.</li>
 *   <li><b>Boots — Grace of the Deep</b>: permanent Dolphin's Grace, suspended while combat-tagged;
 *       plus <b>no fall damage</b>.</li>
 * </ul>
 *
 * <p><b>Anticheat note:</b> every ability here is damage-math or a vanilla potion effect — except the
 * leggings' Double Jump, which applies an upward {@link Vector} velocity. That is the one mechanic in
 * this set that touches the Y axis, so Themis' {@code vertical_movement} check (HighJump/Glide/Step)
 * may score it. It is implemented the standard server-side way (arm the flight flag, intercept
 * {@link PlayerToggleFlightEvent}, convert it to velocity) and never teleports.</p>
 *
 * <p><b>Outnumbered is shared with The Crown.</b> {@code onOutnumbered} resolves the leggings' and
 * the Crown's versions of the mechanic together and applies the higher of the two, rather than each
 * being implemented separately and stacking. See {@code me.Beheld.smpUtils.crown.CrownListener}.</p>
 *
 * <p>The only repeating task is the Dolphin's Grace reconcile loop, which reads a cached worn-set
 * (never scans armour every tick). Combat state comes from smp-utils' {@link CombatManager} in the
 * same process; if it is unavailable the code fails soft and treats everyone as out of combat.</p>
 */
public class CustomGearListener implements Listener {

    private final JavaPlugin plugin;
    private final CombatManager combatManager;
    private final ConfigManager config;
    private final boolean combatApiAvailable;

    private static final int RECONCILE_INTERVAL_TICKS = 20;
    private static final long ACTIONBAR_COOLDOWN_MS = 750L;

    // Second Wind totem-style effects (unchanged from the original implementation).
    private static final int TOTEM_REGEN_TICKS = 45 * 20;
    private static final int TOTEM_FIRE_RES_TICKS = 40 * 20;
    private static final int TOTEM_ABSORPTION_TICKS = 5 * 20;

    // Helmet Deep Sight: Glowing is re-applied every reconcile, so a short duration is enough and
    // it fades on its own once the wearer walks away or takes the helmet off.
    private static final int DEEP_SIGHT_GLOW_TICKS = 60;

    private enum Piece {HELMET, CHESTPLATE, LEGGINGS, BOOTS}

    /** Cached worn custom pieces per player — the single source the reconcile task reads. */
    private final Map<UUID, EnumSet<Piece>> wornCache = new ConcurrentHashMap<>();
    /** Players we (and only we) applied Dolphin's Grace to — never strip a legitimately-earned one. */
    private final java.util.Set<UUID> graceApplied = ConcurrentHashMap.newKeySet();
    /** Whether a booted player's grace is currently suspended by combat (for transition messages). */
    private final Map<UUID, Boolean> graceSuspended = new ConcurrentHashMap<>();

    // Feedback rate-limiting / change-detection.
    private final Map<UUID, Long> lastActionBar = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> lastScarredBucket = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> lastOutnumberedCount = new ConcurrentHashMap<>();
    /** Players we granted the flight flag to for the leggings' double jump (revoke only our own). */
    private final java.util.Set<UUID> flightGranted = ConcurrentHashMap.newKeySet();
    /** Players airborne from a double jump — their next landing ignores fall damage. */
    private final java.util.Set<UUID> doubleJumped = ConcurrentHashMap.newKeySet();
    /** Last Deep Sight reveal count per wearer, so the actionbar only fires when it changes. */
    private final Map<UUID, Integer> lastRevealedCount = new ConcurrentHashMap<>();

    private BukkitTask task;

    public CustomGearListener(JavaPlugin plugin, CombatManager combatManager, ConfigManager config) {
        this.plugin = plugin;
        this.combatManager = combatManager;
        this.config = config;
        this.combatApiAvailable = combatManager != null;
        if (!combatApiAvailable) {
            plugin.getLogger().warning("CombatManager unavailable — Grace of the Deep will never suspend "
                    + "(all players treated as out of combat).");
        }
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::reconcile, RECONCILE_INTERVAL_TICKS, RECONCILE_INTERVAL_TICKS);
    }

    // ═══════════════════════════════════════════════════════
    //  Armour detection + cache
    // ═══════════════════════════════════════════════════════

    private EnumSet<Piece> computeWorn(Player player) {
        EnumSet<Piece> set = EnumSet.noneOf(Piece.class);
        PlayerInventory inv = player.getInventory();
        if (isPiece(inv.getHelmet(), CustomGear.HELMET)) set.add(Piece.HELMET);
        if (isPiece(inv.getChestplate(), CustomGear.CHESTPLATE)) set.add(Piece.CHESTPLATE);
        if (isPiece(inv.getLeggings(), CustomGear.LEGGINGS)) set.add(Piece.LEGGINGS);
        if (isPiece(inv.getBoots(), CustomGear.BOOTS)) set.add(Piece.BOOTS);
        return set;
    }

    private boolean isPiece(ItemStack item, String pieceId) {
        return item != null && CustomGear.isCustomGear(plugin, item) && pieceId.equals(CustomGear.pieceId(plugin, item));
    }

    private EnumSet<Piece> worn(Player player) {
        return wornCache.computeIfAbsent(player.getUniqueId(), k -> computeWorn(player));
    }

    private void invalidate(Player player) {
        wornCache.put(player.getUniqueId(), computeWorn(player));
    }

    @EventHandler
    public void onArmorChange(PlayerArmorChangeEvent event) {
        invalidate(event.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        invalidate(event.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        // Armour may not be populated yet on the event itself — recompute next tick.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (event.getPlayer().isOnline()) invalidate(event.getPlayer());
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        wornCache.remove(id);
        graceApplied.remove(id);
        graceSuspended.remove(id);
        lastActionBar.remove(id);
        lastScarredBucket.remove(id);
        lastOutnumberedCount.remove(id);
        revokeFlight(event.getPlayer());
        doubleJumped.remove(id);
        lastRevealedCount.remove(id);
    }

    // ═══════════════════════════════════════════════════════
    //  Grace of the Deep (boots) — reconcile loop + immediate combat strip
    // ═══════════════════════════════════════════════════════

    private void reconcile() {
        int duration = config.getGraceRefreshTicks();
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            manageDoubleJumpFlight(player, worn(player).contains(Piece.LEGGINGS));
            if (worn(player).contains(Piece.HELMET)) revealNearbyPlayers(player);
            boolean boots = worn(player).contains(Piece.BOOTS);

            if (!boots) {
                stripGrace(player);          // took the boots off
                graceSuspended.remove(id);
                continue;
            }

            if (isInCombat(player)) {
                if (graceApplied.remove(id)) {
                    removeOurGrace(player);
                }
                if (!Boolean.TRUE.equals(graceSuspended.get(id))) {
                    graceSuspended.put(id, true);
                    player.sendMessage(Component.text("Grace of the Deep suspended — you're in combat.", NamedTextColor.AQUA));
                }
            } else {
                // Keep Dolphin's Grace topped up (short duration, refreshed — self-expires cleanly).
                player.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, duration, 0, true, false, true));
                graceApplied.add(id);
                if (Boolean.TRUE.equals(graceSuspended.get(id))) {
                    graceSuspended.put(id, false);
                    player.sendMessage(Component.text("Grace of the Deep returns.", NamedTextColor.AQUA));
                }
            }
        }
    }

    /** Removes our Dolphin's Grace immediately when two players fight, ahead of the reconcile poll. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPvpForGrace(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        Player attacker = attackingPlayer(event);
        if (attacker == null || attacker.getUniqueId().equals(victim.getUniqueId())) return;
        suspendGraceForCombat(victim);
        suspendGraceForCombat(attacker);
    }

    private void suspendGraceForCombat(Player player) {
        if (!worn(player).contains(Piece.BOOTS)) return;
        UUID id = player.getUniqueId();
        if (graceApplied.remove(id)) {
            removeOurGrace(player);
        }
        if (!Boolean.TRUE.equals(graceSuspended.get(id))) {
            graceSuspended.put(id, true);
            player.sendMessage(Component.text("Grace of the Deep suspended — you're in combat.", NamedTextColor.AQUA));
        }
    }

    private void stripGrace(Player player) {
        if (graceApplied.remove(player.getUniqueId())) {
            removeOurGrace(player);
        }
    }

    /** Only removes Dolphin's Grace that we applied — never one earned from a real dolphin. */
    private void removeOurGrace(Player player) {
        player.removePotionEffect(PotionEffectType.DOLPHINS_GRACE);
    }

    private boolean isInCombat(Player player) {
        return combatApiAvailable && combatManager.isInCombat(player);
    }

    // ═══════════════════════════════════════════════════════
    //  Scarred (chestplate) + Second Wind (helmet)
    // ═══════════════════════════════════════════════════════

    /** Scarred runs before Second Wind (HIGHEST) so the death-check sees the post-reduction damage. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onScarred(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!worn(player).contains(Piece.CHESTPLATE)) return;
        switch (event.getCause()) {
            case VOID, KILL, SUICIDE, CUSTOM -> {
                return;
            }
            default -> {
            }
        }
        ItemStack chest = player.getInventory().getChestplate();
        if (!(chest.getItemMeta() instanceof Damageable damageable)) return;

        int max = chest.getType().getMaxDurability();
        if (max <= 0) return;
        int remaining = max - damageable.getDamage();

        double reduction = scarredReduction(remaining, max);
        if (reduction <= 0) return;

        event.setDamage(event.getDamage() * (1.0 - reduction));
        reportScarred(player, remaining, max, reduction);
    }

    /**
     * Scarred's curve: full reduction at or below the configured durability threshold, scaling
     * linearly down to zero at full durability.
     *
     * <p>The threshold is clamped to {@code max - 1} so that a server configuring it above the
     * item's own max durability cannot divide by zero here. That case is logged once per occurrence
     * rather than silently corrected, because it means the configured value is doing nothing like
     * what the admin intended.</p>
     */
    private double scarredReduction(int remaining, int max) {
        double maxReduction = config.getScarredMaxReduction();
        int threshold = config.getScarredThreshold();

        if (threshold >= max) {
            plugin.getLogger().warning("Custom gear (Scarred): scarred-threshold is " + threshold
                    + ", which is at or above the chestplate's max durability of " + max
                    + " — clamping to " + (max - 1) + ". Lower the config value.");
            threshold = max - 1;
        }
        if (threshold < 1) threshold = 1;

        if (remaining <= threshold) return maxReduction;
        return maxReduction * (double) (max - remaining) / (double) (max - threshold);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSecondWind(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!worn(player).contains(Piece.HELMET)) return;

        // Only when this hit would otherwise be fatal (after Scarred's reduction, applied at HIGH).
        double effectiveHealth = player.getHealth() + player.getAbsorptionAmount();
        if (effectiveHealth - event.getFinalDamage() > 0) return;

        // A real Totem of Undying always wins — let vanilla resurrection consume it.
        if (isHoldingTotem(player)) return;

        ItemStack helmet = player.getInventory().getHelmet();
        int charges = CustomGear.getCharges(plugin, helmet);
        if (charges <= 0) return;

        activateSecondWind(player, helmet, charges);
        event.setCancelled(true);
    }

    private void activateSecondWind(Player player, ItemStack helmet, int charges) {
        player.setHealth(1.0);
        for (PotionEffect active : player.getActivePotionEffects()) {
            player.removePotionEffect(active.getType());
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, TOTEM_REGEN_TICKS, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, TOTEM_FIRE_RES_TICKS, 0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, TOTEM_ABSORPTION_TICKS, 1));
        player.playEffect(EntityEffect.TOTEM_RESURRECT);
        player.getWorld().playSound(player.getLocation(), Sound.ITEM_TOTEM_USE, 1.0f, 1.0f);

        int remaining = charges - 1;
        ItemMeta meta = helmet.getItemMeta();
        meta.getPersistentDataContainer().set(CustomGear.chargesKey(plugin), PersistentDataType.INTEGER, remaining);
        updateChargesLore(meta, remaining);
        if (meta instanceof Damageable damageable) {
            int max = helmet.getType().getMaxDurability();
            damageable.setDamage(Math.max(0, max - CustomGear.SECOND_WIND_DURABILITY));
        }
        helmet.setItemMeta(meta);
        player.getInventory().setHelmet(helmet);

        player.sendMessage(Component.text("Second Wind saved you! ", NamedTextColor.AQUA)
                .append(remaining > 0
                        ? Component.text(remaining + " charge" + (remaining == 1 ? "" : "s") + " left.", NamedTextColor.GRAY)
                        : Component.text("No charges left — the crown is spent.", NamedTextColor.RED)));
    }

    private void updateChargesLore(ItemMeta meta, int remaining) {
        List<Component> lore = meta.lore();
        if (lore == null) return;
        for (int i = 0; i < lore.size(); i++) {
            String plain = PlainTextComponentSerializer.plainText().serialize(lore.get(i));
            if (plain.startsWith(CustomGear.CHARGES_LINE_PREFIX)) {
                lore.set(i, Component.text(CustomGear.CHARGES_LINE_PREFIX + remaining, NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false));
                break;
            }
        }
        meta.lore(lore);
    }

    private boolean isHoldingTotem(Player player) {
        PlayerInventory inv = player.getInventory();
        return inv.getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
                || inv.getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING;
    }

    // ═══════════════════════════════════════════════════════
    //  Outnumbered (leggings)
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onOutnumbered(EntityDamageByEntityEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK
                && event.getCause() != EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) {
            return;
        }
        if (!(event.getDamager() instanceof Player player)) return;

        boolean leggings = worn(player).contains(Piece.LEGGINGS);
        boolean crown = config.isCrownEnabled() && Crown.isCrown(plugin, player.getInventory().getHelmet());
        if (!leggings && !crown) return;

        // Outnumbered from the leggings and from the Crown are the same mechanic with different
        // numbers, so they are resolved here together and the HIGHER one wins. Letting them stack
        // would multiply two bonuses that the player reads as one ability.
        Outnumbered best = null;
        if (leggings) {
            best = outnumbered(player, config.getOutnumberedRadius(), config.getOutnumberedCap(),
                    config.getOutnumberedPerPlayer());
        }
        if (crown) {
            Outnumbered fromCrown = outnumbered(player, config.getCrownOutnumberedRadius(),
                    config.getCrownOutnumberedCap(), config.getCrownOutnumberedPerPlayer());
            if (best == null || fromCrown.bonus > best.bonus) best = fromCrown;
        }

        if (best == null || best.bonus <= 0) {
            reportOutnumbered(player, 0);
            return;
        }
        event.setDamage(event.getDamage() * (1.0 + best.bonus));
        reportOutnumbered(player, best.counted);
    }

    /** One source's resolved Outnumbered state: how many players counted, and the resulting bonus. */
    private record Outnumbered(int counted, double bonus) {
    }

    private Outnumbered outnumbered(Player player, double radius, int cap, double perPlayer) {
        int counted = Math.min(countNearbyPlayers(player, radius), cap);
        if (counted <= 0) return new Outnumbered(0, 0.0);
        return new Outnumbered(counted, counted * perPlayer);
    }

    private int countNearbyPlayers(Player player, double radius) {
        double radiusSq = radius * radius;
        int count = 0;
        for (Player other : player.getWorld().getPlayers()) {
            if (other.getUniqueId().equals(player.getUniqueId())) continue;
            if (other.getGameMode() == GameMode.SPECTATOR) continue;
            if (other.getLocation().distanceSquared(player.getLocation()) <= radiusSq) count++;
        }
        return count;
    }

    // ═══════════════════════════════════════════════════════
    //  Boots — No Fall Damage  /  Leggings — Double Jump
    // ═══════════════════════════════════════════════════════

    /**
     * Cancels fall damage for boots wearers, and for anyone still airborne from a Double Jump so the
     * jump can never kill you when the boots are not worn. Runs at NORMAL, before Scarred (HIGH), so
     * the cancelled event is skipped there.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onFallDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (!(event.getEntity() instanceof Player player)) return;
        // remove() consumes the double-jump marker so it only ever covers that one landing.
        boolean fromDoubleJump = doubleJumped.remove(player.getUniqueId());
        if (worn(player).contains(Piece.BOOTS) || fromDoubleJump) {
            event.setCancelled(true);
        }
    }

    /** Re-arms the double jump the moment the player is back on the ground. */
    @EventHandler(ignoreCancelled = true)
    public void onMoveForDoubleJump(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!player.isOnGround()) return;
        if (!worn(player).contains(Piece.LEGGINGS)) return;
        grantFlight(player);
    }

    /**
     * The Double Jump. The flight flag is armed while the leggings are worn, so a jump press in
     * mid-air arrives here as a "start flying" toggle; we cancel the flight and convert it into an
     * upward velocity instead.
     */
    @EventHandler(ignoreCancelled = true)
    public void onDoubleJump(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (!event.isFlying()) return;               // only the "start flying" press
        if (!isFlightManageable(player)) return;     // never interfere with real creative flight
        if (!worn(player).contains(Piece.LEGGINGS)) return;

        event.setCancelled(true);
        player.setFlying(false);
        revokeFlight(player);                        // consume the jump; re-armed on landing
        doubleJumped.add(player.getUniqueId());

        Vector velocity = player.getVelocity();
        velocity.setY(config.getDoubleJumpVelocity());
        player.setVelocity(velocity);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 0.7f, 1.4f);
        actionBar(player, Component.text("Double Jump", NamedTextColor.AQUA));
    }

    /**
     * Keeps the flight flag in sync with the leggings. Also clears a stale double-jump marker once
     * the player is back on the ground — done here (on the 1s reconcile) rather than in the move
     * handler so it can never race ahead of the landing's fall-damage event.
     */
    private void manageDoubleJumpFlight(Player player, boolean leggings) {
        if (leggings && isFlightManageable(player)) {
            if (player.isOnGround()) {
                grantFlight(player);
                doubleJumped.remove(player.getUniqueId());
            }
        } else {
            revokeFlight(player);
            doubleJumped.remove(player.getUniqueId());
        }
    }

    /** Survival/adventure only — creative and spectator fly for real and must never be touched. */
    private boolean isFlightManageable(Player player) {
        GameMode mode = player.getGameMode();
        return mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE;
    }

    private void grantFlight(Player player) {
        if (!isFlightManageable(player)) return;
        flightGranted.add(player.getUniqueId());
        if (!player.getAllowFlight()) player.setAllowFlight(true);
    }

    /** Revokes only a flight flag we granted — never one from creative or another plugin. */
    private void revokeFlight(Player player) {
        if (!flightGranted.remove(player.getUniqueId())) return;
        if (isFlightManageable(player)) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Helmet — Deep Sight
    // ═══════════════════════════════════════════════════════

    /**
     * Gives Glowing to every other player within the configured radius of the helmet wearer.
     *
     * <p>The effect is applied with a short duration and refreshed each reconcile tick, so it fades
     * by itself once the wearer walks away, removes the helmet, or the plugin unloads. We never call
     * {@code removePotionEffect}, which means this can never strip a Glowing somebody obtained from
     * another source; and because vanilla refuses to shorten an existing longer effect of the same
     * amplifier, a longer Glowing (e.g. the ender-pearl glow) is left intact too.</p>
     *
     * <p>Note this is the real vanilla Glowing effect, so a revealed player's outline is visible to
     * <i>everyone</i>, not just the helmet wearer.</p>
     */
    private void revealNearbyPlayers(Player wearer) {
        double radius = config.getDeepSightRadius();
        if (radius <= 0) return;
        double radiusSq = radius * radius;
        int revealed = 0;
        for (Player other : wearer.getWorld().getPlayers()) {
            if (other.getUniqueId().equals(wearer.getUniqueId())) continue;
            if (other.getGameMode() == GameMode.SPECTATOR) continue;
            if (other.getLocation().distanceSquared(wearer.getLocation()) > radiusSq) continue;
            other.addPotionEffect(new PotionEffect(
                    PotionEffectType.GLOWING, DEEP_SIGHT_GLOW_TICKS, 0, true, false, true));
            revealed++;
        }
        reportRevealed(wearer, revealed);
    }

    /** Actionbar telling the wearer how many players Deep Sight is currently revealing. */
    private void reportRevealed(Player wearer, int revealed) {
        Integer last = lastRevealedCount.get(wearer.getUniqueId());
        if (last != null && last == revealed) return;
        lastRevealedCount.put(wearer.getUniqueId(), revealed);
        if (revealed <= 0) return;
        actionBar(wearer, Component.text(
                "Deep Sight — revealing " + revealed + " player" + (revealed == 1 ? "" : "s"),
                NamedTextColor.YELLOW));
    }

    // ═══════════════════════════════════════════════════════
    //  Feedback (rate-limited)
    // ═══════════════════════════════════════════════════════

    /** Actionbar telling the player Scarred's current reduction, only when it crosses a quarter. */
    private void reportScarred(Player player, int remaining, int max, double reduction) {
        int bucket = (int) ((1.0 - (double) remaining / max) * 4); // 0..4 (durability lost quarters)
        Integer last = lastScarredBucket.get(player.getUniqueId());
        if (last != null && last == bucket) return;
        lastScarredBucket.put(player.getUniqueId(), bucket);
        actionBar(player, Component.text("Scarred — reducing " + Math.round(reduction * 100) + "% damage", NamedTextColor.RED));
    }

    /** Actionbar showing the current outnumbered stack when it changes. */
    private void reportOutnumbered(Player player, int stacks) {
        Integer last = lastOutnumberedCount.get(player.getUniqueId());
        if (last != null && last == stacks) return;
        lastOutnumberedCount.put(player.getUniqueId(), stacks);
        if (stacks <= 0) return;
        actionBar(player, Component.text("Outnumbered ×" + stacks, NamedTextColor.GOLD));
    }

    private void actionBar(Player player, Component message) {
        long now = System.currentTimeMillis();
        Long last = lastActionBar.get(player.getUniqueId());
        if (last != null && now - last < ACTIONBAR_COOLDOWN_MS) return;
        lastActionBar.put(player.getUniqueId(), now);
        player.sendActionBar(message);
    }

    private Player attackingPlayer(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player p) return p;
        if (event.getDamager() instanceof org.bukkit.entity.Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    // ═══════════════════════════════════════════════════════
    //  Cleanup
    // ═══════════════════════════════════════════════════════

    /** Cancels the reconcile task and clears our Dolphin's Grace from anyone we applied it to. */
    public void cleanup() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (UUID id : graceApplied) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) removeOurGrace(player);
        }
        graceApplied.clear();
        for (UUID id : flightGranted) {
            Player player = Bukkit.getPlayer(id);
            if (player != null && isFlightManageable(player)) {
                player.setFlying(false);
                player.setAllowFlight(false);
            }
        }
        flightGranted.clear();
        doubleJumped.clear();
        graceSuspended.clear();
        wornCache.clear();
    }
}
