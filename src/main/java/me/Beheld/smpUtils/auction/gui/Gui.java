package me.Beheld.smpUtils.auction.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Small builders for the auction GUIs so item creation reads cleanly and italics stay off. */
final class Gui {

    private Gui() {
    }

    static ItemStack item(Material material, String name, NamedTextColor nameColor, List<Component> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name, nameColor).decoration(TextDecoration.ITALIC, false));
        if (lore != null && !lore.isEmpty()) {
            List<Component> styled = new ArrayList<>(lore.size());
            for (Component line : lore) {
                styled.add(line.decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(styled);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    static ItemStack item(Material material, String name, NamedTextColor nameColor, Component... lore) {
        return item(material, name, nameColor, List.of(lore));
    }

    static Component line(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    static Component label(String key, String value) {
        return Component.text(key, NamedTextColor.GRAY)
                .append(Component.text(value, NamedTextColor.WHITE))
                .decoration(TextDecoration.ITALIC, false);
    }
}
