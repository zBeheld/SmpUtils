package me.Beheld.smpUtils.team;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.SmpUtils;
import me.Beheld.smpUtils.auction.ItemSerialization;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The shared team chests. While anybody has a chest open there is exactly one live inventory for that
 * team, shared by every viewer - two copies would let players duplicate items.
 *
 * <p>The inventories are ordinary chest-type ones, so the storage bans and the combat restocking rule
 * already apply to them without any code here.</p>
 */
public class TeamChests {

    static final class Holder implements InventoryHolder {
        private final Team team;
        private Inventory inventory;

        private Holder(Team team) {
            this.team = team;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final SmpUtils plugin;
    private final ConfigManager config;
    private final TeamStore store;
    private final Map<Integer, Inventory> live = new HashMap<>();

    public TeamChests(SmpUtils plugin, ConfigManager config, TeamStore store) {
        this.plugin = plugin;
        this.config = config;
        this.store = store;
    }

    void open(Player player, Team team) {
        Inventory inventory = live.get(team.id());
        if (inventory == null) {
            try {
                inventory = decode(team);
            } catch (RuntimeException e) {
                // Opening a partly-read chest would delete the unreadable items on close.
                plugin.getLogger().severe("Team chest of '" + team.name() + "' could not be read: " + e.getMessage());
                player.sendMessage(Component.text("The team chest could not be read; ask an admin to check the console.",
                        NamedTextColor.RED));
                return;
            }
            live.put(team.id(), inventory);
        }
        player.openInventory(inventory);
        releaseIfUnused(team, inventory); // the open may have been cancelled, e.g. by the combat rule
    }

    /** Rows come from the config, but never fewer than the stored items need, so none are lost. */
    private Inventory decode(Team team) {
        int slots = config.getTeamChestRows() * 9;
        for (int slot : team.chest.keySet()) slots = Math.max(slots, (slot / 9 + 1) * 9);
        Holder holder = new Holder(team);
        holder.inventory = Bukkit.createInventory(holder, Math.min(54, slots),
                Component.text("Team Chest: " + team.name(), NamedTextColor.DARK_AQUA));
        team.chest.forEach((slot, item) -> holder.inventory.setItem(slot, ItemSerialization.deserialize(item)));
        return holder.inventory;
    }

    private void encode(Team team, Inventory inventory) {
        team.chest.clear();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && !item.isEmpty()) team.chest.put(slot, ItemSerialization.serialize(item));
        }
    }

    void onClose(Holder holder) {
        if (live.get(holder.team.id()) != holder.inventory) return; // disbanded meanwhile
        encode(holder.team, holder.inventory);
        store.save();
        releaseIfUnused(holder.team, holder.inventory);
    }

    /**
     * Dropped a tick later, never inside the close event: re-opening the same chest closes the old
     * view first, and releasing it there would leave that player editing an orphaned copy.
     */
    private void releaseIfUnused(Team team, Inventory inventory) {
        if (!plugin.isEnabled()) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (inventory.getViewers().isEmpty()) live.remove(team.id(), inventory);
        });
    }

    void closeFor(Player player, Team team) {
        Inventory inventory = live.get(team.id());
        if (inventory != null && player.getOpenInventory().getTopInventory().equals(inventory)) {
            player.closeInventory();
        }
    }

    boolean hasItems(Team team) {
        Inventory inventory = live.get(team.id());
        return inventory == null ? !team.chest.isEmpty() : !inventory.isEmpty();
    }

    /** Empties the chest for a disband and returns what was in it. */
    List<ItemStack> takeAll(Team team) {
        Inventory inventory = live.get(team.id());
        if (inventory == null) inventory = decode(team);
        for (HumanEntity viewer : new ArrayList<>(inventory.getViewers())) viewer.closeInventory();
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack item : inventory.getContents()) {
            if (item != null && !item.isEmpty()) items.add(item);
        }
        inventory.clear();
        live.remove(team.id());
        team.chest.clear();
        return items;
    }

    /** Captures chests still open at shutdown; the store is saved right after. */
    public void flush() {
        live.forEach((id, inventory) -> {
            Team team = store.byId(id);
            if (team != null) encode(team, inventory);
            for (HumanEntity viewer : new ArrayList<>(inventory.getViewers())) viewer.closeInventory();
        });
        live.clear();
    }
}
