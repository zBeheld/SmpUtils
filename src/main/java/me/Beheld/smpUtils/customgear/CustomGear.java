package me.Beheld.smpUtils.customgear;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/**
 * Factory + identity helpers for the custom "Leviathan" netherite armour set handed out by
 * {@code /customgear}. Each piece is a vanilla netherite armour item marked with a PDC byte so the
 * netherite-ban, enchant-cap and item-limit systems can recognise and exempt it (mirrors how
 * {@link me.Beheld.smpUtils.GoldenHead} marks its head). The abilities themselves live in
 * {@link CustomGearListener}; this class only builds the items and reads/writes their markers.
 */
public final class CustomGear {

    private CustomGear() {
    }

    // Piece ids stored in the piece-key PDC entry.
    public static final String HELMET = "helmet";
    public static final String CHESTPLATE = "chestplate";
    public static final String LEGGINGS = "leggings";
    public static final String BOOTS = "boots";

    /** Starting Second Wind charges on a freshly created helmet. */
    public static final int SECOND_WIND_CHARGES = 3;

    /** Durability the helmet is dropped to each time Second Wind fires. */
    public static final int SECOND_WIND_DURABILITY = 50;

    private static final TextColor NAME_COLOR = NamedTextColor.AQUA;
    private static final TextColor SET_COLOR = NamedTextColor.DARK_AQUA;
    private static final TextColor ABILITY_COLOR = NamedTextColor.AQUA;
    private static final TextColor DETAIL_COLOR = NamedTextColor.GRAY;

    /** Prefix of the helmet lore line that shows remaining charges (rewritten live on use). */
    public static final String CHARGES_LINE_PREFIX = "Charges remaining: ";

    // ── PDC keys (mirror GoldenHead.markerKey) ──────────────────

    /** BYTE marker present on every piece of the set. */
    public static NamespacedKey markerKey(Plugin plugin) {
        return new NamespacedKey(plugin, "custom_gear");
    }

    /** STRING piece id (helmet/chestplate/leggings/boots). */
    public static NamespacedKey pieceKey(Plugin plugin) {
        return new NamespacedKey(plugin, "custom_gear_piece");
    }

    /** INTEGER Second Wind charges remaining (helmet only). */
    public static NamespacedKey chargesKey(Plugin plugin) {
        return new NamespacedKey(plugin, "second_wind_charges");
    }

    // ── Identity helpers ────────────────────────────────────────

    /** True if the stack is any piece of this plugin's custom set. */
    public static boolean isCustomGear(Plugin plugin, ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return false;
        return stack.getItemMeta().getPersistentDataContainer()
                .has(markerKey(plugin), PersistentDataType.BYTE);
    }

    /**
     * True for any item this plugin hands out that must survive the netherite-ban, enchant-cap and
     * item-limit sweeps: the Leviathan set and The Crown.
     *
     * <p>The Crown is a netherite helmet, so without this the once-a-second netherite confiscation
     * sweep would strip it straight out of the holder's inventory wherever netherite armour is
     * banned.</p>
     */
    public static boolean isProtected(Plugin plugin, ItemStack stack) {
        return isCustomGear(plugin, stack) || me.Beheld.smpUtils.crown.Crown.isCrown(plugin, stack);
    }

    /** The piece id (helmet/chestplate/leggings/boots), or null if not custom gear. */
    public static String pieceId(Plugin plugin, ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;
        return stack.getItemMeta().getPersistentDataContainer()
                .get(pieceKey(plugin), PersistentDataType.STRING);
    }

    public static int getCharges(Plugin plugin, ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return 0;
        Integer value = stack.getItemMeta().getPersistentDataContainer()
                .get(chargesKey(plugin), PersistentDataType.INTEGER);
        return value == null ? 0 : value;
    }

    // ── Factory ─────────────────────────────────────────────────

    /** Builds all four pieces in helmet → boots order. */
    public static ItemStack[] createFullSet(Plugin plugin) {
        return new ItemStack[]{
                createHelmet(plugin),
                createChestplate(plugin),
                createLeggings(plugin),
                createBoots(plugin)
        };
    }

