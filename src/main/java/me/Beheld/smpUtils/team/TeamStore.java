package me.Beheld.smpUtils.team;

import me.Beheld.smpUtils.SmpUtils;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds every team in memory and persists them to {@code teams.yml}.
 *
 * <p>Changes made in one tick are coalesced into a single save: the YAML is built on the main thread
 * and written by an async task, to a temporary file that then replaces the real one, so a crash
 * mid-write cannot truncate the data.</p>
 */
public class TeamStore {

    private final SmpUtils plugin;
    private final Path file;
    private final Map<Integer, Team> teams = new ConcurrentHashMap<>();
    /** member -> team id; keeps the lookups done on every hit and chat message constant-time. */
    private final Map<UUID, Integer> byMember = new ConcurrentHashMap<>();
    private int nextId = 1;

    private boolean savePending;
    private long saveSequence;
    private long lastWritten;
    private final Object writeLock = new Object();

    public TeamStore(SmpUtils plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "teams.yml").toPath();
        load();
    }

    // ── Lookup ─────────────────────────────────────────────────

    public Collection<Team> all() {
        return Collections.unmodifiableCollection(teams.values());
    }

    public Team byId(int id) {
        return teams.get(id);
    }

    public Team of(UUID player) {
        Integer id = byMember.get(player);
        return id == null ? null : teams.get(id);
    }

    public Team byName(String name) {
        for (Team team : teams.values()) {
            if (team.name.equalsIgnoreCase(name)) return team;
        }
        return null;
    }

    // ── Mutation (main thread) ─────────────────────────────────

    Team create(String name) {
        Team team = new Team(nextId++, name);
        teams.put(team.id(), team);
        return team;
    }

    void putMember(Team team, UUID player, Team.Member member) {
        team.members.put(player, member);
        byMember.put(player, team.id());
    }

    void removeMember(Team team, UUID player) {
        team.members.remove(player);
        byMember.remove(player, team.id());
    }

    void delete(Team team) {
        teams.remove(team.id());
        for (UUID member : team.members.keySet()) byMember.remove(member, team.id());
        for (Team other : teams.values()) other.relations.remove(team.id());
    }

    // ── Persistence ────────────────────────────────────────────

    /** Queues a save for the next tick; repeated calls in one tick collapse into one write. */
    public void save() {
        if (savePending || !plugin.isEnabled()) return;
        savePending = true;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            savePending = false;
            String data = serialize();
            long sequence = ++saveSequence;
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> write(data, sequence));
        });
    }

    /** Synchronous save for shutdown. */
    public void saveNow() {
        write(serialize(), ++saveSequence);
    }

    private void write(String data, long sequence) {
        synchronized (writeLock) {
            if (sequence < lastWritten) return; // a newer snapshot already reached the disk
            try {
                Files.createDirectories(file.getParent());
                Path temp = file.resolveSibling("teams.yml.tmp");
                Files.writeString(temp, data, StandardCharsets.UTF_8);
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                lastWritten = sequence;
            } catch (IOException e) {
                plugin.getLogger().severe("Failed to save teams.yml: " + e.getMessage());
            }
        }
    }

    private String serialize() {
        YamlConfiguration out = new YamlConfiguration();
        out.set("next-id", nextId);
        for (Team team : teams.values()) {
            ConfigurationSection s = out.createSection("teams." + team.id());
            s.set("name", team.name);
            s.set("prefix", team.prefix);
            s.set("color", team.color.toString());
            s.set("motd", team.motd);
            s.set("friendly-fire", team.friendlyFire);
            s.set("balance", team.balance);
            s.set("size-override", team.sizeOverride);
            if (team.home != null) writePoint(s.createSection("home"), team.home);
            team.members.forEach((uuid, member) -> {
                s.set("members." + uuid + ".name", member.name());
                s.set("members." + uuid + ".role", member.role().name());
            });
            team.relations.forEach((other, relation) -> s.set("relations." + other, relation.name()));
            team.warps.forEach((name, point) -> writePoint(s.createSection("warps." + name), point));
            s.set("manager-permissions", team.managerPermissions.stream().map(Enum::name).sorted().toList());
            team.chest.forEach((slot, item) -> s.set("chest." + slot, item));
        }
        return out.saveToString();
    }

    private void load() {
        if (!Files.exists(file)) return;
        YamlConfiguration in = new YamlConfiguration();
        try {
            in.load(file.toFile());
        } catch (Exception e) {
            // Never carry on with an empty store over a file we could not read: the next save would
            // erase every team. Move it aside so it can be repaired.
            Path backup = file.resolveSibling("teams.yml.broken-" + System.currentTimeMillis());
            try {
                Files.move(file, backup);
            } catch (IOException moveFailed) {
                throw new IllegalStateException("teams.yml is unreadable and could not be backed up", moveFailed);
            }
            plugin.getLogger().severe("teams.yml could not be read and was moved to "
                    + backup.getFileName() + ": " + e.getMessage());
            return;
        }
        nextId = in.getInt("next-id", 1);
        ConfigurationSection root = in.getConfigurationSection("teams");
        if (root == null) return;
        for (String key : root.getKeys(false)) {
            try {
                readTeam(Integer.parseInt(key), root.getConfigurationSection(key));
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Skipped malformed team '" + key + "' in teams.yml: " + e.getMessage());
                backupOnce();
            }
        }
    }

    private boolean backedUp;

    /** A skipped team disappears from the file on the next save, so keep the original once. */
    private void backupOnce() {
        if (backedUp) return;
        backedUp = true;
        try {
            Files.copy(file, file.resolveSibling("teams.yml.backup-" + System.currentTimeMillis()));
        } catch (IOException e) {
            plugin.getLogger().warning("Could not back up teams.yml: " + e.getMessage());
        }
    }

    private void readTeam(int id, ConfigurationSection s) {
        Team team = new Team(id, java.util.Objects.requireNonNull(s.getString("name"), "no name"));
        team.prefix = s.getString("prefix");
        NamedTextColor color = NamedTextColor.NAMES.value(s.getString("color", "aqua"));
        if (color != null) team.color = color;
        team.motd = s.getString("motd");
        team.friendlyFire = s.getBoolean("friendly-fire");
        team.balance = Math.max(0.0, s.getDouble("balance"));
        team.sizeOverride = Math.max(0, s.getInt("size-override"));
        if (s.isConfigurationSection("home")) team.home = readPoint(s.getConfigurationSection("home"));

        for (String uuid : keys(s, "members")) {
            team.members.put(UUID.fromString(uuid), new Team.Member(
                    s.getString("members." + uuid + ".name", "unknown"),
                    Team.Role.valueOf(s.getString("members." + uuid + ".role", "MEMBER"))));
        }
        if (team.owner() == null) throw new IllegalArgumentException("no owner");
        for (String other : keys(s, "relations")) {
            team.relations.put(Integer.parseInt(other), Team.Relation.valueOf(s.getString("relations." + other)));
        }
        for (String warp : keys(s, "warps")) {
            team.warps.put(warp, readPoint(s.getConfigurationSection("warps." + warp)));
        }
        for (String permission : s.getStringList("manager-permissions")) {
            team.managerPermissions.add(Team.Permission.valueOf(permission));
        }
        for (String slot : keys(s, "chest")) {
            team.chest.put(Integer.parseInt(slot), s.getString("chest." + slot));
        }

        teams.put(id, team);
        nextId = Math.max(nextId, id + 1);
        for (UUID member : team.members.keySet()) byMember.put(member, id);
    }

    private static Collection<String> keys(ConfigurationSection s, String path) {
        ConfigurationSection child = s.getConfigurationSection(path);
        return child == null ? Collections.emptySet() : child.getKeys(false);
    }

    private static void writePoint(ConfigurationSection s, Team.Point p) {
        s.set("world", p.world());
        s.set("x", p.x());
        s.set("y", p.y());
        s.set("z", p.z());
        s.set("yaw", (double) p.yaw());
        s.set("pitch", (double) p.pitch());
    }

    private static Team.Point readPoint(ConfigurationSection s) {
        return new Team.Point(s.getString("world"), s.getDouble("x"), s.getDouble("y"), s.getDouble("z"),
                (float) s.getDouble("yaw"), (float) s.getDouble("pitch"));
    }
}
