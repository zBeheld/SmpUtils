package me.Beheld.smpUtils.team;

import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.team.Team.Relation;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

/** {@code /team}, {@code /teamchat} and {@code /allychat} for players, {@code /teamadmin} for staff. */
public class TeamCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("help", "create", "invite", "accept", "deny",
            "leave", "kick", "promote", "demote", "transfer", "disband", "info", "list", "home", "sethome",
            "delhome", "warp", "setwarp", "delwarp", "ally", "enemy", "pvp", "chest", "deposit", "withdraw",
            "rename", "prefix", "color", "motd", "chat", "allychat");
    private static final List<String> ADMIN_SUBCOMMANDS = List.of("setsize", "join", "transfer", "disband", "spy");

    private final ConfigManager config;
    private final TeamService service;
    private final TeamMenus menus;

    public TeamCommand(ConfigManager config, TeamService service, TeamMenus menus) {
        this.config = config;
        this.service = service;
        this.menus = menus;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (name.equals("teamadmin")) {
            admin(sender, args);
        } else if (!(sender instanceof Player player)) {
            error(sender, "Only players can use team commands. Try /teamadmin.");
        } else if (!config.isTeamsEnabled()) {
            error(player, "Teams are disabled on this server.");
        } else if (name.equals("teamchat")) {
            chat(player, TeamService.ChatMode.TEAM, args, 0);
        } else if (name.equals("allychat")) {
            chat(player, TeamService.ChatMode.ALLY, args, 0);
        } else if (args.length == 0) {
            menus.openMain(player);
        } else {
            team(player, args);
        }
        return true;
    }

    private void team(Player player, String[] args) {
        String sub = args[0].toLowerCase(Locale.ROOT);
        String arg = args.length > 1 ? args[1] : null;
        switch (sub) {
            // ── No argument, or an optional one ──
            case "accept", "join" -> service.answerInvite(player, arg, true);
            case "deny" -> service.answerInvite(player, arg, false);
            case "leave" -> service.leave(player);
            case "disband" -> {
                if ("confirm".equalsIgnoreCase(arg)) service.disband(player);
                else error(player, "This deletes your team for good. To go ahead: /team disband confirm");
            }
            case "info" -> info(player, arg);
            case "list" -> menus.openList(player, 0);
            case "home" -> service.home(player);
            case "sethome" -> service.setHome(player);
            case "delhome" -> service.deleteHome(player);
            case "pvp" -> service.toggleFriendlyFire(player);
            case "chest" -> service.openChest(player);
            case "chat" -> chat(player, TeamService.ChatMode.TEAM, args, 1);
            case "allychat" -> chat(player, TeamService.ChatMode.ALLY, args, 1);
            case "ally" -> relation(player, args, Relation.ALLY);
            case "enemy" -> relation(player, args, Relation.ENEMY);
            // ── Argument required ──
            case "create", "invite", "kick", "promote", "demote", "transfer", "warp", "setwarp", "delwarp",
                 "deposit", "withdraw", "rename", "prefix", "color", "motd" -> {
                if (arg == null) error(player, "Usage: /team " + sub + " " + usage(sub));
                else withArgument(player, sub, arg, args);
            }
            default -> help(player);
        }
    }

    private static String usage(String sub) {
        return switch (sub) {
            case "invite", "kick", "promote", "demote", "transfer" -> "<player>";
            case "deposit", "withdraw" -> "<amount>";
            case "prefix" -> "<prefix|clear>";
            case "color" -> "<colour, e.g. red or dark_aqua>";
            case "motd" -> "<message|clear>";
            default -> "<name>";
        };
    }

    private void withArgument(Player player, String sub, String arg, String[] args) {
        switch (sub) {
            case "create" -> service.create(player, arg);
            case "invite" -> service.invite(player, arg);
            case "kick" -> service.kick(player, member(player, arg));
            case "promote" -> service.setManager(player, member(player, arg), true);
            case "demote" -> service.setManager(player, member(player, arg), false);
            case "transfer" -> service.transfer(player, member(player, arg));
            case "warp" -> service.warp(player, arg);
            case "setwarp" -> service.setWarp(player, arg);
            case "delwarp" -> service.deleteWarp(player, arg);
            case "deposit" -> service.deposit(player, arg);
            case "withdraw" -> service.withdraw(player, arg);
            case "rename" -> service.rename(player, arg);
            case "prefix" -> service.setPrefix(player, arg.equalsIgnoreCase("clear") ? null : arg);
            case "color" -> {
                NamedTextColor color = NamedTextColor.NAMES.value(arg.toLowerCase(Locale.ROOT));
                if (color == null) error(player, "Unknown colour '" + arg + "'.");
                else service.setColor(player, color);
            }
            case "motd" -> {
                String motd = join(args, 1);
                service.setMotd(player, motd.equalsIgnoreCase("clear") ? null : motd);
            }
            default -> throw new IllegalArgumentException(sub);
        }
    }

    private void relation(Player player, String[] args, Relation relation) {
        String action = args.length < 3 ? "" : args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "add" -> service.addRelation(player, args[2], relation);
            case "remove" -> service.removeRelation(player, args[2], relation);
            default -> error(player, "Usage: /team " + args[0].toLowerCase(Locale.ROOT) + " <add|remove> <team>");
        }
    }

    private void chat(Player player, TeamService.ChatMode mode, String[] args, int from) {
        if (args.length <= from) service.toggleChat(player, mode);
        else service.chat(player, mode, Component.text(join(args, from)));
    }

    private void info(Player player, String name) {
        Team own = service.teamOf(player);
        Team team = name == null ? own : service.byName(name);
        Player named = name == null ? null : Bukkit.getPlayerExact(name);
        if (team == null && named != null) team = service.teamOf(named);
        if (team == null) {
            error(player, name == null ? "You are not in a team." : "No team found for '" + name + "'.");
            return;
        }
        player.sendMessage(Component.text("Team ", NamedTextColor.GRAY).append(team.display()));
        menus.describe(team, team == own).forEach(player::sendMessage);
        player.sendMessage(Component.text("Players: ", NamedTextColor.GRAY).append(Component.text(
                memberNames(team).stream().sorted(String.CASE_INSENSITIVE_ORDER).collect(Collectors.joining(", ")),
                NamedTextColor.WHITE)));
    }

    private void help(Player player) {
        player.sendMessage(Component.text("Team commands (or use the menu: /team)", NamedTextColor.AQUA));
        for (String line : List.of("create <name>, disband, rename, prefix, color, motd",
                "invite <player>, accept, deny, leave, kick, promote, demote, transfer",
                "home, sethome, delhome, warp, setwarp, delwarp",
                "ally add|remove <team>, enemy add|remove <team>, pvp",
                "chest, deposit <amount>, withdraw <amount>",
                "info [team|player], list, chat (/tc), allychat (/ac)")) {
            player.sendMessage(Component.text("/team ", NamedTextColor.DARK_GRAY)
                    .append(Component.text(line, NamedTextColor.GRAY)));
        }
    }

    // ── Admin ──────────────────────────────────────────────────

    private void admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("smputils.teams.admin")) {
            error(sender, "You don't have permission to use this command.");
            return;
        }
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("spy")) {
            if (sender instanceof Player player) {
                success(sender, "Team chat spying is now "
                        + (service.toggleSpy(player.getUniqueId()) ? "ON" : "OFF") + ".");
            } else {
                error(sender, "The console already sees team chat.");
            }
            return;
        }
        if (!ADMIN_SUBCOMMANDS.contains(sub) || args.length != (sub.equals("disband") ? 2 : 3)) {
            error(sender, "Usage: /teamadmin setsize <team> <1-100|default> | join <team> <player>"
                    + " | transfer <team> <member> | disband <team> | spy");
            return;
        }
        Team team = service.byName(args[1]);
        if (team == null) {
            error(sender, "There is no team called '" + args[1] + "'.");
            return;
        }
        switch (sub) {
            case "disband" -> service.disband(team, sender instanceof Player player ? player : null, sender);
            case "setsize" -> setSize(sender, team, args[2]);
            case "join" -> {
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) error(sender, "'" + args[2] + "' is not online.");
                else service.forceJoin(sender, target, team);
            }
            case "transfer" -> {
                if (service.transfer(sender, team, service.memberByName(team, args[2]))) {
                    success(sender, "Ownership of " + team.name() + " transferred.");
                }
            }
            default -> throw new IllegalArgumentException(sub);
        }
    }

    private void setSize(CommandSender sender, Team team, String input) {
        int size;
        try {
            size = input.equalsIgnoreCase("default") ? 0 : Integer.parseInt(input);
        } catch (NumberFormatException e) {
            size = -1;
        }
        if (size < 0 || size > 100 || (size == 0 && !input.equalsIgnoreCase("default"))) {
            error(sender, "The size must be 1-100, or 'default'.");
            return;
        }
        service.setSizeOverride(team, size);
        success(sender, team.name() + " can now have " + service.maxSize(team) + " members.");
    }

    // ── Tab completion ─────────────────────────────────────────

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        String typed = args[args.length - 1];
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (name.equals("teamadmin")) {
            if (!sender.hasPermission("smputils.teams.admin")) return List.of();
            if (args.length == 1) return matching(typed, ADMIN_SUBCOMMANDS);
            if (args.length == 2 && !sub.equals("spy")) return matching(typed, teamNames());
            if (args.length != 3) return List.of();
            return switch (sub) {
                case "setsize" -> matching(typed, List.of("default"));
                case "join" -> null; // null lets Bukkit suggest online players
                case "transfer" -> matching(typed, memberNames(service.byName(args[1])));
                default -> List.of();
            };
        }
        if (!name.equals("team") || !(sender instanceof Player player)) return List.of();
        if (args.length == 1) return matching(typed, SUBCOMMANDS);
        if (args.length == 3 && (sub.equals("ally") || sub.equals("enemy"))) return matching(typed, teamNames());
        if (args.length != 2) return List.of();

        Team team = service.teamOf(player);
        return switch (sub) {
            case "invite" -> null; // null lets Bukkit suggest online players
            case "accept", "deny" -> matching(typed, service.invitesFor(player).keySet().stream()
                    .map(id -> service.byId(id).name()).toList());
            case "kick", "promote", "demote", "transfer" -> matching(typed, memberNames(team));
            case "info" -> matching(typed, teamNames());
            case "warp", "delwarp" -> matching(typed, team == null ? List.of() : team.warps().keySet());
            case "ally", "enemy" -> matching(typed, List.of("add", "remove"));
            case "color" -> matching(typed, NamedTextColor.NAMES.keys());
            case "prefix", "motd" -> matching(typed, List.of("clear"));
            case "disband" -> matching(typed, List.of("confirm"));
            default -> List.of();
        };
    }

    private List<String> teamNames() {
        return service.sorted().stream().map(Team::name).toList();
    }

    private static List<String> memberNames(Team team) {
        return team == null ? List.of() : team.members().values().stream().map(Team.Member::name).toList();
    }

    private static List<String> matching(String typed, Collection<String> options) {
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (option.regionMatches(true, 0, typed, 0, typed.length())) result.add(option);
        }
        return result;
    }

    // ── Helpers ────────────────────────────────────────────────

    /** Null when the sender has no such teammate; the service explains that to the player. */
    private UUID member(Player player, String name) {
        Team team = service.teamOf(player);
        return team == null ? null : service.memberByName(team, name);
    }

    private static String join(String[] args, int from) {
        return String.join(" ", Arrays.copyOfRange(args, from, args.length));
    }

    private static void success(CommandSender sender, String message) {
        sender.sendMessage(Component.text(message, NamedTextColor.GREEN));
    }

    private static void error(CommandSender sender, String message) {
        sender.sendMessage(Component.text(message, NamedTextColor.RED));
    }
}
