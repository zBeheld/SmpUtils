package me.Beheld.smpUtils.altar;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Builds the display-only items of the altar menu and the recipe book. */
final class MenuItems {

    private MenuItems() {
    }

    static ItemStack icon(Material material, Component name, Component... lore) {
        ItemStack stack = new ItemStack(material);
        stack.editMeta(meta -> meta.displayName(name.decoration(TextDecoration.ITALIC, false)));
        return withLore(stack, lore);
    }

    /** A copy of {@code item} with extra lines below whatever lore it already has. */
    static ItemStack withLore(ItemStack item, Component... lines) {
        ItemStack copy = item.clone();
        copy.editMeta(meta -> {
            List<Component> lore = new ArrayList<>();
            if (meta.lore() != null) {
                lore.addAll(meta.lore());
                lore.add(Component.empty());
            }
            for (Component line : lines) lore.add(line.decoration(TextDecoration.ITALIC, false));
            meta.lore(lore);
        });
        return copy;
    }
}
