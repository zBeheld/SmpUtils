package me.Beheld.smpUtils.villagers;

import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * {@code /villager} - inspect, release and share claimed villagers - and {@code /villagertrust}, a
 * dedicated entry point for just the trust list.
 *
 * <p>Trust controls who may <b>pick up</b> your claimed villagers. Trading with a claimed villager is
 * open to everyone by default (see {@code villagers.allow-trading-others-villagers}).</p>
 *
 * <p>{@code unclaim} is a command rather than a second sneak-click because that gesture already
 * belongs to villager pickup; releasing on a gesture shared with pickup would be easy to trigger by
 * accident.</p>
 */
public final class VillagerCommand implements CommandExecutor, TabCompleter {

    private static final int REACH = 5;
    private static final List<String> SUBCOMMANDS = List.of("info", "unclaim", "trust", "untrust", "list");
    private static final List<String> TRUST_SUBCOMMANDS = List.of("add", "remove", "list");

    private final ConfigManager config;
    private final VillagerClaimManager claims;

    public VillagerCommand(ConfigManager config, VillagerClaimManager claims) {
        this.config = config;
        this.claims = claims;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("This command can only be used by players.", NamedTextColor.RED));
            return true;
        }
        if (!config.isVillagerClaimingEnabled()) {
            player.sendMessage(Component.text("Villager claiming is disabled.", NamedTextColor.RED));
            return true;
        }

        if (command.getName().equalsIgnoreCase("villagertrust")) {
            return trustCommand(player, args);
        }

        if (args.length == 0) {
            usage(player);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "info" -> info(player);
            case "unclaim" -> unclaim(player);
            case "list" -> list(player);
            case "trust" -> requireName(player, args, true);
            case "untrust" -> requireName(player, args, false);
            default -> usage(player);
        }
        return true;
    }

    private void usage(Player player) {
        player.sendMessage(Component.text("/villager info | unclaim | trust <player> | untrust <player> | list",
                NamedTextColor.YELLOW));
    }

    // ── /villagertrust ─────────────────────────────────────────

    /** {@code /villagertrust [add|remove|list] <player>}; a bare name is treated as "add". */
    private boolean trustCommand(Player player, String[] args) {
        if (args.length == 0) {
            player.sendMessage(Component.text("/villagertrust <player> | remove <player> | list",
                    NamedTextColor.YELLOW));
            player.sendMessage(Component.text("Trusted players can pick up your claimed villagers.",
                    NamedTextColor.DARK_GRAY));
            return true;
        }

        String first = args[0].toLowerCase();
        switch (first) {
            case "list" -> trustList(player);
            case "add" -> {
                if (args.length < 2) {
                    player.sendMessage(Component.text("Usage: /villagertrust add <player>", NamedTextColor.RED));
                } else {
                    changeTrust(player, args[1], true);
                }
            }
            case "remove", "untrust" -> {
                if (args.length < 2) {
                    player.sendMessage(Component.text("Usage: /villagertrust remove <player>", NamedTextColor.RED));
                } else {
                    changeTrust(player, args[1], false);
                }
            }
            // A bare name is the common case, so treat it as "add".
            default -> changeTrust(player, args[0], true);
        }
        return true;
    }

    private void trustList(Player player) {
        List<UUID> ids = claims.trustedBy(player.getUniqueId());
        if (ids.isEmpty()) {
            player.sendMessage(Component.text("You haven't trusted anyone.", NamedTextColor.GRAY));
            return;
        }
        List<String> names = new ArrayList<>();
        for (UUID id : ids) {
            String name = Bukkit.getOfflinePlayer(id).getName();
            names.add(name != null ? name : id.toString());
        }
        Collections.sort(names);
        player.sendMessage(Component.text("Trusted (" + names.size() + "): ", NamedTextColor.GRAY)
                .append(Component.text(String.join(", ", names), NamedTextColor.YELLOW)));
        player.sendMessage(Component.text("They can pick up your claimed villagers.", NamedTextColor.DARK_GRAY));
    }

    // ── /villager subcommands ──────────────────────────────────

    /** The claimable entity the player is looking at, or null (with a message sent). */
    private LivingEntity targetVillager(Player player) {
        Entity target = player.getTargetEntity(REACH);
        if (target == null || !VillagerClaimManager.isClaimable(target) || !(target instanceof LivingEntity villager)) {
            player.sendMessage(Component.text("Look at a villager within " + REACH + " blocks.", NamedTextColor.RED));
            return null;
        }
        return villager;
    }

    private void info(Player player) {
        LivingEntity villager = targetVillager(player);
        if (villager == null) return;
        if (!claims.hasOwner(villager)) {
            player.sendMessage(Component.text("That villager is unclaimed.", NamedTextColor.GRAY));
            return;
        }
        player.sendMessage(Component.text("Owned by ", NamedTextColor.GRAY)
                .append(Component.text(claims.getOwnerName(villager), NamedTextColor.YELLOW))
                .append(Component.text(claims.isOwner(villager, player) ? " (you)" : "", NamedTextColor.GRAY)));
    }

    private void unclaim(Player player) {
        LivingEntity villager = targetVillager(player);
        if (villager == null) return;
        if (!claims.hasOwner(villager)) {
            player.sendMessage(Component.text("That villager is already unclaimed.", NamedTextColor.GRAY));
            return;
        }
        if (!claims.isOwner(villager, player)) {
            player.sendMessage(Component.text("That villager belongs to ", NamedTextColor.RED)
                    .append(Component.text(claims.getOwnerName(villager), NamedTextColor.YELLOW))
                    .append(Component.text(".", NamedTextColor.RED)));
            return;
        }
        claims.removeOwner(villager);
        player.sendMessage(Component.text("Released this villager.", NamedTextColor.GREEN));
    }

    private void list(Player player) {
        int count = claims.countClaimsInLoadedChunks(player);
        player.sendMessage(Component.text("You have ", NamedTextColor.GRAY)
                .append(Component.text(count + " claimed villager" + (count == 1 ? "" : "s"), NamedTextColor.GOLD))
                .append(Component.text(" in loaded chunks.", NamedTextColor.GRAY)));
        player.sendMessage(Component.text("Villagers in unloaded chunks can't be counted, so the real",
                NamedTextColor.DARK_GRAY));
        player.sendMessage(Component.text("total may be higher.", NamedTextColor.DARK_GRAY));
    }

    private void requireName(Player player, String[] args, boolean add) {
        if (args.length < 2) {
            player.sendMessage(Component.text("Usage: /villager " + (add ? "trust" : "untrust") + " <player>",
                    NamedTextColor.RED));
            return;
        }
        changeTrust(player, args[1], add);
    }

    private void changeTrust(Player player, String targetName, boolean add) {
        OfflinePlayer target = resolve(targetName);
        if (target == null) {
            player.sendMessage(Component.text("No player called '" + targetName + "' has been seen here.",
                    NamedTextColor.RED));
            return;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(Component.text("You already own your villagers.", NamedTextColor.RED));
            return;
        }

        String name = target.getName() != null ? target.getName() : targetName;
        if (add) {
            if (claims.trust(player.getUniqueId(), target.getUniqueId())) {
                player.sendMessage(Component.text(name + " can now pick up your claimed villagers.",
                        NamedTextColor.GREEN));
            } else {
                player.sendMessage(Component.text(name + " is already trusted.", NamedTextColor.GRAY));
            }
        } else {
            if (claims.untrust(player.getUniqueId(), target.getUniqueId())) {
                player.sendMessage(Component.text(name + " can no longer pick up your claimed villagers.",
                        NamedTextColor.GREEN));
            } else {
                player.sendMessage(Component.text(name + " wasn't trusted.", NamedTextColor.GRAY));
            }
        }
    }

    /** Prefers an online player; falls back to a name the server has already seen. */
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
        boolean trustCommand = command.getName().equalsIgnoreCase("villagertrust");

        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            List<String> matches = new ArrayList<>();
            for (String sub : (trustCommand ? TRUST_SUBCOMMANDS : SUBCOMMANDS)) {
                if (sub.startsWith(prefix)) matches.add(sub);
            }
            // /villagertrust also accepts a bare player name in this position.
            if (trustCommand) addPlayerNames(sender, prefix, matches, true);
            return matches;
        }

        if (args.length == 2) {
            String verb = args[0].toLowerCase();
            boolean removing = verb.equals("remove") || verb.equals("untrust");
            boolean adding = verb.equals("add") || verb.equals("trust");
            if (removing || adding) {
                List<String> matches = new ArrayList<>();
                addPlayerNames(sender, args[1].toLowerCase(), matches, removing);
                return matches;
            }
        }
        return Collections.emptyList();
    }

    /** Online players, plus (when removing) the offline players currently trusted. */
    private void addPlayerNames(CommandSender sender, String prefix, List<String> matches, boolean includeTrusted) {
        if (includeTrusted && sender instanceof Player player) {
            for (UUID id : claims.trustedBy(player.getUniqueId())) {
                String name = Bukkit.getOfflinePlayer(id).getName();
                if (name != null && name.toLowerCase().startsWith(prefix) && !matches.contains(name)) {
                    matches.add(name);
                }
            }
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getName().toLowerCase().startsWith(prefix) && !matches.contains(online.getName())) {
                matches.add(online.getName());
            }
        }
    }
}
