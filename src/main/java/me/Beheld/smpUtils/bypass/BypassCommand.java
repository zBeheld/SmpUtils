package me.Beheld.smpUtils.bypass;

import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * {@code /bypass} - manages the roster of players excused from the plugin's restrictions.
 *
 * <pre>
 * /bypass add &lt;player&gt;      put a player on the list (all restriction groups)
 * /bypass remove &lt;player&gt;   take them off
 * /bypass list              who is listed
 * /bypass check [player]    what a player currently bypasses, and why
 * /bypass groups            the restriction groups and their permission nodes
 * </pre>
 *
 * <p>{@code add} accepts offline players so a roster can be set up before anyone logs in, resolving
 * them from the server's player cache. {@code check} is the troubleshooting command: it reports
 * whether the bypass came from the list or from a permission, and says plainly when the master toggle
 * is off and nothing is bypassing anything.</p>
 */
public final class BypassCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("add", "remove", "list", "check", "groups");

    private final ConfigManager config;
    private final BypassManager bypass;

    public BypassCommand(ConfigManager config, BypassManager bypass) {
        this.config = config;
        this.bypass = bypass;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("smputils.bypass.manage")) {
            sender.sendMessage(Component.text("You don't have permission to use this command.", NamedTextColor.RED));
            return true;
        }
        if (args.length == 0) {
            usage(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "add" -> add(sender, args);
            case "remove" -> remove(sender, args);
            case "list" -> list(sender);
            case "check" -> check(sender, args);
            case "groups" -> groups(sender);
            default -> usage(sender);
        }
        return true;
    }

    private void usage(CommandSender sender) {
        sender.sendMessage(Component.text("Restriction bypass", NamedTextColor.GOLD, TextDecoration.BOLD));
        sender.sendMessage(Component.text("/bypass add <player>", NamedTextColor.YELLOW)
                .append(Component.text(" - excuse them from every restriction", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bypass remove <player>", NamedTextColor.YELLOW)
                .append(Component.text(" - put them back under the rules", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bypass list", NamedTextColor.YELLOW)
                .append(Component.text(" - who is currently listed", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bypass check [player]", NamedTextColor.YELLOW)
                .append(Component.text(" - what they bypass, and why", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("/bypass groups", NamedTextColor.YELLOW)
                .append(Component.text(" - restriction groups & permission nodes", NamedTextColor.GRAY)));
        if (!config.isBypassEnabled()) {
            sender.sendMessage(Component.text("Note: bypassing is switched OFF in /smputils, so nobody is "
                    + "being excused right now.", NamedTextColor.RED));
        }
    }

    private void add(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /bypass add <player>", NamedTextColor.RED));
            return;
        }
        OfflinePlayer target = resolve(args[1]);
        if (target == null) {
            sender.sendMessage(Component.text("No player called '" + args[1]
                    + "' has been seen on this server.", NamedTextColor.RED));
            return;
        }
        String name = target.getName() != null ? target.getName() : args[1];
        if (!bypass.add(target.getUniqueId(), name)) {
            sender.sendMessage(Component.text(name + " is already on the bypass list.", NamedTextColor.YELLOW));
            return;
        }
        sender.sendMessage(Component.text(name, NamedTextColor.YELLOW)
                .append(Component.text(" now bypasses every restriction.", NamedTextColor.GREEN)));
        if (!config.isBypassEnabled()) {
            sender.sendMessage(Component.text("Bypassing is switched off in /smputils, so this has no "
                    + "effect until you turn it back on.", NamedTextColor.RED));
        }
    }

    private void remove(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /bypass remove <player>", NamedTextColor.RED));
            return;
        }
        OfflinePlayer target = resolve(args[1]);
        if (target == null) {
            sender.sendMessage(Component.text("No player called '" + args[1]
                    + "' has been seen on this server.", NamedTextColor.RED));
            return;
        }
        String name = target.getName() != null ? target.getName() : args[1];
        if (!bypass.remove(target.getUniqueId())) {
            sender.sendMessage(Component.text(name + " is not on the bypass list.", NamedTextColor.YELLOW));
            return;
        }
        sender.sendMessage(Component.text(name, NamedTextColor.YELLOW)
                .append(Component.text(" is back under the normal restrictions.", NamedTextColor.GREEN)));
    }

    private void list(CommandSender sender) {
        Map<UUID, String> listed = bypass.listed();
        if (listed.isEmpty()) {
            sender.sendMessage(Component.text("Nobody is on the bypass list.", NamedTextColor.YELLOW));
            sender.sendMessage(Component.text("Add someone with /bypass add <player>.", NamedTextColor.DARK_GRAY));
            return;
        }
        sender.sendMessage(Component.text("Bypass list (" + listed.size() + "):", NamedTextColor.GOLD));
        List<String> names = new ArrayList<>(listed.values());
        Collections.sort(names);
        for (String name : names) {
            sender.sendMessage(Component.text("  • " + name, NamedTextColor.YELLOW));
        }
        if (!config.isBypassEnabled()) {
            sender.sendMessage(Component.text("Bypassing is switched OFF, so none of these are in force.",
                    NamedTextColor.RED));
        }
    }

    /** The troubleshooting view: what is bypassed, and whether it came from the list or a permission. */
    private void check(CommandSender sender, String[] args) {
        Player target;
        if (args.length >= 2) {
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                // Permissions can only be read for an online player, so this needs them present.
                sender.sendMessage(Component.text("'" + args[1] + "' is not online. Permission-based "
                        + "bypasses can only be checked for online players.", NamedTextColor.RED));
                return;
            }
        } else if (sender instanceof Player self) {
            target = self;
        } else {
            sender.sendMessage(Component.text("Usage: /bypass check <player>", NamedTextColor.RED));
            return;
        }

        if (!config.isBypassEnabled()) {
            sender.sendMessage(Component.text("Bypassing is switched OFF in /smputils, so "
                    + target.getName() + " bypasses nothing.", NamedTextColor.RED));
            return;
        }

        boolean onList = bypass.isListed(target.getUniqueId());
        boolean wildcard = target.hasPermission("smputils.bypass");
        sender.sendMessage(Component.text(target.getName() + ":", NamedTextColor.GOLD));
        sender.sendMessage(Component.text("  On the bypass list: ", NamedTextColor.GRAY)
                .append(onList ? Component.text("yes", NamedTextColor.GREEN)
                               : Component.text("no", NamedTextColor.RED)));
        if (wildcard) {
            sender.sendMessage(Component.text("  Has smputils.bypass (everything)", NamedTextColor.GREEN));
        }

        for (BypassType type : BypassType.values()) {
            boolean has = bypass.has(target, type);
            String source = !has ? "" : onList ? " (list)" : wildcard ? " (smputils.bypass)" : " (permission)";
            sender.sendMessage(Component.text("  " + type.label() + ": ", NamedTextColor.GRAY)
                    .append(has ? Component.text("bypassed" + source, NamedTextColor.GREEN)
                                : Component.text("enforced", NamedTextColor.RED)));
        }
    }

    private void groups(CommandSender sender) {
        sender.sendMessage(Component.text("Restriction groups", NamedTextColor.GOLD, TextDecoration.BOLD));
        sender.sendMessage(Component.text("Listed players bypass all of these. Grant one node for a "
                + "narrower bypass:", NamedTextColor.DARK_GRAY));
        for (BypassType type : BypassType.values()) {
            sender.sendMessage(Component.text("  " + type.label(), NamedTextColor.YELLOW)
                    .append(Component.text(": " + type.permission(), NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("    " + type.description(), NamedTextColor.DARK_GRAY));
        }
    }

    /** Online first, then the offline cache, so a roster can be built before anyone logs in. */
    private OfflinePlayer resolve(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online;
        for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
            if (name.equalsIgnoreCase(offline.getName())) return offline;
        }
        return null;
    }

    // ── Tab completion ─────────────────────────────────────────

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("smputils.bypass.manage")) return Collections.emptyList();

        List<String> matches = new ArrayList<>();
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(prefix)) matches.add(sub);
            }
            return matches;
        }
        if (args.length != 2) return Collections.emptyList();

        String prefix = args[1].toLowerCase();
        if (args[0].equalsIgnoreCase("remove")) {
            // Only listed players can be removed, so suggest exactly those.
            for (String name : bypass.listed().values()) {
                if (name.toLowerCase().startsWith(prefix)) matches.add(name);
            }
        } else if (args[0].equalsIgnoreCase("add") || args[0].equalsIgnoreCase("check")) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online.getName().toLowerCase().startsWith(prefix)) matches.add(online.getName());
            }
        }
        return matches;
    }
}
