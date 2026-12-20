package me.Beheld.smpUtils;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Player-authored shaped crafting recipes, built in-game via the GUI and stored in
 * {@code custom_recipes.yml}.
 *
 * <p>Each recipe is a 3x3 grid of ingredient <em>materials</em> plus a result {@link ItemStack}. The
 * result keeps whatever the author put in the result slot — custom name, enchants and all — while
 * ingredients match by material, exactly like vanilla crafting.</p>
 */
public class CustomRecipeManager {

    /** One authored recipe: nine ingredient slots (null = empty) and the item it produces. */
    public static final class CustomRecipe {
        private final Material[] grid;
        private final ItemStack result;

        public CustomRecipe(Material[] grid, ItemStack result) {
            this.grid = grid;
            this.result = result;
        }

        public Material[] grid() {
            return grid;
        }

        public ItemStack result() {
            return result == null ? null : result.clone();
        }
    }

    private final JavaPlugin plugin;
    private final File file;

    private final Map<String, CustomRecipe> recipes = new LinkedHashMap<>();
    /** Ids currently registered with the server, so deletions can be un-registered too. */
    private final Set<String> registered = new LinkedHashSet<>();

    public CustomRecipeManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "custom_recipes.yml");
        load();
    }

    // ── Persistence ────────────────────────────────────────────

    private void load() {
        recipes.clear();
        if (!file.exists()) return;
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        if (!config.isConfigurationSection("recipes")) return;

        for (String id : config.getConfigurationSection("recipes").getKeys(false)) {
            String base = "recipes." + id;
            ItemStack result = config.getItemStack(base + ".result");
            List<String> names = config.getStringList(base + ".grid");
            if (result == null || result.getType().isAir() || names.size() != 9) {
                plugin.getLogger().warning("Skipping malformed custom recipe '" + id + "'.");
                continue;
            }
            Material[] grid = new Material[9];
            for (int i = 0; i < 9; i++) {
                String name = names.get(i);
                if (name == null || name.isBlank() || name.equalsIgnoreCase("AIR")) continue;
                Material material = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
                if (material == null) {
                    plugin.getLogger().warning("Unknown material '" + name + "' in custom recipe '" + id + "'.");
                    continue;
                }
                grid[i] = material;
            }
            recipes.put(id, new CustomRecipe(grid, result));
        }
    }

    public void save() {
        YamlConfiguration out = new YamlConfiguration();
        for (Map.Entry<String, CustomRecipe> entry : recipes.entrySet()) {
            String base = "recipes." + entry.getKey();
            List<String> names = new ArrayList<>();
            for (Material material : entry.getValue().grid()) {
                names.add(material == null ? "" : material.name());
            }
            out.set(base + ".grid", names);
            out.set(base + ".result", entry.getValue().result());
        }
        try {
            out.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save custom_recipes.yml: " + e.getMessage());
        }
    }

    // ── Registration ───────────────────────────────────────────

    private NamespacedKey keyFor(String id) {
        return new NamespacedKey(plugin, "custom_" + id);
    }

    /**
     * Re-registers every stored recipe, dropping anything registered previously first so deletions
     * and edits take effect without a restart.
     *
     * <p>Note that a recipe added while the server is running is craftable immediately, but may not
     * appear in a player's recipe book until they reconnect.</p>
     */
    public void apply() {
        for (String id : new HashSet<>(registered)) {
            Bukkit.removeRecipe(keyFor(id));
        }
        registered.clear();

        for (Map.Entry<String, CustomRecipe> entry : recipes.entrySet()) {
            ShapedRecipe shaped = build(entry.getKey(), entry.getValue());
            if (shaped == null) continue;
            Bukkit.addRecipe(shaped);
            registered.add(entry.getKey());
        }
    }

    /** Turns a grid into a {@link ShapedRecipe}, or null if it has no result or no ingredients. */
    private ShapedRecipe build(String id, CustomRecipe recipe) {
        ItemStack result = recipe.result();
        if (result == null || result.getType().isAir()) return null;

        // Assign a shape character per distinct material, reusing it wherever that material repeats.
        Map<Material, Character> symbols = new LinkedHashMap<>();
        char next = 'A';
        StringBuilder[] rows = {new StringBuilder(), new StringBuilder(), new StringBuilder()};
        boolean anyIngredient = false;

        Material[] grid = recipe.grid();
        for (int i = 0; i < 9; i++) {
            Material material = grid[i];
            if (material == null || material.isAir()) {
                rows[i / 3].append(' ');
                continue;
            }
            anyIngredient = true;
            Character symbol = symbols.get(material);
            if (symbol == null) {
                symbol = next++;
                symbols.put(material, symbol);
            }
            rows[i / 3].append(symbol.charValue());
        }
        if (!anyIngredient) return null;

        ShapedRecipe shaped = new ShapedRecipe(keyFor(id), result);
        shaped.shape(rows[0].toString(), rows[1].toString(), rows[2].toString());
        for (Map.Entry<Material, Character> entry : symbols.entrySet()) {
            shaped.setIngredient(entry.getValue(), entry.getKey());
        }
        return shaped;
    }

    // ── CRUD ───────────────────────────────────────────────────

    public List<String> ids() {
        return new ArrayList<>(recipes.keySet());
    }

    public CustomRecipe get(String id) {
        return recipes.get(id);
    }

    /** Stores a recipe under {@code id} (or a fresh id when null) and re-registers everything. */
    public String put(String id, Material[] grid, ItemStack result) {
        String target = (id == null || id.isBlank()) ? nextId() : id;
        recipes.put(target, new CustomRecipe(grid, result));
        save();
        apply();
        return target;
    }

    public void remove(String id) {
        if (recipes.remove(id) == null) return;
        Bukkit.removeRecipe(keyFor(id));
        registered.remove(id);
        save();
        apply();
    }

    private String nextId() {
        int n = 1;
        while (recipes.containsKey("recipe_" + n)) n++;
        return "recipe_" + n;
    }
}
