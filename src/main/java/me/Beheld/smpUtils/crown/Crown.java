package me.Beheld.smpUtils.crown;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/**
 * Factory and identity helpers for <b>The Crown</b> — a single unique netherite helmet.
 *
 * <p>The Crown carries its <b>own</b> PDC marker ({@code crown}), deliberately <em>not</em> the
 * Leviathan set's {@code custom_gear} byte. Reusing that marker would make every
 * {@link me.Beheld.smpUtils.customgear.CustomGearListener} handler treat the Crown as the set's
 * helmet and fire Second Wind and Deep Sight from it.</p>
 *
 * <p>It is named "The Crown" rather than anything with "Crown" in a longer form because the
 * Leviathan set's helmet is already called "Leviathan Crown"; see the README for that collision.</p>
 *
 * <p>The Crown is <b>unbreakable</b> and is meant to be <b>unique</b>. Uniqueness is enforced at the
 * point of creation — {@code /crown give} refuses while one already exists, tracked by a flag in
 * {@link CrownStore} — rather than by hunting down and deleting duplicates, which would risk
 * destroying a player's item on a false positive.</p>
 *
 * <p>The abilities live in {@link CrownListener}; this class only builds the item and reads its
 * marker.</p>
 */
public final class Crown {

    private Crown() {
    }

    public static final String DISPLAY_NAME = "The Crown";

    private static final TextColor NAME_COLOR = NamedTextColor.GOLD;
    private static final TextColor ABILITY_COLOR = NamedTextColor.YELLOW;
    private static final TextColor DETAIL_COLOR = NamedTextColor.GRAY;

    /** BYTE marker identifying the Crown. Separate from the Leviathan set's marker by design. */
    public static NamespacedKey markerKey(Plugin plugin) {
        return new NamespacedKey(plugin, "crown");
    }

    /** True if this stack is The Crown. */
    public static boolean isCrown(Plugin plugin, ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return false;
        return stack.getItemMeta().getPersistentDataContainer()
                .has(markerKey(plugin), PersistentDataType.BYTE);
    }

    /**
     * Builds The Crown: a netherite helmet, so it keeps that armour value and occupies the helmet
     * slot like any other.
     */
    public static ItemStack create(Plugin plugin) {
        ItemStack item = new ItemStack(Material.NETHERITE_HELMET);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(Component.text(DISPLAY_NAME, NAME_COLOR, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));

        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("The mark of the sovereign", NamedTextColor.DARK_GRAY)
                .decoration(TextDecoration.ITALIC, false));
        lore.add(Component.empty());
        lore.add(ability("You glow — everyone can see the king"));
        lore.add(ability("+5 hearts"));
        lore.add(ability("Your name burns gold in the tab list"));
        lore.add(ability("Outnumbered — +melee damage per nearby player"));
        lore.add(ability("Nether sight — /crown coords"));
        lore.add(detail("Lists every player in the Nether, while"));
        lore.add(detail("you are wearing this in the Nether"));
        lore.add(ability("Tribute — /crown kit, once a day"));
        lore.add(ability("Unbreakable, and one of a kind"));
        lore.add(Component.empty());
        lore.add(ability("Rule Veto"));
        lore.add(detail("The holder may veto or decree one server"));
        lore.add(detail("rule. Contact the owner to use it."));
        lore.add(Component.empty());
        lore.add(Component.text("Taken by whoever kills you.", NamedTextColor.RED)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(lore);

        // Unbreakable rather than Unbreaking/Mending: the Crown is a fixture that changes hands by
        // being taken, not something that wears out and vanishes mid-reign.
        meta.setUnbreakable(true);

        meta.getPersistentDataContainer().set(markerKey(plugin), PersistentDataType.BYTE, (byte) 1);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE);
        item.setItemMeta(meta);
        return item;
    }

    private static Component ability(String text) {
        return Component.text("• " + text, ABILITY_COLOR).decoration(TextDecoration.ITALIC, false);
    }

    private static Component detail(String text) {
        return Component.text("  " + text, DETAIL_COLOR).decoration(TextDecoration.ITALIC, false);
    }
}
