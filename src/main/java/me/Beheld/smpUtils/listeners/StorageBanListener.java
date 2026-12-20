package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;

import java.util.EnumSet;

/**
 * Blocks configured items from being stored in any storage block (chests, barrels, shulker boxes,
 * hoppers, droppers, dispensers, ender chests, crafters), item frames, and chiseled bookshelves.
 * A shulker box or bundle that <em>contains</em> a banned item (recursively) is itself blocked, so
 * players can't smuggle a banned item into storage by tucking it inside a container item.
 */
public class StorageBanListener implements Listener {

    private static final EnumSet<InventoryType> STORAGE_TYPES = EnumSet.of(
            InventoryType.CHEST, InventoryType.BARREL, InventoryType.SHULKER_BOX,
            InventoryType.HOPPER, InventoryType.DISPENSER, InventoryType.DROPPER,
            InventoryType.ENDER_CHEST, InventoryType.CRAFTER,
            InventoryType.SHELF, InventoryType.CHISELED_BOOKSHELF);

    private final ConfigManager configManager;
    private final BypassManager bypass;

    public StorageBanListener(ConfigManager configManager, BypassManager bypass) {
        this.configManager = configManager;
        this.bypass = bypass;
    }

    /**
     * Whether this player may stash banned items anyway.
     *
     * <p>Note that {@code onHopperMove} is deliberately not gated: a hopper has no owner to check,
     * so an excused player still cannot pipe a banned item into a container automatically.</p>
     */
    private boolean bypasses(HumanEntity human) {
        return bypass.has(human, BypassType.STORAGE);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!configManager.hasStorageBans()) return;
        if (bypasses(event.getWhoClicked())) return;
        Inventory top = event.getView().getTopInventory();
        if (!isStorageInventory(top)) return;

        // Shift-clicking an item from the player's inventory into the open storage.
        if (event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            if (event.getClickedInventory() != top && isBanned(event.getCurrentItem())) {
                deny(event, event.getWhoClicked());
            }
            return;
        }

        // Direct placement into a storage slot (cursor drop, or hotbar number-key swap).
        if (event.getClickedInventory() == top) {
            ItemStack moving = event.getCursor();
            if (event.getClick() == ClickType.NUMBER_KEY && event.getHotbarButton() >= 0) {
                moving = event.getView().getBottomInventory().getItem(event.getHotbarButton());
            }
            if (isBanned(moving)) {
                deny(event, event.getWhoClicked());
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!configManager.hasStorageBans()) return;
        if (bypasses(event.getWhoClicked())) return;
        Inventory top = event.getView().getTopInventory();
        if (!isStorageInventory(top)) return;
        if (!isBanned(event.getOldCursor())) return;

        int topSize = top.getSize();
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < topSize) {
                event.setCancelled(true);
                if (event.getWhoClicked() instanceof Player player) notify(player);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHopperMove(InventoryMoveItemEvent event) {
        if (!configManager.hasStorageBans()) return;
        if (isStorageInventory(event.getDestination()) && isBanned(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemFrame(PlayerInteractEntityEvent event) {
        if (!configManager.hasStorageBans()) return;
        if (bypasses(event.getPlayer())) return;
        if (!(event.getRightClicked() instanceof ItemFrame frame)) return;
        if (!frame.getItem().getType().isAir()) return; // frame already filled
        ItemStack hand = event.getPlayer().getInventory().getItem(event.getHand());
        if (isBanned(hand)) {
            event.setCancelled(true);
            notify(event.getPlayer());
        }
    }

    // Shelves (the 1.21.9 wooden shelves, e.g. OAK_SHELF) and chiseled bookshelves store items via
    // direct right-click interaction, not a GUI — so they're handled here rather than via inventory
    // events. NB: do NOT use ignoreCancelled. For RIGHT_CLICK_BLOCK the server commonly fires this
    // event with useItemInHand already DENY (so isCancelled() is true) while useInteractedBlock
    // stays ALLOW — and it's the *block* interaction that stores the item. So we must always run
    // and explicitly deny the block interaction.
    @EventHandler(priority = EventPriority.HIGH)
    public void onShelfPlace(PlayerInteractEvent event) {
        if (!configManager.hasStorageBans()) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (bypasses(event.getPlayer())) return;
        Block block = event.getClickedBlock();
        if (block == null || !isStorageInteractBlock(block.getType())) return;

        EquipmentSlot hand = event.getHand();
        ItemStack item = (hand != null) ? event.getPlayer().getInventory().getItem(hand) : event.getItem();
        if (isBanned(item)) {
            event.setUseInteractedBlock(Event.Result.DENY);
            event.setUseItemInHand(Event.Result.DENY);
            notify(event.getPlayer());
        }
    }

    /** Blocks that store items through right-click interaction rather than a container GUI. */
    private boolean isStorageInteractBlock(Material type) {
        return type == Material.CHISELED_BOOKSHELF || type.name().endsWith("_SHELF");
    }

    private boolean isStorageInventory(Inventory inventory) {
        return inventory != null && STORAGE_TYPES.contains(inventory.getType());
    }

    /**
     * Whether the item is banned from storage — either directly, or because it's a shulker box or
     * bundle that contains (at any depth) a banned item.
     */
    private boolean isBanned(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        if (configManager.isStorageBanned(item.getType())) return true;
        if (!item.hasItemMeta()) return false;

        if (item.getItemMeta() instanceof BlockStateMeta blockState
                && blockState.hasBlockState()
                && blockState.getBlockState() instanceof ShulkerBox box) {
            for (ItemStack content : box.getInventory().getContents()) {
                if (isBanned(content)) return true;
            }
        }
        if (item.getItemMeta() instanceof BundleMeta bundle) {
            for (ItemStack content : bundle.getItems()) {
                if (isBanned(content)) return true;
            }
        }
        return false;
    }

    private void deny(InventoryClickEvent event, org.bukkit.entity.HumanEntity who) {
        event.setCancelled(true);
        if (who instanceof Player player) notify(player);
    }

    private void notify(Player player) {
        player.sendMessage(Component.text("That item can't be stored.", NamedTextColor.RED));
    }
}
