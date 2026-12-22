package me.Beheld.smpUtils.altar;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.CustomRecipeManager;
import me.Beheld.smpUtils.customgear.SpecialItem;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * {@code /recipes} - a read-only recipe book for every player: the plugin's special items, the
 * recipes authored in the custom recipe builder, and every altar recipe. Clicking an entry shows its
 * crafting grid, or its ingredients for an altar.
 *
 * <p>Altar <em>coordinates</em> are deliberately not shown, so the book teaches recipes without
 * revealing where altars are built.</p>
 *
 * <p>The menus are identified by their {@link InventoryHolder}, not by title, so no renamed chest can
 * impersonate them.</p>
 */
public final class RecipeBookCommand implements CommandExecutor, Listener {

    private static final int GUI_SIZE = 54;
    private static final int PER_PAGE = 45;
    private static final int SLOT_PREV = 45;
    private static final int SLOT_INFO = 49;
    private static final int SLOT_NEXT = 53;
    private static final int[] GRID_SLOTS = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final int SLOT_ARROW = 23;
    private static final int SLOT_CRAFTED = 25;
    private static final int SLOT_FORGED = 4;

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final AltarManager altar;
    private final CustomRecipeManager custom;

    public RecipeBookCommand(JavaPlugin plugin, ConfigManager config, AltarManager altar, CustomRecipeManager custom) {
        this.plugin = plugin;
        this.config = config;
        this.altar = altar;
        this.custom = custom;
    }

    /** One recipe. {@code grid} is null for altar recipes, whose order doesn't matter. */
    private record Entry(ItemStack result, ItemStack[] grid, List<ItemStack> ingredients) {
    }

    private static final class Holder implements InventoryHolder {
        private final int page;
        /** The recipes listed on this page by slot, or null on a page showing one recipe. */
        private final List<Entry> entries;
        private Inventory inventory;

        private Holder(int page, List<Entry> entries) {
            this.page = page;
            this.entries = entries;
        }

