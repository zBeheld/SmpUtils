package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.potion.PotionEffectType;

/**
 * Small rule toggles: ban bed bombing (using beds in the Nether/End where they explode) and
 * ban killing villagers (villagers become immortal to everything except zombie attacks).
 * Each checks its config live.
 */
public class MiscRulesListener implements Listener {

    /** Players with this permission are never hidden in death messages, even while invisible. */
    private static final String OBFUSCATE_BYPASS_PERMISSION = "smputils.obfuscate.bypass";

    private final ConfigManager configManager;
    private final BypassManager bypass;

    public MiscRulesListener(ConfigManager configManager, BypassManager bypass) {
        this.configManager = configManager;
        this.bypass = bypass;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBedInteract(PlayerInteractEvent event) {
        if (!configManager.isBanBedBombing()) return;
        if (bypass.has(event.getPlayer(), BypassType.MISC_RULES)) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Block block = event.getClickedBlock();
        if (block == null || !Tag.BEDS.isTagged(block.getType())) return;

        World.Environment env = block.getWorld().getEnvironment();
        if (env == World.Environment.NETHER || env == World.Environment.THE_END) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(Component.text("Bed bombing is disabled!", NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVillagerDamage(EntityDamageEvent event) {
        if (!configManager.isBanKillingVillagers()) return;
        if (!(event.getEntity() instanceof Villager)) return;

        // Allow zombie attacks (so villagers can still be killed/converted by zombies);
        // cancel everything else.
        if (event instanceof EntityDamageByEntityEvent byEntity && byEntity.getDamager() instanceof Zombie) {
            return;
        }
        // An excused player may kill villagers; everyone else (and every other damage source,
        // which has no player to excuse) still cannot.
        if (event instanceof EntityDamageByEntityEvent byPlayer
                && byPlayer.getDamager() instanceof Player player
                && bypass.has(player, BypassType.MISC_RULES)) {
            return;
        }
        event.setCancelled(true);
    }

    /**
     * When enabled, obfuscates the name of any invisible combatant in the death message - both the
     * victim (when they die invisible) and the killer (when they get a kill while invisible). The
     * killer may be a player or a living mob; players holding {@link #OBFUSCATE_BYPASS_PERMISSION}
     * are never hidden. The replacement text comes from the configurable obfuscation format.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!configManager.isObfuscateInvisibleNames()) return;

        Component message = event.deathMessage();
        if (message == null) return;

        Player victim = event.getEntity();

        // Victim's own name, when they die while invisible.
        if (isHiddenWhileInvisible(victim)) {
            message = obfuscateName(message, victim.getName());
        }

        // Resolve whoever dealt the killing blow: a player kill, otherwise a living mob taken from
        // the last damage event (getKiller() only returns players, so mobs need this fallback).
        LivingEntity killer = victim.getKiller();
        if (killer == null
                && victim.getLastDamageCause() instanceof EntityDamageByEntityEvent byEntity
                && byEntity.getDamager() instanceof LivingEntity living) {
            killer = living;
        }

        if (killer != null && killer != victim && isHiddenWhileInvisible(killer)) {
            message = obfuscateName(message, killer.getName());
        }

        event.deathMessage(message);
    }

    /**
     * Whether an entity's name should be hidden in death messages right now: players are hidden
     * while under the invisibility potion (unless they hold the bypass permission); any other
     * living entity is hidden while its invisible flag is set.
     */
    private boolean isHiddenWhileInvisible(LivingEntity entity) {
        if (entity instanceof Player player) {
            if (player.hasPermission(OBFUSCATE_BYPASS_PERMISSION)) return false;
            return player.hasPotionEffect(PotionEffectType.INVISIBILITY);
        }
        return entity.isInvisible();
    }

    /** Returns a copy of the message with every literal occurrence of {@code name} replaced. */
    private Component obfuscateName(final Component message,
                                    final String name) {
        if (name == null || name.isEmpty()) {
            return message;
        }
        // Build the replacement from the configurable format: %name% is substituted, '&' colour
        // codes are translated, and a colour is forced when the format supplies none (obfuscated
        // text with no colour renders blank on some clients). Strip any click/hover events.
        final String formatted = configManager.getObfuscateInvisibleNamesFormat().replace("%name%", name);
        final Component replacement = LegacyComponentSerializer.legacyAmpersand().deserialize(formatted)
            .colorIfAbsent(NamedTextColor.WHITE)
            .clickEvent(null)
            .hoverEvent(null);

        final TextReplacementConfig config = TextReplacementConfig.builder()
            .matchLiteral(name)
            .replacement(replacement)
            .build();

        return message.replaceText(config);
    }
}
