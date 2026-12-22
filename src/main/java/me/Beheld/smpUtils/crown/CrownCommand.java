package me.Beheld.smpUtils.crown;

import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * {@code /crown} - the Crown's player-facing abilities, plus an admin spawn.
 *
 * <pre>
 * /crown coords          every player in the Nether, with coordinates and distance
 * /crown kit             the once-a-day tribute kit
 * /crown give [player]   spawn the Crown (op / smputils.crown.give)
 * </pre>
 *
 * <p><b>Only one Crown may exist.</b> {@code give} refuses while {@link CrownStore#crownExists()} is
 * set, so uniqueness is enforced by never creating a second rather than by deleting duplicates -
 * which would risk destroying a player's item on a false positive. If the Crown was genuinely
 * destroyed (lava, void), {@code /crown give <player> force} overrides.</p>
 *
 * <p>{@code coords} and {@code kit} both check that the Crown is worn <b>at the moment the command
 * runs</b>, read live from the helmet slot rather than from any cached wearer state - so taking the
 * Crown off and running the command immediately does not work.</p>
 *
 * <p>Nether sight is a command rather than a persistent sidebar or action-bar display on purpose: the
 * plugin already uses the action bar for combat and ability feedback, and a permanent overlay would
 * both fight that and clutter the screen.</p>
 */
public final class CrownCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("coords", "kit", "give");

    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final CrownListener listener;
    private final CrownStore kitStore;

    public CrownCommand(JavaPlugin plugin, ConfigManager config, CrownListener listener,
                        CrownStore kitStore) {
        this.plugin = plugin;
        this.config = config;
        this.listener = listener;
        this.kitStore = kitStore;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        try {
            if (!config.isCrownEnabled()) {
                sender.sendMessage(Component.text("The Crown is disabled on this server.", NamedTextColor.RED));
                return true;
            }
            if (args.length == 0) {
                usage(sender);
                return true;
            }
            switch (args[0].toLowerCase()) {
                case "coords" -> coords(sender);
                case "kit" -> kit(sender);
                case "give" -> give(sender, args);
                default -> usage(sender);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Crown (command " + (args.length > 0 ? args[0] : "?") + ") failed for "
                    + sender.getName() + ": " + e);
            sender.sendMessage(Component.text("Something went wrong running that. Tell an admin.",
                    NamedTextColor.RED));
        }
        return true;
    }

    private void usage(CommandSender sender) {
        sender.sendMessage(Component.text(Crown.DISPLAY_NAME, NamedTextColor.GOLD, TextDecoration.BOLD));
        sender.sendMessage(Component.text("/crown coords", NamedTextColor.YELLOW)
                .append(Component.text(" - players in the Nether (while worn, in the Nether)",
                        NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/crown kit", NamedTextColor.YELLOW)
                .append(Component.text(" - the tribute kit, once every "
                        + config.getCrownKitCooldownHours() + "h", NamedTextColor.GRAY)));
        if (sender.isOp() || sender.hasPermission("smputils.crown.give")) {
            sender.sendMessage(Component.text("/crown give [player] [force]", NamedTextColor.YELLOW)
                    .append(Component.text(" - spawn the Crown (only one may exist)",
                            NamedTextColor.GRAY)));
        }
    }

    /** The player running a wearer-only subcommand, or null with a message already sent. */
    private Player requireWearer(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only a player wearing the Crown can use that.",
                    NamedTextColor.RED));
            return null;
        }
        if (!listener.isWearing(player)) {
            player.sendMessage(Component.text("You must be wearing " + Crown.DISPLAY_NAME + " to do that.",
                    NamedTextColor.RED));
            return null;
        }
        return player;
    }

    // ═══════════════════════════════════════════════════════
    //  /crown coords
    // ═══════════════════════════════════════════════════════

    private void coords(CommandSender sender) {
        if (!config.isCrownNetherCoords()) {
            sender.sendMessage(Component.text("Nether sight is disabled on this server.", NamedTextColor.RED));
            return;
        }
        Player player = requireWearer(sender);
        if (player == null) return;

        if (player.getWorld().getEnvironment() != World.Environment.NETHER) {
            player.sendMessage(Component.text("Nether sight only works while you are in the Nether.",
                    NamedTextColor.RED));
            return;
        }

        // Specced as Nether-to-Nether: it reveals players in the Nether only, not everyone online.
        List<Player> targets = new ArrayList<>();
        for (Player other : plugin.getServer().getOnlinePlayers()) {
            if (other.getUniqueId().equals(player.getUniqueId())) continue;
            if (other.getWorld().getEnvironment() != World.Environment.NETHER) continue;
            targets.add(other);
        }

        if (targets.isEmpty()) {
            player.sendMessage(Component.text("Nobody else is in the Nether.", NamedTextColor.GRAY));
            return;
        }

        // Nearest first: in a chase that is the only ordering that matters.
        targets.sort(Comparator.comparingDouble(other -> sameWorldDistance(player, other)));

        player.sendMessage(Component.text("In the Nether (" + targets.size() + "):",
                NamedTextColor.GOLD, TextDecoration.BOLD));
        for (Player other : targets) {
            int x = other.getLocation().getBlockX();
            int y = other.getLocation().getBlockY();
            int z = other.getLocation().getBlockZ();
            Component line = Component.text("  " + other.getName(), NamedTextColor.YELLOW)
                    .append(Component.text(": " + x + ", " + y + ", " + z, NamedTextColor.WHITE));
            // Distance is only meaningful inside one world; players in a different Nether world
            // (a multiverse setup) still get listed, just without a misleading number.
            if (other.getWorld().equals(player.getWorld())) {
                line = line.append(Component.text(" (" + Math.round(sameWorldDistance(player, other))
                        + "m)", NamedTextColor.GRAY));
            } else {
                line = line.append(Component.text(" (" + other.getWorld().getName() + ")",
                        NamedTextColor.DARK_GRAY));
            }
            player.sendMessage(line);
        }
    }

    /** Distance within one world, or {@link Double#MAX_VALUE} across worlds so those sort last. */
    private double sameWorldDistance(Player from, Player to) {
        if (!from.getWorld().equals(to.getWorld())) return Double.MAX_VALUE;
        return from.getLocation().distance(to.getLocation());
    }

    // ═══════════════════════════════════════════════════════
    //  /crown kit
    // ═══════════════════════════════════════════════════════

    private void kit(CommandSender sender) {
        Player player = requireWearer(sender);
        if (player == null) return;

        List<ItemStack> items = config.getCrownKitItems();
        if (items.isEmpty()) {
            player.sendMessage(Component.text("The tribute kit is empty. Ask an admin to configure it.",
                    NamedTextColor.RED));
            return;
        }

        long cooldownMillis = config.getCrownKitCooldownHours() * 3600_000L;
        long remaining = kitStore.remainingMillis(player.getUniqueId(), cooldownMillis);
        if (remaining > 0) {
            player.sendMessage(Component.text("You have already claimed your tribute. ",
                    NamedTextColor.RED)
                    .append(Component.text(CrownStore.formatRemaining(remaining), NamedTextColor.YELLOW))
                    .append(Component.text(" remaining.", NamedTextColor.RED)));
            return;
        }

        // Checked up front rather than dropping the overflow on the floor: a kit that half-lands and
        // half-scatters, having consumed the 24-hour claim, is worse than a refusal.
        if (freeSlots(player) < items.size()) {
            player.sendMessage(Component.text("You need " + items.size()
                    + " free inventory slots to claim your tribute.", NamedTextColor.RED));
            return;
        }

        for (ItemStack template : items) {
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(template.clone());
            // Belt and braces: the slot check above should make this unreachable, but a stack that
            // cannot merge as predicted must not vanish.
            for (ItemStack leftover : overflow.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover);
            }
        }
        kitStore.recordClaim(player.getUniqueId());
        player.sendMessage(Component.text("Tribute claimed. Next one in "
                + config.getCrownKitCooldownHours() + "h.", NamedTextColor.GOLD));
    }

    private int freeSlots(Player player) {
        int free = 0;
        for (ItemStack item : player.getInventory().getStorageContents()) {
            if (item == null || item.getType().isAir()) free++;
        }
        return free;
    }

    // ═══════════════════════════════════════════════════════
    //  /crown give
    // ═══════════════════════════════════════════════════════

    private void give(CommandSender sender, String[] args) {
        // ConsoleCommandSender.isOp() is always true, so this covers console and OP players.
        if (!sender.isOp() && !sender.hasPermission("smputils.crown.give")) {
            sender.sendMessage(Component.text("You don't have permission to do that.", NamedTextColor.RED));
            return;
        }

        // "force" may be the player argument (when giving to yourself) or follow it.
        boolean force = false;
        List<String> rest = new ArrayList<>();
        for (int i = 1; i < args.length; i++) {
            if (args[i].equalsIgnoreCase("force")) {
                force = true;
            } else {
                rest.add(args[i]);
            }
        }

        Player target;
        if (!rest.isEmpty()) {
            target = plugin.getServer().getPlayerExact(rest.get(0));
            if (target == null) {
                sender.sendMessage(Component.text("Player '" + rest.get(0) + "' is not online.",
                        NamedTextColor.RED));
                return;
            }
        } else if (sender instanceof Player self) {
            target = self;
        } else {
            sender.sendMessage(Component.text("Usage from console: /crown give <player> [force]",
                    NamedTextColor.RED));
            return;
        }

        // Uniqueness is enforced here, at the only point a Crown is ever created. Refusing to make a
        // second one is safe; going the other way and deleting a duplicate could destroy the real
        // Crown on a false positive, which is why that is not done.
        if (kitStore.crownExists() && !force) {
            sender.sendMessage(Component.text(Crown.DISPLAY_NAME + " already exists, and only one may.",
                    NamedTextColor.RED));
            sender.sendMessage(Component.text("If it was genuinely destroyed, run /crown give "
                    + target.getName() + " force.", NamedTextColor.GRAY));
            return;
        }

        Map<Integer, ItemStack> overflow = target.getInventory().addItem(Crown.create(plugin));
        for (ItemStack leftover : overflow.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), leftover);
        }
        target.sendMessage(Component.text("You have been given " + Crown.DISPLAY_NAME + ".",
                NamedTextColor.GOLD));
        if (sender != target) {
            sender.sendMessage(Component.text("Gave " + Crown.DISPLAY_NAME + " to ", NamedTextColor.GRAY)
                    .append(Component.text(target.getName(), NamedTextColor.YELLOW))
                    .append(Component.text(".", NamedTextColor.GRAY)));
        }
        kitStore.setCrownExists(true);
        if (force) {
            plugin.getLogger().warning(sender.getName() + " force-spawned " + Crown.DISPLAY_NAME
                    + " for " + target.getName() + ". If the previous one still exists, there are now two.");
        }
        // Even with the guard above, a duplicate can arrive by other routes (creative copy, an
        // inventory editor), so this still reports rather than assuming the guard was enough.
        listener.reportDuplicates();
    }

    // ═══════════════════════════════════════════════════════
    //  Tab completion
    // ═══════════════════════════════════════════════════════

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> matches = new ArrayList<>();
        boolean admin = sender.isOp() || sender.hasPermission("smputils.crown.give");

        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            for (String sub : SUBCOMMANDS) {
                if (sub.equals("give") && !admin) continue;
                if (sub.startsWith(prefix)) matches.add(sub);
            }
            return matches;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give") && admin) {
            String prefix = args[1].toLowerCase();
            for (Player online : plugin.getServer().getOnlinePlayers()) {
                if (online.getName().toLowerCase().startsWith(prefix)) matches.add(online.getName());
            }
            if ("force".startsWith(prefix)) matches.add("force");
            return matches;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give") && admin
                && "force".startsWith(args[2].toLowerCase())) {
            return List.of("force");
        }
        return Collections.emptyList();
    }
}