        @Override
        public Inventory getInventory() {
            return this.inventory;
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("This command can only be used by players.", NamedTextColor.RED));
            return true;
        }
        this.openList(player, 0);
        return true;
    }

    // ── Collecting recipes ──

    private List<Entry> collect() {
        List<Entry> out = new ArrayList<>();
        for (SpecialItem item : SpecialItem.values()) {
            if (item.isCraftable(this.config)) out.add(crafting(item.create(this.plugin), item.grid()));
        }

        List<Entry> authored = new ArrayList<>();
        for (String id : this.custom.ids()) {
            CustomRecipeManager.CustomRecipe recipe = this.custom.get(id);
            ItemStack[] grid = new ItemStack[9];
            for (int i = 0; i < 9; i++) {
                Material material = recipe.grid()[i];
                if (material != null && material.isItem() && !material.isAir()) grid[i] = new ItemStack(material);
            }
            Entry entry = crafting(recipe.result(), grid);
            if (!entry.ingredients().isEmpty()) authored.add(entry);
        }
        authored.sort(byName());
        out.addAll(authored);

        List<Entry> altars = new ArrayList<>();
        for (AltarManager.AltarKey key : this.altar.getAltarKeys()) {
            altars.add(new Entry(this.altar.getResultItem(key), null, this.altar.getRecipeIngredients(key)));
        }
        altars.sort(byName());
        out.addAll(altars);
        return out;
    }

    private static Comparator<Entry> byName() {
        return Comparator.comparing(e -> AltarManager.itemNameForChat(e.result()), String.CASE_INSENSITIVE_ORDER);
    }

    private static Entry crafting(ItemStack result, ItemStack[] grid) {
        List<ItemStack> totals = new ArrayList<>();
        for (ItemStack item : grid) {
            if (item == null) continue;
            ItemStack known = totals.stream().filter(item::isSimilar).findFirst().orElse(null);
            if (known == null) totals.add(item.clone());
            else known.add();
        }
        return new Entry(result, grid, totals);
    }

    // ── Menus ──

    private void openList(Player player, int page) {
        List<Entry> all = this.collect();
        int pages = Math.max(1, (all.size() + PER_PAGE - 1) / PER_PAGE);
        int shown = Math.clamp(page, 0, pages - 1);
        List<Entry> entries = all.subList(shown * PER_PAGE, Math.min(all.size(), (shown + 1) * PER_PAGE));

        Holder holder = new Holder(shown, entries);
        Inventory gui = this.create(holder);
        for (int i = 0; i < entries.size(); i++) gui.setItem(i, listIcon(entries.get(i)));
        if (all.isEmpty()) {
            gui.setItem(22, MenuItems.icon(Material.BARRIER, Component.text("No Recipes Yet", NamedTextColor.RED)));
        }
        if (shown > 0) {
            gui.setItem(SLOT_PREV, MenuItems.icon(Material.ARROW, Component.text("Previous Page", NamedTextColor.WHITE)));
        }
        if (shown < pages - 1) {
            gui.setItem(SLOT_NEXT, MenuItems.icon(Material.ARROW, Component.text("Next Page", NamedTextColor.WHITE)));
        }
        gui.setItem(SLOT_INFO, MenuItems.icon(Material.BOOK, Component.text("Recipes", NamedTextColor.WHITE),
                Component.text("Page " + (shown + 1) + " of " + pages, NamedTextColor.GRAY),
                Component.text(all.size() + " recipe" + (all.size() == 1 ? "" : "s"), NamedTextColor.GRAY)));
        player.openInventory(gui);
    }

    private void openEntry(Player player, Entry entry, int page) {
        Holder holder = new Holder(page, null);
        Inventory gui = this.create(holder);
        if (entry.grid() != null) {
            for (int i = 0; i < 9; i++) gui.setItem(GRID_SLOTS[i], entry.grid()[i]);
            gui.setItem(SLOT_ARROW, MenuItems.icon(Material.CRAFTING_TABLE,
                    Component.text("Crafting Table", NamedTextColor.YELLOW),
                    Component.text("Place the items in this shape", NamedTextColor.GRAY)));
            gui.setItem(SLOT_CRAFTED, entry.result());
        } else {
            gui.setItem(SLOT_FORGED, MenuItems.withLore(entry.result(),
                    Component.text("Forged at an altar", NamedTextColor.DARK_RED),
                    Component.text("Bring these items to it in any order", NamedTextColor.GRAY)));
            int slot = 9;
            for (ItemStack ingredient : entry.ingredients()) {
                ItemStack icon = MenuItems.withLore(ingredient,
                        Component.text("Needed: " + ingredient.getAmount(), NamedTextColor.GOLD));
                icon.setAmount(Math.clamp(ingredient.getAmount(), 1, icon.getMaxStackSize()));
                gui.setItem(slot++, icon);
            }
        }
        gui.setItem(SLOT_INFO, MenuItems.icon(Material.ARROW, Component.text("Back", NamedTextColor.WHITE)));
        player.openInventory(gui);
    }

    private Inventory create(Holder holder) {
        Inventory gui = Bukkit.createInventory(holder, GUI_SIZE,
                Component.text("Recipes", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        holder.inventory = gui;
        ItemStack filler = MenuItems.icon(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "));
        for (int slot = PER_PAGE; slot < GUI_SIZE; slot++) gui.setItem(slot, filler);
        return gui;
    }

    private static ItemStack listIcon(Entry entry) {
        List<Component> lore = new ArrayList<>();
        lore.add(entry.grid() == null
                ? Component.text("Altar Recipe", NamedTextColor.DARK_RED)
                : Component.text("Crafting Recipe", NamedTextColor.GREEN));
        if (entry.ingredients().isEmpty()) {
            lore.add(Component.text("No ingredients set yet", NamedTextColor.RED));
        }
        for (ItemStack ingredient : entry.ingredients()) {
            lore.add(Component.text("  " + ingredient.getAmount() + "x ", NamedTextColor.GOLD)
                    .append(Component.text(AltarManager.itemNameForChat(ingredient), NamedTextColor.WHITE)));
        }
        lore.add(Component.text("Click to view", NamedTextColor.YELLOW));
        return MenuItems.withLore(entry.result(), lore.toArray(Component[]::new));
    }

    // Cancelled at LOWEST so the item-limit listener (LOW / HIGHEST, ignoreCancelled) never treats
    // these display copies as real inventory contents.
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof Holder holder)) return;
        event.setCancelled(true); // read-only book: nothing here can be taken
        if (!(event.getWhoClicked() instanceof Player player)) return;

        int slot = event.getRawSlot();
        if (holder.entries == null) {
            if (slot == SLOT_INFO) this.openList(player, holder.page);
        } else if (slot >= 0 && slot < holder.entries.size()) {
            this.openEntry(player, holder.entries.get(slot), holder.page);
        } else if (slot == SLOT_PREV && holder.page > 0) {
            this.openList(player, holder.page - 1);
        } else if (slot == SLOT_NEXT) {
            this.openList(player, holder.page + 1);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder(false) instanceof Holder) event.setCancelled(true);
    }
}
