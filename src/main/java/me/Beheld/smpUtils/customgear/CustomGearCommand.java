package me.Beheld.smpUtils.customgear;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * {@code /customgear [player] [set|harness|pickaxe]} - gives the full custom "Leviathan" netherite
 * armour set (or one special item) to the sender, or to the named target. Op/console only, mirroring the plugin's other admin commands.
 */
public class CustomGearCommand implements org.bukkit.command.CommandExecutor, TabCompleter {

    private final JavaPlugin plugin;

    public CustomGearCommand(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // ConsoleCommandSender.isOp() is always true, so this covers console and OP players.
        if (!sender.isOp() && !sender.hasPermission("smputils.customgear")) {
            sender.sendMessage(Component.text("You don't have permission to use this command.", NamedTextColor.RED));
            return true;
        }

        Player target;
        if (args.length >= 1) {
            target = plugin.getServer().getPlayerExact(args[0]);
            if (target == null) {
                sender.sendMessage(Component.text("Player '" + args[0] + "' is not online.", NamedTextColor.RED));
                return true;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            sender.sendMessage(Component.text("Usage from console: /customgear <player>", NamedTextColor.RED));
            return true;
        }

        ItemStack[] items;
        String what;
        switch (args.length < 2 ? "set" : args[1].toLowerCase()) {
            case "set" -> {
                items = CustomGear.createFullSet(plugin);
                what = "the Leviathan set";
            }
            case "harness" -> {
                items = new ItemStack[]{SpecialItem.GHAST_HARNESS.create(plugin)};
                what = "a Netherite Ghast Harness";
            }
            case "pickaxe" -> {
                items = new ItemStack[]{SpecialItem.AMETHYST_PICKAXE.create(plugin)};
                what = "an Amethyst Pickaxe";
            }
            default -> {
                sender.sendMessage(Component.text("Usage: /customgear [player] [set|harness|pickaxe]", NamedTextColor.RED));
                return true;
            }
        }
        for (ItemStack item : items) {
            giveOrDrop(target, item);
        }
        target.sendMessage(Component.text("You received " + what + "!", NamedTextColor.AQUA));
        if (sender != target) {
            sender.sendMessage(Component.text("Gave " + what + " to ", NamedTextColor.GRAY)
                    .append(Component.text(target.getName(), NamedTextColor.YELLOW))
                    .append(Component.text(".", NamedTextColor.GRAY)));
        }
        return true;
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(stack);
        for (ItemStack leftover : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if ((!sender.isOp() && !sender.hasPermission("smputils.customgear")) || args.length < 1 || args.length > 2) {
            return Collections.emptyList();
        }
        if (args.length == 2) {
            return List.of("set", "harness", "pickaxe").stream().filter(s -> s.startsWith(args[1].toLowerCase())).toList();
        }
        String prefix = args[0].toLowerCase();
        List<String> matches = new ArrayList<>();
        for (Player online : plugin.getServer().getOnlinePlayers()) {
            if (online.getName().toLowerCase().startsWith(prefix)) matches.add(online.getName());
        }
        return matches;
    }
}
