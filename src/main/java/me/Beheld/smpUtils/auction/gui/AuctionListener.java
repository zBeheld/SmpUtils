package me.Beheld.smpUtils.auction.gui;

import io.papermc.paper.event.player.AsyncChatEvent;
import me.Beheld.smpUtils.SmpUtils;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * Bridges Bukkit inventory and chat events into the auction menus.
 *
 * <p>Auction inventories are recognised by their {@link InventoryHolder} being an {@link AuctionGui}
 * - independent of the OP-gated admin GUI, which keys off titles - so non-op players can use the
 * auction house freely. All clicks/drags inside an auction inventory are cancelled to prevent item
 * insertion or duping; legitimate actions are dispatched to the menu's own click handler.</p>
 */
public class AuctionListener implements Listener {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final SmpUtils plugin;
    private final AuctionGuiManager manager;

    public AuctionListener(SmpUtils plugin, AuctionGuiManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof AuctionGui gui)) {
            return;
        }
        // Cancel every click while an auction menu is open - including shift-clicks from the player's
        // own inventory - so nothing can be inserted into or pulled out of the menu.
        event.setCancelled(true);
        if (event.getClickedInventory() == top) {
            gui.handleClick(player, event);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof AuctionGui) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        // If a sell menu is closed before the listing is confirmed, hand the item back so it isn't
        // lost. giveBack() is idempotent, so a close that follows confirm/cancel does nothing.
        if (event.getInventory().getHolder() instanceof SellGui sell) {
            sell.giveBack(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        // Drop the player's browse session and any pending search flag so a rejoin starts clean.
        manager.clear(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (!manager.isAwaitingSearch(player.getUniqueId())) {
            return;
        }
        // Consume the message and resume the browser on the main thread.
        event.setCancelled(true);
        String query = PLAIN.serialize(event.message());
        plugin.getServer().getScheduler().runTask(plugin, () -> manager.handleSearchInput(player, query));
    }
}
