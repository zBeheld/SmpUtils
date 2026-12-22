package me.Beheld.smpUtils.team;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One team. Mutated only on the main thread, through {@link TeamService}; the fields read while
 * formatting chat (name, prefix, colour, members) are volatile or concurrent because chat is async.
 */
public final class Team {

    public enum Role {
        MEMBER("Member"), MANAGER("Manager"), OWNER("Owner");

        private final String label;

        Role(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum Relation { ALLY, ENEMY }

    /** What the owner lets managers do. Owners can always do everything. */
    public enum Permission {
        INVITE("Invite Players"),
        KICK("Kick Members"),
        PROMOTE("Promote & Demote"),
        HOME("Set Team Home"),
        WARPS("Manage Warps"),
        PVP("Toggle Friendly Fire"),
        RELATIONS("Manage Allies & Enemies"),
        WITHDRAW("Withdraw From Bank"),
        APPEARANCE("Name, Prefix, Colour & Message");

        private final String label;

        Permission(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** A member's role plus their last known name, so offline members never need a profile lookup. */
    public record Member(String name, Role role) {
    }

    /** A saved position that survives its world being unloaded. */
    public record Point(String world, double x, double y, double z, float yaw, float pitch) {

        static Point of(Location l) {
            return new Point(l.getWorld().getName(), l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch());
        }

        /** Null when the world is not loaded. */
        Location toLocation() {
            World w = Bukkit.getWorld(world);
            return w == null ? null : new Location(w, x, y, z, yaw, pitch);
        }
    }

    private final int id;
    volatile String name;
    volatile String prefix;
    volatile NamedTextColor color = NamedTextColor.AQUA;
    volatile String motd;
    volatile boolean friendlyFire;
    double balance;
    /** Admin-set size cap for this team alone; 0 means the server-wide setting applies. */
    int sizeOverride;
    Point home;

    final Map<UUID, Member> members = new ConcurrentHashMap<>();
    final Map<Integer, Relation> relations = new ConcurrentHashMap<>();
    final Map<String, Point> warps = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    final Set<Permission> managerPermissions = ConcurrentHashMap.newKeySet();
    /** Shared chest contents as slot -> serialized item. Live inventories are owned by TeamChests. */
    final Map<Integer, String> chest = new TreeMap<>();

    Team(int id, String name) {
        this.id = id;
        this.name = name;
    }

    public int id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String prefix() {
        return prefix;
    }

    public NamedTextColor color() {
        return color;
    }

    public String motd() {
        return motd;
    }

    public boolean friendlyFire() {
        return friendlyFire;
    }

    public double balance() {
        return balance;
    }

    public int sizeOverride() {
        return sizeOverride;
    }

    public int size() {
        return members.size();
    }

    public Map<UUID, Member> members() {
        return Collections.unmodifiableMap(members);
    }

    public Map<String, Point> warps() {
        return Collections.unmodifiableMap(warps);
    }

    public boolean hasHome() {
        return home != null;
    }

    public boolean managersMay(Permission permission) {
        return managerPermissions.contains(permission);
    }

    public Role roleOf(UUID player) {
        Member member = members.get(player);
        return member == null ? null : member.role();
    }

    public boolean can(UUID player, Permission permission) {
        Role role = roleOf(player);
        return role == Role.OWNER || (role == Role.MANAGER && managerPermissions.contains(permission));
    }

    public UUID owner() {
        for (Map.Entry<UUID, Member> e : members.entrySet()) {
            if (e.getValue().role() == Role.OWNER) return e.getKey();
        }
        return null;
    }

    public String ownerName() {
        UUID owner = owner();
        return owner == null ? "nobody" : members.get(owner).name();
    }

    public List<Player> online() {
        List<Player> online = new ArrayList<>();
        for (UUID uuid : members.keySet()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) online.add(player);
        }
        return online;
    }

    public void broadcast(Component message) {
        online().forEach(p -> p.sendMessage(message));
    }

    public Component display() {
        return Component.text(name, color);
    }

    /** The bracketed chat tag: the prefix if the team set one, otherwise its name. */
    public Component tag() {
        String shown = prefix == null ? name : prefix;
        return Component.text("[", NamedTextColor.DARK_GRAY)
                .append(Component.text(shown, color))
                .append(Component.text("]", NamedTextColor.DARK_GRAY));
    }
}
