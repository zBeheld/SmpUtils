package me.Beheld.smpUtils;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.consumable.ConsumeEffect;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/**
 * The custom "Golden Head" — a consumable player head (golden_steve skin) that grants a short
 * Regeneration burst and a long Absorption II buff. Crafted from an apple ringed by 8 gold
 * nuggets when the recipe is enabled.
 */
public final class GoldenHead {

    private GoldenHead() {
    }

    // Effects granted on consume
    private static final int REGEN_DURATION_TICKS = 5 * 20;        // Regeneration I for 5 seconds
    private static final int ABSORPTION_DURATION_TICKS = 120 * 20; // Absorption for 2 minutes
    private static final int ABSORPTION_AMPLIFIER = 1;             // amplifier 1 = Absorption II
    private static final float CONSUME_SECONDS = 0.0F;            // instant — no eating delay

    // Username whose skin renders the golden head texture (matches the reference item)
    private static final String SKIN_NAME = "golden_steve";

    /** PDC marker used to recognise our Golden Head regardless of stack size or display tweaks. */
    public static NamespacedKey markerKey(Plugin plugin) {
        return new NamespacedKey(plugin, "golden_head");
    }

    /** Builds a single Golden Head item. */
    public static ItemStack create(Plugin plugin) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);

        // Apply the skull skin, name, marker and flags first, then layer the consumable component
        // on top — setting components after setItemMeta avoids the meta snapshot clobbering them.
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        meta.setOwnerProfile(Bukkit.createPlayerProfile(SKIN_NAME));
        meta.displayName(Component.text("Golden Head", NamedTextColor.GOLD, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.getPersistentDataContainer().set(markerKey(plugin), PersistentDataType.BYTE, (byte) 1);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);

        // Make the head edible and apply the buffs on consume via the data-component API.
        List<PotionEffect> effects = List.of(
                new PotionEffect(PotionEffectType.REGENERATION, REGEN_DURATION_TICKS, 0),
                new PotionEffect(PotionEffectType.ABSORPTION, ABSORPTION_DURATION_TICKS, ABSORPTION_AMPLIFIER)
        );
        item.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
                .consumeSeconds(CONSUME_SECONDS)
                .hasConsumeParticles(false)
                .addEffects(List.of(ConsumeEffect.applyStatusEffects(effects, 1.0F))));
        return item;
    }

    /** True if the given stack is a Golden Head produced by this plugin. */
    public static boolean isGoldenHead(Plugin plugin, ItemStack stack) {
        if (stack == null || stack.getType() != Material.PLAYER_HEAD || !stack.hasItemMeta()) {
            return false;
        }
        return stack.getItemMeta().getPersistentDataContainer()
                .has(markerKey(plugin), PersistentDataType.BYTE);
    }
}
