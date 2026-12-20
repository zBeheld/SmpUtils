package me.Beheld.smpUtils.altar;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * /alter create — create an altar on the block you are looking at, forging the item in your hand,
 * then open its recipe editor. Also supports clear / clearall for management.
 */
public final class AlterCommand implements CommandExecutor, TabCompleter {
    private static final int REACH = 6;

    private final AltarManager altar;
    private final RecipeGuiListener recipeGui;

    public AlterCommand(AltarManager altar, RecipeGuiListener recipeGui) {
        this.altar = altar;
        this.recipeGui = recipeGui;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Players only.");
            return true;
        }
        if (!p.isOp()) {
            p.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        if (args.length == 0) {
            this.usage(p);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "create" -> {
                Block target = p.getTargetBlockExact(REACH);
                if (target == null) {
                    p.sendMessage(ChatColor.RED + "Look at the block you want to make an altar (within " + REACH + " blocks).");
                    return true;
                }
                Location loc = target.getLocation();
                if (this.altar.isRitualActive(loc)) {
                    p.sendMessage(ChatColor.RED + "You cannot modify an altar while a ritual is active.");
                    return true;
                }
                ItemStack inHand = p.getInventory().getItemInMainHand();
                if (inHand.getType().isAir()) {
                    p.sendMessage(ChatColor.RED + "Hold the item you want this altar to forge in your main hand.");
                    return true;
                }
                AltarManager.AltarKey key = this.altar.saveOrUpdateAltar(loc, inHand);
                if (key == null) {
                    p.sendMessage(ChatColor.RED + "Failed to create or update altar.");
                    return true;
                }
                p.sendMessage(ChatColor.GREEN + "Altar created at " + ChatColor.YELLOW + loc.getWorld().getName()
                        + ChatColor.GRAY + " " + ChatColor.YELLOW + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ()
                        + ChatColor.GRAY + " (recipe editor opened)");
                this.recipeGui.openRecipeEditor(p, key);
                return true;
            }
            case "clear" -> {
                Block target = p.getTargetBlockExact(REACH);
                if (target == null) {
                    p.sendMessage(ChatColor.RED + "Look at the altar block you want to clear (within " + REACH + " blocks).");
                    return true;
                }
                Location loc = target.getLocation();
                if (!this.altar.isAltarBlock(loc)) {
                    p.sendMessage(ChatColor.RED + "That block is not an altar.");
                    return true;
                }
                if (this.altar.isRitualActive(loc)) {
                    p.sendMessage(ChatColor.RED + "You cannot clear an altar while a ritual is active.");
                    return true;
                }
                this.altar.clearAltar(loc);
                p.sendMessage(ChatColor.GREEN + "Altar cleared at " + ChatColor.YELLOW + loc.getWorld().getName()
                        + ChatColor.GRAY + " " + ChatColor.YELLOW + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ());
                return true;
            }
            case "clearall" -> {
                int removed = this.altar.clearAllAltars();
                p.sendMessage(ChatColor.GREEN + "Cleared " + ChatColor.YELLOW + removed + ChatColor.GREEN + " altar(s).");
                return true;
            }
            default -> {
                this.usage(p);
                return true;
            }
        }
    }

    private void usage(Player p) {
        p.sendMessage(ChatColor.RED + "Usage: /alter create | /alter clear | /alter clearall");
        p.sendMessage(ChatColor.GRAY + "Set recipes via the Altars menu (Misc) in /smputils.");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (sender instanceof Player p && p.isOp() && args.length == 1) {
            String s = args[0].toLowerCase();
            for (String sub : List.of("create", "clear", "clearall")) {
                if (sub.startsWith(s)) {
                    out.add(sub);
                }
            }
        }
        return out;
    }
}
