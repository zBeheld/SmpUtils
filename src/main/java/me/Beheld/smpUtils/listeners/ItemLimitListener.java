package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.CombatManager;
import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import me.Beheld.smpUtils.customgear.CustomGear;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.BlockState;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Enforces the per-material caps configured via Misc → Item Limits. A limit of 0 bans the item
 * outright; any positive value is the most of that material a player may hold at once.
 * <p>
 * Counting walks the storage slots, armor, off-hand and the contents of bundles and shulker boxes
 * so the cap can't be sidestepped by stashing items inside containers. Ported from the
 * pumpkinsItemLimiter reference plugin and adapted to {@link ConfigManager}.
 */
public class ItemLimitListener implements Listener {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final CombatManager combatManager;
    private final BypassManager bypass;
    private BukkitTask periodicCheckTask;

    // Per-player anti-spam timestamps so the "blocked" chat messages don't flood (60s window).
    private final Map<UUID, Long> blockedCooldowns = new HashMap<>();

    // The blocked sound plays far more often than the chat message, so it has its own short
    // throttle that just smooths out bursts (e.g. walking over a pile of banned items).
    private final Map<UUID, Long> soundCooldowns = new HashMap<>();
    private static final long SOUND_THROTTLE_MS = 300L;

    public ItemLimitListener(JavaPlugin plugin, ConfigManager configManager, CombatManager combatManager,
                             BypassManager bypass) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.combatManager = combatManager;
        this.bypass = bypass;
        startPeriodicCheck();
    }

    /**
     * Whether this material's limit is currently enforced against this player. Items flagged
     * combat-only (per item, in the GUI) only have their cap bite while the player is combat-tagged,
     * so they can be stockpiled out of combat but not carried into a fight. Fails closed to "not in
     * combat" if the combat API is missing, so those limits simply stop applying rather than
     * applying erratically.
     */
    private boolean limitsApply(Player player, Material material) {
        // The single gate for this listener: pickup, clicks, drags, crafting, smithing, the hand
        // swap and the periodic excess sweep all ask this question first, so excusing a player here
        // excuses them from item limits everywhere.
        if (bypass.has(player, BypassType.ITEM_LIMITS)) return false;
        if (!configManager.isItemLimitCombatOnly(material)) return true;
        return combatManager != null && combatManager.isInCombat(player);
    }

    private void startPeriodicCheck() {
        periodicCheckTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!plugin.isEnabled()) {
                    cancel();
                    return;
                }
                for (Player player : plugin.getServer().getOnlinePlayers()) {
                    if (player != null && player.isOnline()) {
                        checkAndDropAllExcess(player);
                    }
                }
            }
        }.runTaskTimer(plugin, 100L, 100L);
    }

    public void stopPeriodicCheck() {
        if (periodicCheckTask != null) {
            periodicCheckTask.cancel();
            periodicCheckTask = null;
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Crafting / smithing — block creating a banned or capped item
    // ═══════════════════════════════════════════════════════

    @EventHandler
    public void onCrafterCraft(CrafterCraftEvent event) {
        if (event.getRecipe() == null) return;
        // An auto-crafter has no owning player, so a combat-only cap can't be evaluated here.
        if (configManager.isItemLimitCombatOnly(event.getRecipe().getResult().getType())) return;
        if (configManager.isItemLimited(event.getRecipe().getResult().getType())) {
            // Auto-crafters have no owning player to count against, so just block limited results.
            if (getLimit(event.getRecipe().getResult().getType()) == 0) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        if (event.getRecipe() == null) return;
        if (shouldBlockCreation(event.getView().getPlayer(), event.getRecipe().getResult())) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler
    public void onPrepareSmithing(PrepareSmithingEvent event) {
        if (shouldBlockCreation(event.getView().getPlayer(), event.getResult())) {
            event.setResult(null);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Pickup
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity instanceof Player player)) return;

        ItemStack stack = event.getItem().getItemStack();
        Material material = stack.getType();
        if (!configManager.isItemLimited(material)) return;
        if (!limitsApply(player, material)) return;

        int limit = getLimit(material);
        if (limit == 0) {
            event.setCancelled(true);
            sendBlockedMessage(player, material, limit);
            return;
        }

        int current = countItemInInventory(player, material);
        if (current >= limit) {
            event.setCancelled(true);
            sendBlockedMessage(player, material, limit);
            return;
        }

        if (current + stack.getAmount() > limit) {
            // Take only as much as fits under the cap; leave the remainder on the ground.
            int canAdd = limit - current;
            event.setCancelled(true);
            ItemStack toAdd = stack.clone();
            toAdd.setAmount(canAdd);
            Map<Integer, ItemStack> leftovers = player.getInventory().addItem(toAdd);
            int leftoverAmount = leftovers.values().stream().mapToInt(ItemStack::getAmount).sum();
            int actuallyAdded = canAdd - leftoverAmount;
            if (actuallyAdded <= 0) {
                sendBlockedMessage(player, material, limit);
                return;
            }
            int remaining = stack.getAmount() - actuallyAdded;
            if (remaining <= 0) {
                event.getItem().remove();
            } else {
                ItemStack newStack = stack.clone();
                newStack.setAmount(remaining);
                event.getItem().setItemStack(newStack);
            }
            player.updateInventory();
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Off-hand swap
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHandSwap(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        Material offHand = event.getOffHandItem() != null ? event.getOffHandItem().getType() : Material.AIR;
        Material mainHand = event.getMainHandItem() != null ? event.getMainHandItem().getType() : Material.AIR;

        // Swapping a banned item into the off-hand would let it ride along; block the swap.
        if (offHand != Material.AIR && configManager.isItemLimited(offHand)
                && limitsApply(player, offHand) && getLimit(offHand) == 0) {
            event.setCancelled(true);
            sendBlockedMessage(player, offHand, 0);
        } else if (mainHand != Material.AIR && configManager.isItemLimited(mainHand)
                && limitsApply(player, mainHand) && getLimit(mainHand) == 0) {
            event.setCancelled(true);
            sendBlockedMessage(player, mainHand, 0);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Inventory click — moving items into the player's inventory
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getInventory().getType() == InventoryType.CREATIVE) return;
        if (isPluginMenu(event.getView().getTopInventory())) return;

        Inventory clicked = event.getClickedInventory();
        if (clicked == null) return;
        Inventory playerInv = player.getInventory();
        InventoryAction action = event.getAction();
        int slot = event.getSlot();

        ItemStack moving = null;
        boolean fromContainer = clicked != playerInv;
        boolean isOffhandSlot = clicked == playerInv && slot == 40;

        switch (action) {
            case PLACE_ALL, PLACE_ONE, PLACE_SOME, SWAP_WITH_CURSOR, COLLECT_TO_CURSOR -> {
                moving = event.getCursor();
                fromContainer = false;
            }
            case MOVE_TO_OTHER_INVENTORY -> moving = event.getCurrentItem();
            default -> {
                return;
            }
        }

        if (moving == null || moving.getType() == Material.AIR) return;
        Material material = moving.getType();
        if (!configManager.isItemLimited(material)) return;
        if (!limitsApply(player, material)) return;

        int limit = getLimit(material);
        boolean addingToPlayer = isOffhandSlot
                || (action == InventoryAction.MOVE_TO_OTHER_INVENTORY ? clicked != playerInv : clicked == playerInv);
        if (!addingToPlayer) return;

        if (limit == 0) {
            event.setCancelled(true);
            player.updateInventory();
            sendBlockedMessage(player, material, limit);
            return;
        }

        int current = countItemInInventory(player, material);
        if (current >= limit) {
            event.setCancelled(true);
            player.updateInventory();
            if (!fromContainer) dropCursorSafe(player);
            sendBlockedMessage(player, material, limit);
        } else if (current + moving.getAmount() > limit) {
            // Take the portion that fits and drop the rest, mirroring the pickup behaviour.
            event.setCancelled(true);
            player.updateInventory();
            int canAdd = limit - current;
            if (fromContainer) {
                handlePartialTransferFromContainer(player, event, canAdd);
            } else {
                handlePartialTransferFromCursor(player, moving, material, canAdd);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (isPluginMenu(event.getView().getTopInventory())) return;
        ItemStack dragged = event.getOldCursor();
        if (dragged == null || dragged.getType() == Material.AIR) return;

        Material material = dragged.getType();
        if (!configManager.isItemLimited(material)) return;
        if (!limitsApply(player, material)) return;

        int limit = getLimit(material);
        if (limit == 0) {
            event.setCancelled(true);
            sendBlockedMessage(player, material, limit);
            return;
        }

        Inventory playerInv = player.getInventory();
        boolean draggingToPlayerInv = false;
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < playerInv.getSize() || rawSlot == 40) {
                draggingToPlayerInv = true;
                break;
            }
        }
        if (!draggingToPlayerInv) return;

        int current = countItemInInventory(player, material);
        int totalDragAmount = 0;
        for (ItemStack stack : event.getNewItems().values()) {
            if (stack != null && stack.getType() == material) {
                totalDragAmount += stack.getAmount();
            }
        }

        if (current >= limit || current + totalDragAmount > limit) {
            event.setCancelled(true);
            sendBlockedMessage(player, material, limit);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onShiftClick(InventoryClickEvent event) {
        if (event.getClick() != ClickType.SHIFT_LEFT && event.getClick() != ClickType.SHIFT_RIGHT) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (isPluginMenu(event.getView().getTopInventory())) return;

        ItemStack clickedItem = event.getCurrentItem();
        if (clickedItem == null || clickedItem.getType() == Material.AIR) return;
        Material material = clickedItem.getType();
        if (!configManager.isItemLimited(material)) return;
        if (!limitsApply(player, material)) return;

        Inventory clickedInv = event.getClickedInventory();
        Inventory playerInv = player.getInventory();
        if (clickedInv == playerInv) return; // shift-clicking within the player inventory only moves it out

        int limit = getLimit(material);
        if (limit == 0) {
            event.setCancelled(true);
            sendBlockedMessage(player, material, limit);
            return;
        }

        int current = countItemInInventory(player, material);
        if (current >= limit) {
            event.setCancelled(true);
            sendBlockedMessage(player, material, limit);
        } else if (current + clickedItem.getAmount() > limit) {
            // Cancel the vanilla transfer and re-add only the portion that fits, next tick.
            event.setCancelled(true);
            int canTransfer = limit - current;
            new BukkitRunnable() {
                @Override
                public void run() {
                    if (!player.isOnline()) return;
                    clickedItem.setAmount(clickedItem.getAmount() - canTransfer);
                    ItemStack toAdd = clickedItem.clone();
                    toAdd.setAmount(canTransfer);
                    playerInv.addItem(toAdd);
                    player.updateInventory();
                }
            }.runTask(plugin);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Catch-all sweeps — close, drop, join, periodic
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        ItemStack cursor = player.getItemOnCursor();
        if (cursor != null && cursor.getType() != Material.AIR && configManager.isItemLimited(cursor.getType())
                && limitsApply(player, cursor.getType())) {
            Material material = cursor.getType();
            int limit = getLimit(material);
            int current = countItemInInventory(player, material);
            if (limit == 0 || current >= limit) {
                dropCursorSafe(player);
                sendBlockedMessage(player, material, limit);
            }
        }
        new BukkitRunnable() {
            @Override
            public void run() {
                if (player.isOnline()) checkAndDropAllExcess(player);
            }
        }.runTask(plugin);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        ItemStack cursor = player.getItemOnCursor();
        if (cursor == null || cursor.getType() == Material.AIR) return;
        Material material = cursor.getType();
        if (!configManager.isItemLimited(material)) return;
        if (!limitsApply(player, material)) return;

        int limit = getLimit(material);
        int current = countItemInInventory(player, material);
        if (limit == 0 || current >= limit) {
            event.setCancelled(true);
            dropCursorSafe(player);
            sendBlockedMessage(player, material, limit);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        new BukkitRunnable() {
            @Override
            public void run() {
                if (player.isOnline()) checkAndDropAllExcess(player);
            }
        }.runTaskLater(plugin, 20L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        blockedCooldowns.remove(event.getPlayer().getUniqueId());
        soundCooldowns.remove(event.getPlayer().getUniqueId());
    }

    // ═══════════════════════════════════════════════════════
    //  Partial-transfer helpers
    // ═══════════════════════════════════════════════════════

    private void handlePartialTransferFromContainer(Player player, InventoryClickEvent event, int canAdd) {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline()) return;
                ItemStack source = event.getCurrentItem();
                if (source == null) return;
                source.setAmount(source.getAmount() - canAdd);
                ItemStack toAdd = source.clone();
                toAdd.setAmount(canAdd);
                player.getInventory().addItem(toAdd);
                player.updateInventory();
            }
        }.runTask(plugin);
    }

    private void handlePartialTransferFromCursor(Player player, ItemStack cursor, Material material, int canAdd) {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline()) return;
                ItemStack toAdd = cursor.clone();
                toAdd.setAmount(canAdd);
                player.getInventory().addItem(toAdd);
                ItemStack toDrop = cursor.clone();
                toDrop.setAmount(cursor.getAmount() - canAdd);
                player.getWorld().dropItemNaturally(player.getLocation(), toDrop);
                player.setItemOnCursor(null);
                player.updateInventory();
            }
        }.runTask(plugin);
    }

    private void dropCursorSafe(Player player) {
        ItemStack cursor = player.getItemOnCursor();
        if (cursor == null || cursor.getType() == Material.AIR) return;
        ItemStack drop = cursor.clone();
        player.setItemOnCursor(null);
        new BukkitRunnable() {
            @Override
            public void run() {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }.runTask(plugin);
    }

    private void checkAndDropAllExcess(Player player) {
        int totalDropped = 0;
        for (Material material : configManager.getItemLimits().keySet()) {
            if (!limitsApply(player, material)) continue;
            totalDropped += dropExcess(player, material);
        }
        if (totalDropped > 0) {
            player.sendMessage(Component.text("Dropped " + totalDropped + " item(s) over their limit.", NamedTextColor.RED));
            player.updateInventory();
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Counting (storage + armor + off-hand + bundles + shulkers)
    // ═══════════════════════════════════════════════════════

    private int countItemInInventory(Player player, Material material) {
        int count = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            count += countItemInStack(item, material);
        }
        for (ItemStack item : player.getInventory().getArmorContents()) {
            count += countItemInStack(item, material);
        }
        count += countItemInStack(player.getInventory().getItemInOffHand(), material);
        return count;
    }

    private int countItemInStack(ItemStack item, Material material) {
        if (item == null || item.getType() == Material.AIR) return 0;
        // Custom "Leviathan" gear never counts toward (or is dropped by) item limits.
        if (CustomGear.isProtected(plugin, item)) return 0;
        int count = 0;
        if (item.getType() == material) {
            count += item.getAmount();
        }
        if (item.getType() == Material.BUNDLE && item.getItemMeta() instanceof BundleMeta bundleMeta && bundleMeta.hasItems()) {
            for (ItemStack bundled : bundleMeta.getItems()) {
                count += countItemInStack(bundled, material);
            }
        }
        if (isShulkerBox(item.getType()) && item.getItemMeta() instanceof BlockStateMeta blockMeta) {
            BlockState state = blockMeta.getBlockState();
            if (state instanceof ShulkerBox shulkerBox) {
                for (ItemStack contained : shulkerBox.getInventory().getContents()) {
                    count += countItemInStack(contained, material);
                }
            }
        }
        return count;
    }

    private boolean isShulkerBox(Material material) {
        return material == Material.SHULKER_BOX || material.name().endsWith("_SHULKER_BOX");
    }

    /**
     * Drops everything above the configured limit for a material out of the player's main slots,
     * armor and off-hand. Returns how many items were dropped.
     */
    private int dropExcess(Player player, Material material) {
        Integer limit = configManager.getItemLimit(material);
        if (limit == null) return 0;
        int currentCount = countItemInInventory(player, material);
        if (currentCount <= limit) return 0;

        int toDrop = currentCount - limit;
        int dropped = 0;

        // Note: items stashed inside bundles/shulkers are counted toward the cap but are not
        // forcibly dropped here — only loose copies in the main slots, armor and off-hand are.
        for (int i = 0; i < 36 && dropped < toDrop; i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item == null || item.getType() != material || CustomGear.isProtected(plugin, item)) continue;
            int amount = item.getAmount();
            int canDrop = Math.min(amount, toDrop - dropped);
            if (canDrop >= amount) {
                player.getInventory().setItem(i, null);
                player.getWorld().dropItemNaturally(player.getLocation(), item);
            } else {
                ItemStack dropStack = item.clone();
                dropStack.setAmount(canDrop);
                item.setAmount(amount - canDrop);
                player.getWorld().dropItemNaturally(player.getLocation(), dropStack);
            }
            dropped += canDrop;
        }

        if (dropped < toDrop) {
            ItemStack[] armor = player.getInventory().getArmorContents();
            for (int i = 0; i < armor.length && dropped < toDrop; i++) {
                if (armor[i] == null || armor[i].getType() != material || CustomGear.isProtected(plugin, armor[i])) continue;
                int amount = armor[i].getAmount();
                int canDrop = Math.min(amount, toDrop - dropped);
                if (canDrop >= amount) {
                    player.getWorld().dropItemNaturally(player.getLocation(), armor[i]);
                    armor[i] = null;
                } else {
                    ItemStack dropStack = armor[i].clone();
                    dropStack.setAmount(canDrop);
                    armor[i].setAmount(amount - canDrop);
                    player.getWorld().dropItemNaturally(player.getLocation(), dropStack);
                }
                dropped += canDrop;
            }
            player.getInventory().setArmorContents(armor);
        }

        if (dropped < toDrop) {
            ItemStack offHand = player.getInventory().getItemInOffHand();
            if (offHand.getType() == material && !CustomGear.isProtected(plugin, offHand)) {
                int amount = offHand.getAmount();
                int canDrop = Math.min(amount, toDrop - dropped);
                if (canDrop >= amount) {
                    player.getWorld().dropItemNaturally(player.getLocation(), offHand);
                    player.getInventory().setItemInOffHand(null);
                } else {
                    ItemStack dropStack = offHand.clone();
                    dropStack.setAmount(canDrop);
                    offHand.setAmount(amount - canDrop);
                    player.getWorld().dropItemNaturally(player.getLocation(), dropStack);
                }
                dropped += canDrop;
            }
        }

        return dropped;
    }

    // ═══════════════════════════════════════════════════════
    //  Helpers
    // ═══════════════════════════════════════════════════════

    /**
     * True when the open top inventory is one of this plugin's chest-based menus. Those are created
     * with a null {@link org.bukkit.inventory.InventoryHolder}, whereas real containers and the
     * player's own crafting view always have a holder — so we skip enforcement to avoid acting on
     * menu icons.
     */
    private boolean isPluginMenu(Inventory top) {
        return top != null && top.getType() == InventoryType.CHEST && top.getHolder() == null;
    }

    /** Convenience for limited materials — assumes {@code isItemLimited} was already checked. */
    private int getLimit(Material material) {
        Integer limit = configManager.getItemLimit(material);
        return limit == null ? Integer.MAX_VALUE : limit;
    }

    private boolean shouldBlockCreation(HumanEntity human, ItemStack result) {
        if (result == null || result.getType() == Material.AIR) return false;
        if (!(human instanceof Player player)) return false;
        Material material = result.getType();
        if (!configManager.isItemLimited(material)) return false;
        if (!limitsApply(player, material)) return false;
        int limit = getLimit(material);
        return limit == 0 || countItemInInventory(player, material) >= limit;
    }

    private void sendBlockedMessage(Player player, Material material, int limit) {
        // Audible feedback fires on (almost) every blocked attempt; the chat line is rarer.
        playBlockedSound(player);

        long now = System.currentTimeMillis();
        long last = blockedCooldowns.getOrDefault(player.getUniqueId(), 0L);
        if (now - last < 60000L) return; // throttle to once a minute per player
        blockedCooldowns.put(player.getUniqueId(), now);

        if (limit == 0) {
            player.sendMessage(Component.text(format(material) + " is banned!", NamedTextColor.RED));
        } else {
            player.sendMessage(Component.text("You can only hold " + limit + " " + format(material) + ".", NamedTextColor.RED));
        }
    }

    /** Plays a short "denied" sound, lightly throttled so rapid blocks don't machine-gun. */
    private void playBlockedSound(Player player) {
        long now = System.currentTimeMillis();
        long last = soundCooldowns.getOrDefault(player.getUniqueId(), 0L);
        if (now - last < SOUND_THROTTLE_MS) return;
        soundCooldowns.put(player.getUniqueId(), now);
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
    }

    private String format(Material material) {
        String[] parts = material.name().toLowerCase().split("_");
        StringBuilder out = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            out.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1)).append(' ');
        }
        return out.toString().trim();
    }
}
