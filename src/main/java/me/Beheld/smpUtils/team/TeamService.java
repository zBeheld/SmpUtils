package me.Beheld.smpUtils.team;

import me.Beheld.smpUtils.CombatManager;
import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.SmpUtils;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import me.Beheld.smpUtils.economy.EconomyManager;
import me.Beheld.smpUtils.team.Team.Permission;
import me.Beheld.smpUtils.team.Team.Relation;
import me.Beheld.smpUtils.team.Team.Role;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Every rule about teams. The {@code /team} command and the menus both go through here, so each
 * method re-checks membership, role and config itself instead of trusting what a menu showed when it
 * was opened. Methods report to the player directly and return whether anything changed.
 */
public class TeamService {

    public enum ChatMode { TEAM, ALLY }

    private record Invite(String inviter, long expiresAt) {
    }

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]+");
    private static final int MOTD_MAX_LENGTH = 100;

    private final SmpUtils plugin;
    private final ConfigManager config;
    private final TeamStore store;
    private final TeamChests chests;
    private final EconomyManager economy;
    private final CombatManager combat;
    private final BypassManager bypass;

    /** invited player -> team id -> invite. */
    private final Map<UUID, Map<Integer, Invite>> invites = new HashMap<>();
    private final Map<UUID, BukkitTask> teleports = new HashMap<>();
    private final Map<UUID, Long> teleportReadyAt = new HashMap<>();
    /** Read from the async chat event. */
    private final Map<UUID, ChatMode> chatModes = new ConcurrentHashMap<>();
    private final Set<UUID> spies = ConcurrentHashMap.newKeySet();

    public TeamService(SmpUtils plugin, ConfigManager config, TeamStore store, TeamChests chests,
                       EconomyManager economy, CombatManager combat, BypassManager bypass) {
        this.plugin = plugin;
        this.config = config;
        this.store = store;
        this.chests = chests;
        this.economy = economy;
        this.combat = combat;
        this.bypass = bypass;
    }

    // ── Queries ────────────────────────────────────────────────

    public Team teamOf(Player player) {
        return store.of(player.getUniqueId());
    }

    public Team byName(String name) {
        return store.byName(name);
    }

    public Team byId(int id) {
        return store.byId(id);
    }

    /** Largest first, then by name. */
    public List<Team> sorted() {
        List<Team> teams = new ArrayList<>(store.all());
        teams.sort(Comparator.comparingInt(Team::size).reversed()
                .thenComparing(Team::name, String.CASE_INSENSITIVE_ORDER));
        return teams;
    }

    public int maxSize(Team team) {
        return team.sizeOverride > 0 ? team.sizeOverride : config.getTeamMaxSize();
    }

    /** An alliance only counts once both teams have added each other. */
    public boolean allied(Team a, Team b) {
        return config.isTeamAlliesEnabled()
                && a.relations.get(b.id()) == Relation.ALLY && b.relations.get(a.id()) == Relation.ALLY;
    }

    public List<Team> related(Team team, Relation relation) {
        List<Team> result = new ArrayList<>();
        team.relations.forEach((id, r) -> {
            Team other = store.byId(id);
            if (r == relation && other != null) result.add(other);
        });
        result.sort(Comparator.comparing(Team::name, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    /** The bank needs the SmpUtils economy as well as its own toggle. */
    public boolean bankAvailable() {
        return config.isTeamBankEnabled() && config.isEconomyEnabled();
    }

    public String money(double amount) {
        return economy.format(amount);
    }

    /** Null when the hit is allowed, otherwise why it is not. */
    String protectionReason(Player attacker, Player victim) {
        if (!config.isTeamsEnabled()) return null;
        Team a = teamOf(attacker);
        Team b = teamOf(victim);
        if (a == null || b == null) return null;
        if (a == b) {
            return a.friendlyFire && config.isTeamFriendlyFireAllowed() ? null
                    : victim.getName() + " is on your team";
        }
        return allied(a, b) ? victim.getName() + " is an ally" : null;
    }

    // ── Creating and disbanding ────────────────────────────────

    public boolean create(Player player, String name) {
        if (!config.isTeamsEnabled()) return fail(player, "Teams are disabled on this server.");
        if (teamOf(player) != null) return fail(player, "You are already in a team.");
        if (!validName(player, name, null)) return false;
        double cost = config.isEconomyEnabled() ? config.getTeamCreateCost() : 0;
        if (cost > 0 && !economy.withdraw(player.getUniqueId(), cost)) {
            return fail(player, "Creating a team costs " + money(cost) + ".");
        }
        Team team = store.create(name);
        team.friendlyFire = config.isTeamDefaultFriendlyFire();
        team.managerPermissions.addAll(List.of(Permission.INVITE, Permission.HOME, Permission.WARPS));
        store.putMember(team, player.getUniqueId(), new Team.Member(player.getName(), Role.OWNER));
        invites.remove(player.getUniqueId());
        store.save();
        return ok(player, "Created team " + name + (cost > 0 ? " for " + money(cost) : "")
                + ". Invite players with /team invite.");
    }

    public boolean disband(Player player) {
        Team team = requireOwner(player);
        return team != null && disband(team, player, player);
    }

    /**
     * Removes a team for good. The bank goes to the owner and the chest contents to
     * {@code itemReceiver}, so neither is destroyed.
     *
     * @param itemReceiver may be null (console) only while the chest is empty
     */
    public boolean disband(Team team, Player itemReceiver, Audience actor) {
        if (store.byId(team.id()) != team) return fail(actor, "That team no longer exists.");
        if (itemReceiver == null && chests.hasItems(team)) {
            return fail(actor, "That team's chest still has items; disband it in-game so you receive them.");
        }
        List<ItemStack> items;
        try {
            items = chests.takeAll(team);
        } catch (RuntimeException e) {
            plugin.getLogger().severe("Team chest of '" + team.name + "' could not be read: " + e.getMessage());
            return fail(actor, "The team chest could not be read, so the team was not disbanded. Check the console.");
        }
        if (!items.isEmpty()) {
            itemReceiver.getInventory().addItem(items.toArray(ItemStack[]::new)).values()
                    .forEach(left -> itemReceiver.getWorld().dropItem(itemReceiver.getLocation(), left));
        }
        double bank = team.balance;
        team.balance = 0;
        if (bank > 0) economy.deposit(team.owner(), bank);

        team.broadcast(Component.text("Team " + team.name + " was disbanded.", NamedTextColor.RED));
        team.members.keySet().forEach(this::forgetMember);
        invites.values().forEach(byTeam -> byTeam.remove(team.id()));
        store.delete(team);
        store.save();
        return ok(actor, "Disbanded " + team.name + "."
                + (items.isEmpty() ? "" : " You received the items from the team chest.")
                + (bank > 0 ? " The bank (" + money(bank) + ") went to the owner." : ""));
    }

    // ── Invites and joining ────────────────────────────────────

    public boolean invite(Player player, String targetName) {
        Team team = require(player, Permission.INVITE);
        if (team == null) return false;
        Player target = Bukkit.getPlayerExact(targetName);
        // canSee keeps a vanished admin from being revealed by the reply
        if (target == null || !player.canSee(target)) return fail(player, "'" + targetName + "' is not online.");
        if (target.equals(player)) return fail(player, "You can't invite yourself.");
        if (teamOf(target) != null) return fail(player, target.getName() + " is already in a team.");
        if (isFull(team)) return fail(player, "Your team is full (" + maxSize(team) + ").");
        if (invitesFor(target).containsKey(team.id())) {
            return fail(player, target.getName() + " already has an invite from your team.");
        }
        int seconds = config.getTeamInviteExpirySeconds();
        invites.computeIfAbsent(target.getUniqueId(), k -> new LinkedHashMap<>())
                .put(team.id(), new Invite(player.getName(), System.currentTimeMillis() + seconds * 1000L));
        target.sendMessage(Component.text(player.getName() + " invited you to join ", NamedTextColor.GRAY)
                .append(team.display()).append(Component.text(". ", NamedTextColor.GRAY))
                .append(button("[Accept]", NamedTextColor.GREEN, "/team accept " + team.name))
                .append(Component.space())
                .append(button("[Deny]", NamedTextColor.RED, "/team deny " + team.name)));
        return ok(player, "Invited " + target.getName() + ". The invite lasts " + seconds + " seconds.");
    }

    private static Component button(String text, NamedTextColor color, String command) {
        return Component.text(text, color).clickEvent(ClickEvent.runCommand(command))
                .hoverEvent(Component.text(command, NamedTextColor.GRAY));
    }

    /** Live invites as team id -> inviter name. */
    public Map<Integer, String> invitesFor(Player player) {
        Map<Integer, Invite> mine = invites.get(player.getUniqueId());
        if (mine == null) return Map.of();
        long now = System.currentTimeMillis();
        mine.entrySet().removeIf(e -> e.getValue().expiresAt() < now || store.byId(e.getKey()) == null);
        Map<Integer, String> result = new LinkedHashMap<>();
        mine.forEach((id, invite) -> result.put(id, invite.inviter()));
        return result;
    }

    /** @param teamName null to answer the only pending invite */
    public boolean answerInvite(Player player, String teamName, boolean accept) {
        if (!config.isTeamsEnabled()) return fail(player, "Teams are disabled on this server.");
        Map<Integer, String> pending = invitesFor(player);
        Team team = null;
        if (teamName != null) {
            Team named = store.byName(teamName);
            if (named != null && pending.containsKey(named.id())) team = named;
        } else if (pending.size() == 1) {
            team = store.byId(pending.keySet().iterator().next());
        } else if (pending.size() > 1) {
            return fail(player, "You have several invites; add the team's name.");
        }
        if (team == null) {
            return fail(player, "You have no pending invite" + (teamName == null ? "." : " from that team."));
        }

        if (!accept) {
            invites.get(player.getUniqueId()).remove(team.id());
            Player inviter = Bukkit.getPlayerExact(pending.get(team.id()));
            if (inviter != null) fail(inviter, player.getName() + " declined your team invite.");
            return ok(player, "Declined the invite from " + team.name + ".");
        }
        if (teamOf(player) != null) return fail(player, "Leave your current team first.");
        // Checked again here: several invites can be out at once for the last free place.
        if (isFull(team)) return fail(player, team.name + " is full.");
        join(team, player);
        return true;
    }

    private boolean isFull(Team team) {
        return team.size() >= maxSize(team);
    }

    private void join(Team team, Player player) {
        store.putMember(team, player.getUniqueId(), new Team.Member(player.getName(), Role.MEMBER));
        invites.remove(player.getUniqueId());
        store.save();
        ok(player, "You joined " + team.name + ".");
        announce(team, player.getName() + " joined the team.");
        sendMotd(player, team);
    }

    /** Admin: puts a player straight into a team, ignoring invites and the size limit. */
    public boolean forceJoin(Audience actor, Player target, Team team) {
        if (teamOf(target) != null) return fail(actor, target.getName() + " is already in a team.");
        join(team, target);
        return ok(actor, "Added " + target.getName() + " to " + team.name + ".");
    }

    // ── Members ────────────────────────────────────────────────

    public boolean leave(Player player) {
        Team team = require(player);
        if (team == null) return false;
        if (team.roleOf(player.getUniqueId()) == Role.OWNER) {
            return fail(player, "You own this team: transfer it with /team transfer, or /team disband.");
        }
        removeMember(team, player.getUniqueId());
        announce(team, player.getName() + " left the team.");
        return ok(player, "You left " + team.name + ".");
    }

    public boolean kick(Player player, UUID target) {
        Team team = require(player, Permission.KICK);
        Team.Member member = subordinate(player, team, target);
        if (member == null) return false;
        removeMember(team, target);
        Player online = Bukkit.getPlayer(target);
        if (online != null) fail(online, "You were kicked from " + team.name + ".");
        ok(player, "Kicked " + member.name() + ".");
        announce(team, member.name() + " was kicked by " + player.getName() + ".");
        return true;
    }

    public boolean setManager(Player player, UUID target, boolean manager) {
        Team team = require(player, Permission.PROMOTE);
        Team.Member member = subordinate(player, team, target);
        if (member == null) return false;
        Role role = manager ? Role.MANAGER : Role.MEMBER;
        String label = role.label().toLowerCase();
        if (member.role() == role) return fail(player, member.name() + " is already a " + label + ".");
        store.putMember(team, target, new Team.Member(member.name(), role));
        store.save();
        team.broadcast(Component.text(member.name() + " is now a team " + label + ".", NamedTextColor.YELLOW));
        return true;
    }

    public boolean transfer(Player player, UUID target) {
        Team team = requireOwner(player);
        return team != null && transfer(player, team, target);
    }

    /** Hands a team over; the old owner stays on as a manager. */
    public boolean transfer(Audience actor, Team team, UUID target) {
        Team.Member member = target == null ? null : team.members.get(target);
        if (member == null) return fail(actor, "That player is not in the team.");
        if (member.role() == Role.OWNER) return fail(actor, member.name() + " already owns the team.");
        UUID old = team.owner();
        store.putMember(team, target, new Team.Member(member.name(), Role.OWNER));
        store.putMember(team, old, new Team.Member(team.members.get(old).name(), Role.MANAGER));
        store.save();
        team.broadcast(Component.text(member.name() + " now owns " + team.name + ".", NamedTextColor.GOLD));
        return true;
    }

    public UUID memberByName(Team team, String name) {
        for (Map.Entry<UUID, Team.Member> e : team.members.entrySet()) {
            if (e.getValue().name().equalsIgnoreCase(name)) return e.getKey();
        }
        return null;
    }

    /** The target, if {@code player} outranks them; otherwise explains and returns null. */
    private Team.Member subordinate(Player player, Team team, UUID target) {
        if (team == null) return null;
        Team.Member member = target == null ? null : team.members.get(target);
        if (member == null) {
            fail(player, "That player is not in your team.");
            return null;
        }
        if (member.role().compareTo(team.roleOf(player.getUniqueId())) >= 0) {
            fail(player, target.equals(player.getUniqueId())
                    ? "You can't do that to yourself." : member.name() + " is not below you in the team.");
            return null;
        }
        return member;
    }

    private void removeMember(Team team, UUID uuid) {
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) chests.closeFor(online, team);
        store.removeMember(team, uuid);
        forgetMember(uuid);
        store.save();
    }

    private void forgetMember(UUID uuid) {
        chatModes.remove(uuid);
        cancelTeleport(uuid, null);
    }

    // ── Appearance ─────────────────────────────────────────────

    public boolean rename(Player player, String name) {
        Team team = require(player, Permission.APPEARANCE);
        if (team == null || !validName(player, name, team)) return false;
        team.name = name;
        store.save();
        team.broadcast(Component.text("Your team is now called ", NamedTextColor.GRAY).append(team.display()));
        return true;
    }

    /** @param prefix null to clear */
    public boolean setPrefix(Player player, String prefix) {
        Team team = require(player, Permission.APPEARANCE);
        if (team == null) return false;
        if (prefix != null) {
            if (!NAME.matcher(prefix).matches()) {
                return fail(player, "Prefixes may only use letters, numbers and _.");
            }
            if (prefix.length() > config.getTeamPrefixMaxLength()) {
                return fail(player, "Prefixes can be at most " + config.getTeamPrefixMaxLength() + " characters.");
            }
            if (banned(prefix)) return fail(player, "That prefix is not allowed.");
            if (taken(prefix, team)) return fail(player, "Another team already uses that.");
        }
        team.prefix = prefix;
        store.save();
        sendTag(player, team);
        return true;
    }

    public boolean setColor(Player player, NamedTextColor color) {
        Team team = require(player, Permission.APPEARANCE);
        if (team == null) return false;
        team.color = color;
        store.save();
        sendTag(player, team);
        return true;
    }

    private void sendTag(Player player, Team team) {
        player.sendMessage(Component.text("Your team's tag is now ", NamedTextColor.GREEN).append(team.tag()));
    }

    /** @param motd null to clear */
    public boolean setMotd(Player player, String motd) {
        Team team = require(player, Permission.APPEARANCE);
        if (team == null) return false;
        if (motd != null && motd.length() > MOTD_MAX_LENGTH) {
            return fail(player, "Messages can be at most " + MOTD_MAX_LENGTH + " characters.");
        }
        team.motd = motd;
        store.save();
        return ok(player, motd == null ? "Team message cleared." : "Team message set.");
    }

    private void sendMotd(Player player, Team team) {
        String motd = team.motd;
        if (motd != null) {
            player.sendMessage(team.tag().append(Component.text(" " + motd, NamedTextColor.WHITE)));
        }
    }

    private boolean validName(Player player, String name, Team self) {
        int max = config.getTeamNameMaxLength();
        int min = Math.min(config.getTeamNameMinLength(), max);
        if (!NAME.matcher(name).matches()) {
            return fail(player, "Team names may only use letters, numbers and _.");
        }
        if (name.length() < min || name.length() > max) {
            return fail(player, "Team names must be " + min + "-" + max + " characters.");
        }
        if (banned(name)) return fail(player, "That name is not allowed.");
        if (taken(name, self)) return fail(player, "Another team already uses that name.");
        return true;
    }

    /** Names and prefixes share one namespace, so no team can pose as another in chat. */
    private boolean taken(String text, Team self) {
        for (Team other : store.all()) {
            if (other != self && (text.equalsIgnoreCase(other.name) || text.equalsIgnoreCase(other.prefix))) {
                return true;
            }
        }
        return false;
    }

    private boolean banned(String text) {
        return config.getTeamBannedNames().stream().anyMatch(text::equalsIgnoreCase);
    }

    // ── Settings ───────────────────────────────────────────────

    public boolean toggleFriendlyFire(Player player) {
        Team team = require(player, Permission.PVP);
        if (team == null) return false;
        if (!config.isTeamFriendlyFireAllowed()) return fail(player, "Friendly fire is disabled on this server.");
        team.friendlyFire = !team.friendlyFire;
        store.save();
        team.broadcast(Component.text("Friendly fire is now " + (team.friendlyFire ? "ON" : "OFF") + ".",
                team.friendlyFire ? NamedTextColor.RED : NamedTextColor.GREEN));
        return true;
    }

    public boolean togglePermission(Player player, Permission permission) {
        Team team = requireOwner(player);
        if (team == null) return false;
        boolean granted = team.managerPermissions.add(permission);
        if (!granted) team.managerPermissions.remove(permission);
        store.save();
        return true;
    }

    /** Admin: gives one team its own size limit; 0 returns it to the server-wide one. */
    public void setSizeOverride(Team team, int size) {
        team.sizeOverride = Math.clamp(size, 0, 100);
        store.save();
    }

    // ── Relations ──────────────────────────────────────────────

    public boolean addRelation(Player player, String otherName, Relation relation) {
        Team team = require(player, Permission.RELATIONS);
        if (team == null) return false;
        boolean ally = relation == Relation.ALLY;
        if (ally ? !config.isTeamAlliesEnabled() : !config.isTeamEnemiesEnabled()) {
            return fail(player, (ally ? "Allies" : "Enemies") + " are disabled on this server.");
        }
        Team other = store.byName(otherName);
        if (other == null) return fail(player, "There is no team called '" + otherName + "'.");
        if (other == team) return fail(player, "That's your own team.");
        if (team.relations.get(other.id()) == relation) {
            return fail(player, other.name + (ally ? " is already added as an ally." : " is already an enemy."));
        }
        int max = ally ? config.getTeamMaxAllies() : config.getTeamMaxEnemies();
        if (related(team, relation).size() >= max) {
            return fail(player, "Your team can have at most " + max + (ally ? " allies." : " enemies."));
        }
        team.relations.put(other.id(), relation);
        if (!ally) other.relations.remove(team.id(), Relation.ALLY);
        store.save();

        if (!ally) {
            team.broadcast(Component.text(other.name + " is now an enemy.", NamedTextColor.RED));
            other.broadcast(Component.text(team.name + " declared your team an enemy.", NamedTextColor.RED));
        } else if (allied(team, other)) {
            team.broadcast(Component.text("You are now allied with " + other.name + ".", NamedTextColor.GREEN));
            other.broadcast(Component.text("You are now allied with " + team.name + ".", NamedTextColor.GREEN));
        } else {
            ok(player, "Alliance offered to " + other.name + ". It takes effect once they add you back.");
            other.broadcast(Component.text(team.name + " wants to be allies. ", NamedTextColor.YELLOW)
                    .append(button("[Accept]", NamedTextColor.GREEN, "/team ally add " + team.name)));
        }
        return true;
    }

    public boolean removeRelation(Player player, String otherName, Relation relation) {
        Team team = require(player, Permission.RELATIONS);
        if (team == null) return false;
        Team other = store.byName(otherName);
        if (other == null || !team.relations.remove(other.id(), relation)) {
            return fail(player, "'" + otherName + "' is not on that list.");
        }
        if (relation == Relation.ALLY && other.relations.remove(team.id(), Relation.ALLY)) {
            other.broadcast(Component.text(team.name + " ended your alliance.", NamedTextColor.RED));
        }
        store.save();
        team.broadcast(Component.text(other.name + " is no longer an "
                + (relation == Relation.ALLY ? "ally." : "enemy."), NamedTextColor.YELLOW));
        return true;
    }

    // ── Home and warps ─────────────────────────────────────────

    public boolean setHome(Player player) {
        Team team = require(player, Permission.HOME);
        if (team == null) return false;
        if (!config.isTeamHomesEnabled()) return fail(player, "Team homes are disabled on this server.");
        team.home = Team.Point.of(player.getLocation());
        store.save();
        return ok(player, "Team home set.");
    }

    public boolean deleteHome(Player player) {
        Team team = require(player, Permission.HOME);
        if (team == null) return false;
        if (team.home == null) return fail(player, "Your team has no home.");
        team.home = null;
        store.save();
        return ok(player, "Team home removed.");
    }

    public boolean setWarp(Player player, String name) {
        Team team = require(player, Permission.WARPS);
        if (team == null) return false;
        if (!config.isTeamWarpsEnabled()) return fail(player, "Team warps are disabled on this server.");
        if (!NAME.matcher(name).matches() || name.length() > 16) {
            return fail(player, "Warp names may only use letters, numbers and _ (up to 16).");
        }
        if (!team.warps.containsKey(name) && team.warps.size() >= config.getTeamMaxWarps()) {
            return fail(player, "Your team can have at most " + config.getTeamMaxWarps() + " warps.");
        }
        team.warps.put(name, Team.Point.of(player.getLocation()));
        store.save();
        return ok(player, "Team warp '" + name + "' set.");
    }

    public boolean deleteWarp(Player player, String name) {
        Team team = require(player, Permission.WARPS);
        if (team == null) return false;
        if (team.warps.remove(name) == null) {
            return fail(player, "Your team has no warp called '" + name + "'.");
        }
        store.save();
        return ok(player, "Team warp '" + name + "' removed.");
    }

    public boolean home(Player player) {
        Team team = require(player);
        if (team == null) return false;
        if (!config.isTeamHomesEnabled()) return fail(player, "Team homes are disabled on this server.");
        if (team.home == null) return fail(player, "Your team has no home. Set one with /team sethome.");
        return teleport(player, team, team.home, "the team home");
    }

    public boolean warp(Player player, String name) {
        Team team = require(player);
        if (team == null) return false;
        if (!config.isTeamWarpsEnabled()) return fail(player, "Team warps are disabled on this server.");
        Team.Point point = team.warps.get(name);
        if (point == null) return fail(player, "Your team has no warp called '" + name + "'.");
        return teleport(player, team, point, "warp '" + name + "'");
    }

    private boolean teleport(Player player, Team team, Team.Point point, String what) {
        UUID uuid = player.getUniqueId();
        if (teleports.containsKey(uuid)) return fail(player, "You are already teleporting.");
        long wait = teleportReadyAt.getOrDefault(uuid, 0L) - System.currentTimeMillis();
        if (wait > 0 && !player.hasPermission("smputils.teams.nocooldown")) {
            return fail(player, "You can teleport again in " + (wait / 1000 + 1) + " seconds.");
        }
        if (!mayTeleport(player, point)) return false;

        int delay = config.getTeamTeleportDelay();
        if (delay == 0) {
            finishTeleport(player, point, what);
            return true;
        }
        Location start = player.getLocation();
        long finishAt = System.currentTimeMillis() + delay * 1000L;
        teleports.put(uuid, plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            Location now = player.getLocation();
            if (!now.getWorld().equals(start.getWorld()) || now.distanceSquared(start) > 0.5) {
                cancelTeleport(uuid, "Teleport cancelled because you moved.");
            } else if (System.currentTimeMillis() >= finishAt) {
                cancelTeleport(uuid, null);
                // The rules may have changed while they waited.
                if (config.isTeamsEnabled() && teamOf(player) == team && mayTeleport(player, point)) {
                    finishTeleport(player, point, what);
                }
            }
        }, 4L, 4L));
        return ok(player, "Teleporting to " + what + " in " + delay + " seconds. Don't move.");
    }

    private boolean mayTeleport(Player player, Team.Point point) {
        if (config.isTeamTeleportCombatBlocked() && combat.isInCombat(player)) {
            return fail(player, "You can't teleport while in combat.");
        }
        Location to = point.toLocation();
        if (to == null) return fail(player, "That location's world is not loaded.");
        // The dimension lock only listens for portals, so a home in a closed dimension is checked here.
        World.Environment env = to.getWorld().getEnvironment();
        boolean closed = (env == World.Environment.NETHER && !config.isNetherOpen())
                || (env == World.Environment.THE_END && !config.isEndOpen());
        if (closed && player.getWorld().getEnvironment() != env && !bypass.has(player, BypassType.DIMENSIONS)) {
            return fail(player, "That dimension is currently closed.");
        }
        return true;
    }

    private void finishTeleport(Player player, Team.Point point, String what) {
        player.teleportAsync(point.toLocation()).thenAccept(success -> {
            if (!success) {
                fail(player, "The teleport was blocked.");
                return;
            }
            teleportReadyAt.put(player.getUniqueId(),
                    System.currentTimeMillis() + config.getTeamTeleportCooldown() * 1000L);
            ok(player, "Teleported to " + what + ".");
        });
    }

    void cancelTeleport(UUID uuid, String reason) {
        BukkitTask task = teleports.remove(uuid);
        if (task == null) return;
        task.cancel();
        Player player = Bukkit.getPlayer(uuid);
        if (reason != null && player != null) fail(player, reason);
    }

    // ── Chest and bank ─────────────────────────────────────────

    public boolean openChest(Player player) {
        Team team = require(player);
        if (team == null) return false;
        if (!config.isTeamChestEnabled()) return fail(player, "Team chests are disabled on this server.");
        chests.open(player, team);
        return true;
    }

    public boolean deposit(Player player, String input) {
        Team team = requireBank(player);
        double amount = team == null ? 0 : parseMoney(player, input);
        if (amount <= 0) return false;
        double limit = config.getTeamBankLimit();
        if (limit > 0 && team.balance + amount > limit) {
            return fail(player, "The team bank holds at most " + money(limit) + ".");
        }
        if (!economy.withdraw(player.getUniqueId(), amount)) {
            return fail(player, "You don't have " + money(amount) + ".");
        }
        team.balance += amount;
        store.save();
        team.broadcast(Component.text(player.getName() + " deposited " + money(amount)
                + ". Bank: " + money(team.balance), NamedTextColor.GREEN));
        return true;
    }

    public boolean withdraw(Player player, String input) {
        Team team = requireBank(player);
        if (team == null) return false;
        if (!team.can(player.getUniqueId(), Permission.WITHDRAW)) {
            return fail(player, "Your team role doesn't allow that.");
        }
        double amount = parseMoney(player, input);
        if (amount <= 0) return false;
        if (amount > team.balance) return fail(player, "The team bank only has " + money(team.balance) + ".");
        team.balance -= amount;
        economy.deposit(player.getUniqueId(), amount);
        store.save();
        team.broadcast(Component.text(player.getName() + " withdrew " + money(amount)
                + ". Bank: " + money(team.balance), NamedTextColor.YELLOW));
        return true;
    }

    private Team requireBank(Player player) {
        Team team = require(player);
        if (team != null && !bankAvailable()) {
            fail(player, "Team banks are disabled on this server.");
            return null;
        }
        return team;
    }

    /** A positive amount in whole cents, or -1 after telling the player it is invalid. */
    private double parseMoney(Player player, String input) {
        try {
            double amount = Math.floor(Double.parseDouble(input.trim()) * 100 + 1e-6) / 100;
            if (amount > 0 && amount <= 1e12) return amount; // also rejects NaN and Infinity
        } catch (NumberFormatException ignored) {
            // reported below
        }
        fail(player, "'" + input + "' is not a valid amount.");
        return -1;
    }

    // ── Chat ───────────────────────────────────────────────────

    public ChatMode chatMode(UUID player) {
        return chatModes.get(player);
    }

    public boolean toggleChat(Player player, ChatMode mode) {
        if (require(player) == null || !chatAllowed(player, mode)) return false;
        boolean on = chatModes.get(player.getUniqueId()) != mode;
        if (on) chatModes.put(player.getUniqueId(), mode);
        else chatModes.remove(player.getUniqueId());
        return ok(player, "Your messages now go to "
                + (!on ? "public" : mode == ChatMode.TEAM ? "team" : "ally") + " chat.");
    }

    public boolean chat(Player player, ChatMode mode, Component message) {
        Team team = require(player);
        if (team == null || !chatAllowed(player, mode)) return false;
        boolean ally = mode == ChatMode.ALLY;
        Component line = Component.empty()
                .append(Component.text(ally ? "[Ally] " : "[Team] ",
                        ally ? NamedTextColor.LIGHT_PURPLE : NamedTextColor.AQUA))
                .append(ally ? team.tag().append(Component.space()) : Component.empty())
                .append(Component.text(player.getName() + ": ", NamedTextColor.GRAY))
                .append(Component.empty().color(NamedTextColor.WHITE).append(message));

        List<Player> readers = new ArrayList<>(team.online());
        if (ally) {
            for (Team other : related(team, Relation.ALLY)) {
                if (allied(team, other)) readers.addAll(other.online());
            }
        }
        readers.forEach(p -> p.sendMessage(line));

        Component copy = Component.text("[Spy: " + team.name + "] ", NamedTextColor.DARK_GRAY).append(line);
        for (UUID uuid : spies) {
            Player spy = Bukkit.getPlayer(uuid);
            if (spy != null && !readers.contains(spy)) spy.sendMessage(copy);
        }
        plugin.getServer().getConsoleSender().sendMessage(copy);
        return true;
    }

    private boolean chatAllowed(Player player, ChatMode mode) {
        if (config.isTeamChatEnabled() && (mode == ChatMode.TEAM || config.isTeamAlliesEnabled())) return true;
        chatModes.remove(player.getUniqueId());
        return fail(player, "That chat is disabled on this server.");
    }

    /** @return whether the player is spying after the call */
    public boolean toggleSpy(UUID player) {
        if (spies.remove(player)) return false;
        spies.add(player);
        return true;
    }

    // ── Lifecycle ──────────────────────────────────────────────

    void onJoin(Player player) {
        Team team = teamOf(player);
        if (team == null) return;
        Team.Member member = team.members.get(player.getUniqueId());
        if (!member.name().equals(player.getName())) {
            store.putMember(team, player.getUniqueId(), new Team.Member(player.getName(), member.role()));
            store.save();
        }
        if (config.isTeamsEnabled()) sendMotd(player, team);
    }

    void onQuit(UUID player) {
        cancelTeleport(player, null);
        invites.remove(player);
        chatModes.remove(player);
        spies.remove(player);
    }

    /** Called on plugin disable. */
    public void shutdown() {
        new ArrayList<>(teleports.keySet()).forEach(uuid -> cancelTeleport(uuid, null));
        chests.flush();
        store.saveNow();
    }

    // ── Helpers ────────────────────────────────────────────────

    private void announce(Team team, String message) {
        if (config.isTeamAnnounceMembership()) team.broadcast(Component.text(message, NamedTextColor.YELLOW));
    }

    private Team require(Player player) {
        if (!config.isTeamsEnabled()) {
            fail(player, "Teams are disabled on this server.");
            return null;
        }
        Team team = teamOf(player);
        if (team == null) fail(player, "You are not in a team.");
        return team;
    }

    private Team require(Player player, Permission permission) {
        Team team = require(player);
        if (team == null || team.can(player.getUniqueId(), permission)) return team;
        fail(player, "Your team role doesn't allow that.");
        return null;
    }

    private Team requireOwner(Player player) {
        Team team = require(player);
        if (team == null || team.roleOf(player.getUniqueId()) == Role.OWNER) return team;
        fail(player, "Only the team owner can do that.");
        return null;
    }

    private static boolean ok(Audience to, String message) {
        to.sendMessage(Component.text(message, NamedTextColor.GREEN));
        return true;
    }

    private static boolean fail(Audience to, String message) {
        to.sendMessage(Component.text(message, NamedTextColor.RED));
        return false;
    }
}
