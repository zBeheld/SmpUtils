package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import me.Beheld.smpUtils.customgear.CustomGear;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Granular netherite ban system. Built on the Unbreakablerules BanNetherite class with the
 * required fixes (armour slots cleared, separate removal/notify methods, no server-wide
 * broadcast, cursor check, unknown-material warning). Behaviour per gear category (tools/armor/
 * weapons) is driven live by the netherite-bans config; raw netherite materials listed in
 * banned-items but not in a category get a full ban.
 */
public class BanNetheriteListener implements Listener {

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final BypassManager bypass;

    private final Map<Material, String> categoryByMaterial = new EnumMap<>(Material.class);
    private final Set<Material> rawBanned = new HashSet<>();
    // Throttle "you can't use/equip" messages so cancelled attacks/mining don't spam chat
    private final Map<UUID, Long> lastBlockMessage = new HashMap<>();

    public BanNetheriteListener(JavaPlugin plugin, ConfigManager config, BypassManager bypass) {
        this.plugin = plugin;
        this.config = config;
        this.bypass = bypass;
        buildCategories();
        reload();
        startScan();
    }

    private void buildCategories() {
        addCategory("tools", "NETHERITE_PICKAXE", "NETHERITE_AXE", "NETHERITE_SHOVEL", "NETHERITE_HOE");
        addCategory("armor", "NETHERITE_HELMET", "NETHERITE_CHESTPLATE", "NETHERITE_LEGGINGS", "NETHERITE_BOOTS");
        addCategory("weapons", "NETHERITE_SWORD");
        addCategory("ingot", "NETHERITE_INGOT");
        addCategory("scrap", "NETHERITE_SCRAP");
        addCategory("template", "NETHERITE_UPGRADE_SMITHING_TEMPLATE");
    }

    private void addCategory(String category, String... names) {
        for (String name : names) {
            Material material = Material.getMaterial(name);
            if (material != null) categoryByMaterial.put(material, category);
        }
    }

