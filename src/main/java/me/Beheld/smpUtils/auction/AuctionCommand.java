package me.Beheld.smpUtils.auction;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.auction.gui.AuctionGuiManager;
import me.Beheld.smpUtils.auction.model.AuctionFilterCategory;
import me.Beheld.smpUtils.auction.model.PlayerPreference;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Handles {@code /ah} (alias {@code /auction}): open the browser, list the held item with
 * {@code /ah sell <price>}, or jump to your own listings with {@code /ah cancel}.
 */
public class AuctionCommand implements CommandExecutor, TabCompleter {

    private final ConfigManager configManager;
    private final AuctionService service;
    private final AuctionGuiManager guiManager;

    public AuctionCommand(ConfigManager configManager, AuctionService service, AuctionGuiManager guiManager) {
        this.configManager = configManager;
        this.service = service;
        this.guiManager = guiManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players can use the auction house.", NamedTextColor.RED));
            return true;
        }
        if (!configManager.isAuctionHouseEnabled()) {
            player.sendMessage(Component.text("The auction house is currently disabled.", NamedTextColor.RED));
            return true;
        }
        if (!player.hasPermission("smputils.auction.use")) {
            player.sendMessage(Component.text("You don't have permission to use the auction house.", NamedTextColor.RED));
            return true;
        }

        if (args.length == 0) {
            guiManager.openBrowse(player);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "sell" -> handleSell(player, args);
            case "cancel", "items" -> guiManager.openYourItems(player);
            default -> guiManager.openBrowse(player);
        }
        return true;
    }

    private void handleSell(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(Component.text("Usage: /ah sell <price>", NamedTextColor.RED));
            return;
        }
        double price;
        try {
            price = Double.parseDouble(args[1]);
        } catch (NumberFormatException e) {
            player.sendMessage(Component.text("Invalid price.", NamedTextColor.RED));
            return;
        }

        ItemStack inHand = player.getInventory().getItemInMainHand();
        if (inHand.getType() == Material.AIR) {
            player.sendMessage(Component.text("Hold the item you want to list.", NamedTextColor.RED));
            return;
        }
        // Reject over-limit before taking the item out of the player's hand.
        if (service.atListingLimit(player.getUniqueId())) {
            player.sendMessage(Component.text("You have reached your auction limit of "
                    + service.listingLimit() + " listings.", NamedTextColor.RED));
            return;
        }

        ItemStack item = inHand.clone();
        player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));

        PlayerPreference pref = service.store().preference(player.getUniqueId());
        if (pref.fastSell() && player.hasPermission("smputils.auction.fastsell")) {
            AuctionFilterCategory category = pref.lastCategory();
            int duration = pref.lastDurationHours();
            ActionResult result = service.createListing(player, item, price, duration, category);
            player.sendMessage(result.message());
        } else {
            guiManager.openSell(player, item, price);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String input = args[0].toLowerCase();
            return List.of("sell", "cancel", "items").stream().filter(o -> o.startsWith(input)).toList();
        }
        return List.of();
    }
}