    public static ItemStack createHelmet(Plugin plugin) {
        List<Component> lore = new ArrayList<>();
        lore.add(ability("Second Wind — cheats death like a Totem"));
        lore.add(detail("Consumes 1 of 3 charges and drops this"));
        lore.add(detail("helmet to " + SECOND_WIND_DURABILITY + " durability"));
        lore.add(detail("A held Totem of Undying takes priority"));
        lore.add(ability("Deep Sight — players within 30 blocks glow"));
        lore.add(detail("They glow for everyone, not just you"));
        lore.add(Component.text(CHARGES_LINE_PREFIX + SECOND_WIND_CHARGES, NamedTextColor.YELLOW)
                .decoration(TextDecoration.ITALIC, false));

        // Durable: Second Wind's durability drop is its own downside; the helmet still lasts.
        ItemStack item = build(plugin, Material.NETHERITE_HELMET, HELMET, "Leviathan Crown", lore, true);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(chargesKey(plugin), PersistentDataType.INTEGER, SECOND_WIND_CHARGES);
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack createChestplate(Plugin plugin) {
        List<Component> lore = new ArrayList<>();
        lore.add(ability("Scarred — absorbs more damage as it breaks"));
        lore.add(detail("0% at full durability, scaling to 70%"));
        lore.add(detail("at 70 durability or less"));

        // NOT durable: Scarred scales with durability loss, so this piece must actually wear down.
        return build(plugin, Material.NETHERITE_CHESTPLATE, CHESTPLATE, "Leviathan Heart", lore, false);
    }

    public static ItemStack createLeggings(Plugin plugin) {
        List<Component> lore = new ArrayList<>();
        lore.add(ability("Outnumbered — +melee damage per nearby"));
        lore.add(detail("player, up to +20% when surrounded (4+)"));
        lore.add(ability("Double Jump — jump again in mid-air"));

        return build(plugin, Material.NETHERITE_LEGGINGS, LEGGINGS, "Leviathan Greaves", lore, true);
    }

    public static ItemStack createBoots(Plugin plugin) {
        List<Component> lore = new ArrayList<>();
        lore.add(ability("Grace of the Deep — permanent Dolphin's"));
        lore.add(detail("Grace, suspended while you're in combat"));
        lore.add(ability("No fall damage"));

        return build(plugin, Material.NETHERITE_BOOTS, BOOTS, "Leviathan Treads", lore, true);
    }

    /**
     * Shared builder: bold aqua name, ability lore (all italic-off), the marker + piece PDC entries,
     * hidden attributes. {@code durable} adds Unbreaking III + Mending — omitted for the chestplate,
     * whose Scarred ability depends on the piece actually losing durability. Nothing <em>blocks</em>
     * Mending on the chestplate; it simply is not applied here, so a player may add it themselves.
     */
    private static ItemStack build(Plugin plugin, Material material, String pieceId, String name,
                                   List<Component> abilityLore, boolean durable) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(Component.text(name, NAME_COLOR, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));

        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("Part of the Leviathan Set", SET_COLOR).decoration(TextDecoration.ITALIC, false));
        lore.add(Component.empty());
        lore.addAll(abilityLore);
        meta.lore(lore);

        if (durable) {
            meta.addEnchant(ench("unbreaking"), 3, true);
            meta.addEnchant(ench("mending"), 1, true);
        }

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(markerKey(plugin), PersistentDataType.BYTE, (byte) 1);
        pdc.set(pieceKey(plugin), PersistentDataType.STRING, pieceId);

        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private static Component ability(String text) {
        return Component.text("• " + text, ABILITY_COLOR).decoration(TextDecoration.ITALIC, false);
    }

    private static Component detail(String text) {
        return Component.text("  " + text, DETAIL_COLOR).decoration(TextDecoration.ITALIC, false);
    }

    /** Resolves a vanilla enchantment by key via the registry (non-deprecated path). */
    private static Enchantment ench(String key) {
        return Registry.ENCHANTMENT.get(NamespacedKey.minecraft(key));
    }
}
