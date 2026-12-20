package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.CombatManager;
import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * When restocking is disabled ({@code combat.restocking-enabled: false}), stops combat-tagged
 * players from opening storage containers so they can't refill their inventory mid-fight. Blocks
 * both the container GUI ({@link InventoryOpenEvent}) and the block right-click that opens it
 * ({@link PlayerInteractEvent}). Only item storage is blocked — the player's own inventory,
 * crafting tables, anvils and other utility blocks are left alone.
 *
 * <p>This is independent of {@link StorageBanListener}: an outright storage ban there still wins.
 */
public class CombatRestockListener implements Listener {

    /** Storage inventory GUIs blocked while combat-tagged (covers minecart chests/hoppers too). */
    private static final EnumSet<InventoryType> STORAGE_TYPES = EnumSet.of(
            InventoryType.CHEST, InventoryType.BARREL, InventoryType.SHULKER_BOX,
            InventoryType.ENDER_CHEST, InventoryType.HOPPER, InventoryType.DISPENSER,
            InventoryType.DROPPER, InventoryType.CRAFTER,
            InventoryType.FURNACE, InventoryType.BLAST_FURNACE, InventoryType.SMOKER);

    /** How long between "can't open containers" messages, per player, to avoid chat spam. */
    private static final long MESSAGE_COOLDOWN_MS = 1000L;

    private final ConfigManager configManager;
    private final CombatManager combatManager;
    private final BypassManager bypass;
    private final Map<UUID, Long> lastMessage = new HashMap<>();

    public CombatRestockListener(ConfigManager configManager, CombatManager combatManager,
                                 BypassManager bypass) {
        this.configManager = configManager;
        this.combatManager = combatManager;
        this.bypass = bypass;
    }

    /** Whether an inventory is a storage GUI blocked while restocking is disabled. */
    public static boolean isBlockedInventory(Inventory inventory) {
        return inventory != null && STORAGE_TYPES.contains(inventory.getType());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (configManager.isRestockingEnabled()) return;
        if (!(event.getPlayer() instanceof Player player)) return;
        if (bypass.has(player, BypassType.RESTOCK)) return;
        if (!combatManager.isInCombat(player)) return;
        if (!isBlockedInventory(event.getInventory())) return;

        event.setCancelled(true);
        notify(player);
    }

    // Belt-and-braces: deny the right-click that would open a storage block. Also covers ender
    // chests and decorated pots cleanly. NB: do not use ignoreCancelled — for RIGHT_CLICK_BLOCK
    // the interacted-block result is what opens the container.
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (configManager.isRestockingEnabled()) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        if (bypass.has(player, BypassType.RESTOCK)) return;
        if (!combatManager.isInCombat(player)) return;
        Block block = event.getClickedBlock();
        if (block == null || !isStorageBlock(block.getType())) return;

        event.setCancelled(true);
        notify(player);
    }

    /** Container blocks that open item storage on right-click. */
    private boolean isStorageBlock(Material type) {
        if (Tag.SHULKER_BOXES.isTagged(type)) return true;
        return switch (type) {
            case CHEST, TRAPPED_CHEST, BARREL, ENDER_CHEST, HOPPER, DISPENSER, DROPPER,
                 CRAFTER, FURNACE, BLAST_FURNACE, SMOKER, DECORATED_POT -> true;
            default -> false;
        };
    }

    private void notify(Player player) {
        long now = System.currentTimeMillis();
        Long last = lastMessage.get(player.getUniqueId());
        if (last != null && now - last < MESSAGE_COOLDOWN_MS) return;
        lastMessage.put(player.getUniqueId(), now);
        player.sendMessage(Component.text("You can't open containers while in combat.", NamedTextColor.RED));
    }
}
