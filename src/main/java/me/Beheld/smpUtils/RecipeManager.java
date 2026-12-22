package me.Beheld.smpUtils;

import me.Beheld.smpUtils.customgear.SpecialItem;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Registers / unregisters the optional crafting recipes (Easy Gaps, Easy Webs, the special items...) based on config.
 * Safe to call repeatedly: existing copies are removed first, then enabled ones re-added.
 */
public final class RecipeManager {

    private RecipeManager() {
    }

    private static NamespacedKey gapsKey(JavaPlugin plugin) {
        return new NamespacedKey(plugin, "easy_gaps");
    }

    private static NamespacedKey websKey(JavaPlugin plugin) {
        return new NamespacedKey(plugin, "easy_webs");
    }

    private static NamespacedKey goldenHeadKey(JavaPlugin plugin) {
        return new NamespacedKey(plugin, "golden_head_recipe");
    }

    private static NamespacedKey breezeRodsKey(JavaPlugin plugin) {
        return new NamespacedKey(plugin, "breeze_rods");
    }

    public static void apply(JavaPlugin plugin, ConfigManager config) {
        // Remove existing copies so the current config state is reflected
        Bukkit.removeRecipe(gapsKey(plugin));
        Bukkit.removeRecipe(websKey(plugin));
        Bukkit.removeRecipe(goldenHeadKey(plugin));
        Bukkit.removeRecipe(breezeRodsKey(plugin));

        for (SpecialItem item : SpecialItem.values()) {
            Bukkit.removeRecipe(item.recipeKey(plugin));
            if (item.isCraftable(config)) Bukkit.addRecipe(item.recipe(plugin));
        }

        if (config.isEasyGapsEnabled()) {
            // Cross of gold ingots around an apple → golden apple (corners empty)
            ShapedRecipe gaps = new ShapedRecipe(gapsKey(plugin), new ItemStack(Material.GOLDEN_APPLE));
            gaps.shape(" G ", "GAG", " G ");
            gaps.setIngredient('G', Material.GOLD_INGOT);
            gaps.setIngredient('A', Material.APPLE);
            Bukkit.addRecipe(gaps);
        }

        if (config.isEasyWebsEnabled()) {
            // Easy Gaps layout with the corners + centre as string and the gold removed
            // → an X of 5 string → cobweb
            ShapedRecipe webs = new ShapedRecipe(websKey(plugin), new ItemStack(Material.COBWEB));
            webs.shape("S S", " S ", "S S");
            webs.setIngredient('S', Material.STRING);
            Bukkit.addRecipe(webs);
        }

        if (config.isGoldenHeadEnabled()) {
            // An apple ringed by 8 gold nuggets → Golden Head
            ShapedRecipe head = new ShapedRecipe(goldenHeadKey(plugin), GoldenHead.create(plugin));
            head.shape("NNN", "NAN", "NNN");
            head.setIngredient('N', Material.GOLD_NUGGET);
            head.setIngredient('A', Material.APPLE);
            Bukkit.addRecipe(head);
        }

        if (config.isBreezeRodsEnabled()) {
            // Three diamonds on the anti-diagonal (top-right, centre, bottom-left) -> 4 breeze rods
            ShapedRecipe rods = new ShapedRecipe(breezeRodsKey(plugin), new ItemStack(Material.BREEZE_ROD, 4));
            rods.shape("  D", " D ", "D  ");
            rods.setIngredient('D', Material.DIAMOND);
            Bukkit.addRecipe(rods);
        }
    }
}
