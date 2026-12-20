package me.Beheld.smpUtils.altar;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import me.Beheld.smpUtils.altar.AltarManager.AltarKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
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
import org.bukkit.inventory.meta.ItemMeta;

/**
 * {@code /altarrecipes} — a read-only recipe book listing every configured altar recipe, usable by
 * ordinary (non-op) players.
 *
 * <p>Altar recipes are position-independent (the 27 recipe slots are folded into item+amount pairs),
 * so each altar is shown as its result item with the full aggregated ingredient list in the lore.
 * That is the complete recipe; there is nothing further to drill into.</p>
 *
 * <p>Altar <em>coordinates</em> are deliberately not shown, so the book teaches recipes without
 * revealing where altars are built.</p>
 *
 * <p>This menu is identified by its {@link InventoryHolder}, not by its title. The main
 * {@code GuiManager} menus are title-matched and gated on {@code isOp()}; since this one is open to
 * everyone, a holder is used so no renamed chest can impersonate it.</p>
 */
public final class AltarRecipesCommand implements CommandExecutor, Listener {

    private static final int GUI_SIZE = 54;
    private static final int ITEMS_PER_PAGE = 45;
    private static final int SLOT_PREV = 45;
    private static final int SLOT_INFO = 49;
    private static final int SLOT_NEXT = 53;
    private static final int MAX_LORE_INGREDIENTS = 12;

    private final AltarManager altar;

    public AltarRecipesCommand(AltarManager altar) {
        this.altar = altar;
    }

    /** Marks an inventory as this recipe book and remembers which page it is showing. */
    private static final class RecipesHolder implements InventoryHolder {
        private final int page;
        private Inventory inventory;

        private RecipesHolder(int page) {
            this.page = page;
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
        this.open(player, 0);
        return true;
    }

    private void open(Player player, int page) {
        List<AltarKey> keys = this.recipeKeys();
        int totalPages = Math.max(1, (keys.size() + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE);
        int shown = Math.max(0, Math.min(page, totalPages - 1));

        RecipesHolder holder = new RecipesHolder(shown);
        Inventory gui = Bukkit.createInventory(holder, GUI_SIZE,
                Component.text("Altar Recipes", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        holder.inventory = gui;

        if (keys.isEmpty()) {
            gui.setItem(22, icon(Material.BARRIER, "No altar recipes",
                    List.of(Component.text("No altars have been set up yet.", NamedTextColor.GRAY))));
        } else {
            int first = shown * ITEMS_PER_PAGE;
            int last = Math.min(first + ITEMS_PER_PAGE, keys.size());
            for (int i = first; i < last; i++) {
                gui.setItem(i - first, this.recipeIcon(keys.get(i)));
            }
        }

        ItemStack filler = icon(Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
        for (int slot = ITEMS_PER_PAGE; slot < GUI_SIZE; slot++) {
            gui.setItem(slot, filler);
        }
        if (shown > 0) {
            gui.setItem(SLOT_PREV, icon(Material.ARROW, "Previous page",
                    List.of(Component.text("Page " + shown + " of " + totalPages, NamedTextColor.GRAY))));
        }
        if (shown < totalPages - 1) {
            gui.setItem(SLOT_NEXT, icon(Material.ARROW, "Next page",
                    List.of(Component.text("Page " + (shown + 2) + " of " + totalPages, NamedTextColor.GRAY))));
        }
        gui.setItem(SLOT_INFO, icon(Material.BOOK, "Altar Recipes",
                List.of(
                        Component.text("Page " + (shown + 1) + " of " + totalPages, NamedTextColor.GRAY),
                        Component.text(keys.size() + " recipe" + (keys.size() == 1 ? "" : "s"), NamedTextColor.GRAY),
                        Component.text("Ingredient order does not matter", NamedTextColor.DARK_GRAY)
                )));

        player.openInventory(gui);
    }

    /** Altars that actually forge something, ordered by result name so paging is stable. */
    private List<AltarKey> recipeKeys() {
        List<AltarKey> keys = new ArrayList<>();
        for (AltarKey key : this.altar.getAltarKeys()) {
            ItemStack result = this.altar.getResultItem(key);
            if (result != null && !result.getType().isAir()) {
                keys.add(key);
            }
        }
        keys.sort(Comparator.comparing(k -> {
            ItemStack result = this.altar.getResultItem(k);
            return result == null ? "" : displayNameOf(result);
        }, String.CASE_INSENSITIVE_ORDER));
        return keys;
    }

    private ItemStack recipeIcon(AltarKey key) {
        ItemStack result = this.altar.getResultItem(key);
        List<ItemStack> ingredients = this.altar.getRecipeIngredients(key);

        List<Component> lore = new ArrayList<>();
        if (ingredients.isEmpty()) {
            lore.add(Component.text("No ingredients set yet", NamedTextColor.RED));
        } else {
            lore.add(Component.text("Ingredients:", NamedTextColor.GRAY));
            int listed = Math.min(ingredients.size(), MAX_LORE_INGREDIENTS);
            for (int i = 0; i < listed; i++) {
                ItemStack ingredient = ingredients.get(i);
                lore.add(Component.text("  " + ingredient.getAmount() + "x ", NamedTextColor.GOLD)
                        .append(Component.text(displayNameOf(ingredient), NamedTextColor.WHITE)));
            }
            if (ingredients.size() > listed) {
                lore.add(Component.text("  ...and " + (ingredients.size() - listed) + " more",
                        NamedTextColor.DARK_GRAY));
            }
        }

        ItemStack display = result.clone();
        ItemMeta meta = display.getItemMeta();
        if (meta != null) {
            List<Component> combined = new ArrayList<>();
            List<Component> existing = meta.lore();
            if (existing != null) {
                combined.addAll(existing);
                combined.add(Component.empty());
            }
            for (Component line : lore) {
                combined.add(line.decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(combined);
            display.setItemMeta(meta);
        }
        return display;
    }

    /** An item's custom display name if it has one, otherwise a tidied material name. */
    private static String displayNameOf(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.hasDisplayName() && meta.displayName() != null) {
            return PlainTextComponentSerializer.plainText().serialize(meta.displayName());
        }
        String name = item.getType().name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private static ItemStack icon(Material material, String name, List<Component> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.text(name, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
            if (!lore.isEmpty()) {
                List<Component> styled = new ArrayList<>();
                for (Component line : lore) {
                    styled.add(line.decoration(TextDecoration.ITALIC, false));
                }
                meta.lore(styled);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    // Cancelled at LOWEST so the item-limit listener (LOW / HIGHEST, ignoreCancelled) never treats
    // these display copies as real inventory contents.
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof RecipesHolder holder)) return;
        event.setCancelled(true); // read-only book: nothing here can be taken
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() != event.getInventory()) return;

        if (event.getSlot() == SLOT_PREV && holder.page > 0) {
            this.open(player, holder.page - 1);
        } else if (event.getSlot() == SLOT_NEXT) {
            this.open(player, holder.page + 1);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof RecipesHolder) {
            event.setCancelled(true);
        }
    }
}