    /** Resolves the banned-items list into the raw (non-categorised) full-ban set. */
    public void reload() {
        rawBanned.clear();
        for (String name : config.getBannedItems()) {
            if (name == null) continue;
            Material material = Material.getMaterial(name.toUpperCase(Locale.ROOT));
            if (material == null) {
                plugin.getLogger().warning("Unknown material in banned-items: " + name);
                continue;
            }
            if (!categoryByMaterial.containsKey(material)) {
                rawBanned.add(material); // raw netherite (ingot/scrap/block/template) → full ban
            }
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Ban-state helpers (read live from config)
    // ═══════════════════════════════════════════════════════

    private boolean blockCrafting(Material m) {
        if (rawBanned.contains(m)) return true;
        String cat = categoryByMaterial.get(m);
        return cat != null && (config.isNetheriteBan(cat, "ban-all") || config.isNetheriteBan(cat, "ban-crafting"));
    }

    private boolean blockPickup(Material m) {
        if (rawBanned.contains(m)) return true;
        String cat = categoryByMaterial.get(m);
        return cat != null && (config.isNetheriteBan(cat, "ban-all") || config.isNetheriteBan(cat, "ban-pickup"));
    }

    private boolean blockEquipping(Material m) {
        if (rawBanned.contains(m)) return false; // raw materials aren't equipped; full ban removes them
        String cat = categoryByMaterial.get(m);
        return cat != null && (config.isNetheriteBan(cat, "ban-all") || config.isNetheriteBan(cat, "ban-equipping"));
    }

    private boolean removeFromInventory(Material m) {
        if (rawBanned.contains(m)) return true;
        String cat = categoryByMaterial.get(m);
        return cat != null && config.isNetheriteBan(cat, "ban-all");
    }

    /** The custom "Leviathan" gear set bypasses every netherite restriction (given via /customgear). */
    /** Whether this player is excused from the netherite bans entirely. */
    private boolean bypasses(Player player) {
        return bypass.has(player, BypassType.NETHERITE);
    }

    private boolean isExempt(ItemStack stack) {
        return CustomGear.isProtected(plugin, stack);
    }

    // ═══════════════════════════════════════════════════════
    //  Crafting
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void preventCraftingOfBannedItems(PrepareItemCraftEvent event) {
        ItemStack result = event.getRecipe() != null ? event.getRecipe().getResult() : null;
        if (event.getView().getPlayer() instanceof Player crafter && bypasses(crafter)) return;
        if (result != null && blockCrafting(result.getType())) {
            event.getInventory().setResult(null);
            if (event.getView().getPlayer() instanceof Player player) {
                player.sendMessage(Component.text("Crafting " + result.getType() + " is banned.", NamedTextColor.RED));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void preventSmithingOfBannedItems(PrepareSmithingEvent event) {
        ItemStack result = event.getResult();
        if (event.getView().getPlayer() instanceof Player smith && bypasses(smith)) return;
        if (result != null && blockCrafting(result.getType())) {
            event.setResult(null);
            if (event.getView().getPlayer() instanceof Player player) {
                player.sendMessage(Component.text("Smithing " + result.getType() + " is banned.", NamedTextColor.RED));
            }
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Pickup
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void preventPickingUpBannedItems(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player picker)) return;
        if (bypasses(picker)) return;
        ItemStack stack = event.getItem().getItemStack();
        if (isExempt(stack)) return;
        if (blockPickup(stack.getType())) {
            event.setCancelled(true);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Inventory click - checks current AND cursor item
    // ═══════════════════════════════════════════════════════

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void handleBannedItemsInInventory(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (bypasses(player)) return;
        ItemStack current = event.getCurrentItem();
        ItemStack cursor = event.getCursor();
        if ((current != null && !isExempt(current) && removeFromInventory(current.getType()))
                || (cursor != null && !isExempt(cursor) && removeFromInventory(cursor.getType()))) {
            event.setCancelled(true);
            player.sendMessage(Component.text("That netherite item is banned.", NamedTextColor.RED));
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Join + periodic enforcement
    // ═══════════════════════════════════════════════════════

    @EventHandler
    public void removeBannedItemsOnJoin(PlayerJoinEvent event) {
        enforce(event.getPlayer());
    }

    private void startScan() {
        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    enforce(player);
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    /**
     * Full-ban removal across the main inventory, offhand and armour slots. Equip-banned armour
     * is unequipped into general storage (this is reliable - the armour slot is not refilled).
     * Held tools/weapons are NOT relocated here (clearing a held hotbar slot and re-adding just
     * puts the item straight back); their use is blocked via the action events below instead.
     */
    private void enforce(Player player) {
        // Excused players keep their banned netherite: without this the 1-second sweep would strip
        // it straight back out of their inventory whatever the action events allowed.
        if (bypasses(player)) return;
        PlayerInventory inv = player.getInventory();

        // Main storage (includes hotbar) - full ban removal
        ItemStack[] storage = inv.getStorageContents();
        boolean storageChanged = false;
        for (int i = 0; i < storage.length; i++) {
            ItemStack item = storage[i];
            if (item == null || isExempt(item)) continue;
            if (removeFromInventory(item.getType())) {
                notifyRemoval(item, player);
                storage[i] = null;
                storageChanged = true;
            }
        }
        if (storageChanged) inv.setStorageContents(storage);

        // Offhand - full ban removal
        ItemStack off = inv.getItemInOffHand();
        if (off != null && !isExempt(off) && removeFromInventory(off.getType())) {
            notifyRemoval(off, player);
            inv.setItemInOffHand(null);
        }

        // Armour slots - full ban removal, or unequip when equipping is banned
        ItemStack[] armor = inv.getArmorContents();
        boolean armorChanged = false;
        for (int i = 0; i < armor.length; i++) {
            ItemStack piece = armor[i];
            if (piece == null || isExempt(piece)) continue;
            if (removeFromInventory(piece.getType())) {
                notifyRemoval(piece, player);
                armor[i] = null;
                armorChanged = true;
            } else if (blockEquipping(piece.getType())) {
                armor[i] = null;
                armorChanged = true;
                giveOrDrop(player, piece);
                notifyBlocked(player, "You can't wear that netherite item.");
            }
        }
        if (armorChanged) inv.setArmorContents(armor);
    }

    // ═══════════════════════════════════════════════════════
    //  Block usage / equipping via the relevant action events
    // ═══════════════════════════════════════════════════════

    // Not ignoreCancelled: right-clicking air arrives pre-cancelled, which would let a player
    // equip banned armour by clicking at the sky.
    @EventHandler(priority = EventPriority.HIGH)
    public void onUseInteract(PlayerInteractEvent event) {
        if (event.useItemInHand() == org.bukkit.event.Event.Result.DENY) return;
        ItemStack item = event.getItem();
        if (bypasses(event.getPlayer())) return;
        if (item != null && !isExempt(item) && blockEquipping(item.getType())) {
            event.setCancelled(true);
            notifyBlocked(event.getPlayer(), useOrEquipMessage(item.getType()));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (bypasses(player)) return;
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!isExempt(hand) && blockEquipping(hand.getType())) {
            event.setCancelled(true);
            notifyBlocked(player, useOrEquipMessage(hand.getType()));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (bypasses(event.getPlayer())) return;
        ItemStack hand = event.getPlayer().getInventory().getItemInMainHand();
        if (!isExempt(hand) && blockEquipping(hand.getType())) {
            event.setCancelled(true);
            notifyBlocked(event.getPlayer(), useOrEquipMessage(hand.getType()));
        }
    }

    private String useOrEquipMessage(Material material) {
        return "armor".equals(categoryByMaterial.get(material))
                ? "You can't equip that netherite item."
                : "You can't use that netherite item.";
    }

    private void giveOrDrop(Player player, ItemStack item) {
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
        for (ItemStack drop : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }
    }

    // ── Removal and notification are separate; no double-removal ──

    private void notifyRemoval(ItemStack item, Player player) {
        Component message = Component.text(
                "Removed banned item " + item.getType() + " from " + player.getName(), NamedTextColor.RED);
        player.sendMessage(message);
        Bukkit.getConsoleSender().sendMessage(message);
    }

    /** Sends a "blocked" message at most once every 3 seconds per player to avoid chat spam. */
    private void notifyBlocked(Player player, String message) {
        long now = System.currentTimeMillis();
        Long last = lastBlockMessage.get(player.getUniqueId());
        if (last != null && now - last < 3000L) return;
        lastBlockMessage.put(player.getUniqueId(), now);
        player.sendMessage(Component.text(message, NamedTextColor.RED));
    }
}
