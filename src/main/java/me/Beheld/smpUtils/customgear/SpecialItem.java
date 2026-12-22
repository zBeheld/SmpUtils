package me.Beheld.smpUtils.customgear;

import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** Craftable items with abilities. The recipe lives here so crafting and /recipes always agree. */
public enum SpecialItem {

    GHAST_HARNESS("ghast_harness", " N ", "NHN", " N ") {
        @Override
        public boolean isCraftable(ConfigManager config) {
            return config.isGhastHarnessEnabled();
        }

        @Override
        protected ItemStack build(Plugin plugin) {
            ItemStack item = new ItemStack(Material.BLACK_HARNESS);
            item.editMeta(meta -> {
                meta.displayName(title("Netherite Ghast Harness", NamedTextColor.DARK_PURPLE));
                meta.lore(List.of(
                        line("Put it on a happy ghast:"),
                        line("• Flies over twice as fast"),
                        line("• 3x the health")));
                // Riding speed grows with the square of this attribute, so +50% is 2.25x the speed.
                meta.addAttributeModifier(Attribute.FLYING_SPEED, new AttributeModifier(
                        new NamespacedKey(plugin, "ghast_harness_speed"), 0.5,
                        AttributeModifier.Operation.ADD_SCALAR, EquipmentSlotGroup.BODY));
                meta.addAttributeModifier(Attribute.MAX_HEALTH, new AttributeModifier(
                        new NamespacedKey(plugin, "ghast_harness_health"), 40.0,
                        AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.BODY));
            });
            return item;
        }
    },

    AMETHYST_PICKAXE("amethyst_pickaxe", "ADA", " R ", " R ") {
        @Override
        public boolean isCraftable(ConfigManager config) {
            return config.isAmethystPickaxeEnabled();
        }

        @Override
        protected ItemStack build(Plugin plugin) {
            ItemStack item = new ItemStack(Material.DIAMOND_PICKAXE);
            item.editMeta(meta -> {
                meta.displayName(title("Amethyst Pickaxe", NamedTextColor.LIGHT_PURPLE));
                meta.lore(List.of(line("Mines a 3x3 area"), line("Sneak to mine a single block")));
                meta.setEnchantmentGlintOverride(true);
            });
            return item;
        }
    };

    private final String id;
    private final String[] shape;

    SpecialItem(String id, String... shape) {
        this.id = id;
        this.shape = shape;
    }

    /** Whether players can craft it. Existing items keep working either way. */
    public abstract boolean isCraftable(ConfigManager config);

    protected abstract ItemStack build(Plugin plugin);

    public ItemStack create(Plugin plugin) {
        ItemStack item = build(plugin);
        item.editMeta(meta -> meta.getPersistentDataContainer().set(marker(plugin), PersistentDataType.STRING, id));
        return item;
    }

    public boolean matches(Plugin plugin, ItemStack item) {
        return item != null && !item.isEmpty()
                && id.equals(item.getPersistentDataContainer().get(marker(plugin), PersistentDataType.STRING));
    }

    private static NamespacedKey marker(Plugin plugin) {
        return new NamespacedKey(plugin, "special_item");
    }

    // ── Recipe ──

    public NamespacedKey recipeKey(Plugin plugin) {
        return new NamespacedKey(plugin, id);
    }

    public ShapedRecipe recipe(Plugin plugin) {
        ShapedRecipe recipe = new ShapedRecipe(recipeKey(plugin), create(plugin));
        recipe.shape(shape);
        for (char symbol : String.join("", shape).toCharArray()) {
            if (symbol == ' ') continue;
            // Exact plain harnesses, so a finished one can't be used up to make another.
            recipe.setIngredient(symbol, symbol == 'H'
                    ? new RecipeChoice.ExactChoice(Tag.ITEMS_HARNESSES.getValues().stream().map(ItemStack::new).toList())
                    : new RecipeChoice.MaterialChoice(ingredient(symbol)));
        }
        return recipe;
    }

    /** The nine crafting slots as items to show, null where empty. */
    public ItemStack[] grid() {
        ItemStack[] grid = new ItemStack[9];
        String all = String.join("", shape);
        for (int i = 0; i < 9; i++) {
            if (all.charAt(i) == ' ') continue;
            grid[i] = new ItemStack(ingredient(all.charAt(i)));
            if (all.charAt(i) == 'H') {
                grid[i].editMeta(meta -> meta.displayName(title("Harness (Any Colour)", NamedTextColor.WHITE)));
            }
        }
        return grid;
    }

    private static Material ingredient(char symbol) {
        return switch (symbol) {
            case 'N' -> Material.NETHERITE_INGOT;
            case 'H' -> Material.WHITE_HARNESS;
            case 'A' -> Material.AMETHYST_BLOCK;
            case 'D' -> Material.DIAMOND_BLOCK;
            case 'R' -> Material.BLAZE_ROD;
            default -> throw new IllegalArgumentException("No ingredient for '" + symbol + "'");
        };
    }

    private static Component title(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private static Component line(String text) {
        return title(text, NamedTextColor.GRAY);
    }
}
