package me.Beheld.smpUtils.altar;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** What players see when they right-click an altar: what they have, what is missing, and Begin. */
public final class AltarMenu implements Listener {

    private static final int SLOT_RESULT = 4;
    private static final int FIRST_INGREDIENT = 9; // 27 recipe slots fit in rows 2-4
    private static final int SLOT_BEGIN = 40;

    private final AltarManager altar;

    public AltarMenu(AltarManager altar) {
        this.altar = altar;
    }

    private static final class Holder implements InventoryHolder {
        private final AltarManager.AltarKey key;
        private Inventory inventory;

        private Holder(AltarManager.AltarKey key) {
            this.key = key;
        }

        @Override
        public Inventory getInventory() {
            return this.inventory;
        }
    }

    public void open(Player player, AltarManager.AltarKey key) {
        Component status = this.altar.ritualStatus(key);
        if (status != null) {
            player.sendMessage(status);
            return;
        }
        List<AltarManager.Progress> progress = this.altar.progress(player, key);
        if (progress.isEmpty()) {
            player.sendMessage(Component.text("This altar has no recipe set.", NamedTextColor.RED));
            return;
        }

        Holder holder = new Holder(key);
        Inventory gui = Bukkit.createInventory(holder, 45,
                Component.text("Altar", NamedTextColor.DARK_RED, TextDecoration.BOLD));
        holder.inventory = gui;

        ItemStack pane = MenuItems.icon(Material.BLACK_STAINED_GLASS_PANE, Component.text(" "));
        for (int slot = 0; slot < 9; slot++) gui.setItem(slot, pane);
        for (int slot = 36; slot < 45; slot++) gui.setItem(slot, pane);

        String time = AltarManager.formatTime(this.altar.getSeconds(key));
        int stay = this.altar.getStayRadius(key);
        gui.setItem(SLOT_RESULT, MenuItems.withLore(this.altar.getResultItem(key),
                Component.text("Takes " + time + " to forge", NamedTextColor.GRAY),
                stay > 0
                        ? Component.text("You must stay within " + stay + " blocks until it is done", NamedTextColor.RED)
                        : Component.text("You can leave while it forges", NamedTextColor.GRAY)));

        int slot = FIRST_INGREDIENT;
        int ready = 0;
        for (AltarManager.Progress p : progress) {
            if (p.complete()) ready++;
            ItemStack icon = MenuItems.withLore(p.item(), Component.text(
                    (p.complete() ? "✔ " : "✖ ") + p.have() + " / " + p.need(),
                    p.complete() ? NamedTextColor.GREEN : NamedTextColor.RED));
            icon.setAmount(Math.clamp(p.need(), 1, icon.getMaxStackSize()));
            gui.setItem(slot++, icon);
        }

        if (ready == progress.size()) {
            gui.setItem(SLOT_BEGIN, MenuItems.icon(Material.LIME_CONCRETE,
                    Component.text("Begin Ritual", NamedTextColor.GREEN),
                    Component.text("Uses up the ingredients above", NamedTextColor.GRAY),
                    Component.text(stay > 0 ? "Leaving for over " + AltarManager.STAY_GRACE
                            + "s cancels it and returns them" : "They come back if it is cancelled", NamedTextColor.GRAY),
                    Component.text("Everyone will be told where this altar is", NamedTextColor.RED),
                    Component.text("Click to begin", NamedTextColor.YELLOW)));
        } else {
            gui.setItem(SLOT_BEGIN, MenuItems.icon(Material.RED_CONCRETE,
                    Component.text("Missing Ingredients", NamedTextColor.RED),
                    Component.text("You have " + ready + " of " + progress.size(), NamedTextColor.GRAY)));
        }
        player.openInventory(gui);
    }

    // LOWEST, like the recipe book, so the item-limit listener never counts these display copies.
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof Holder holder)) return;
        event.setCancelled(true);
        if (event.getRawSlot() != SLOT_BEGIN || !(event.getWhoClicked() instanceof Player player)) return;
        player.closeInventory();
        org.bukkit.Location loc = this.altar.getLocation(holder.key);
        // Everything is checked again: the inventory and the altar may have changed since opening.
        if (loc != null) this.altar.tryStartRitual(player, loc);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder(false) instanceof Holder) event.setCancelled(true);
    }
}
