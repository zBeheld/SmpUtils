package me.Beheld.smpUtils.team;

import io.papermc.paper.event.player.AsyncChatEvent;
import me.Beheld.smpUtils.ConfigManager;
import me.Beheld.smpUtils.SmpUtils;
import me.Beheld.smpUtils.team.Team.Permission;
import me.Beheld.smpUtils.team.Team.Relation;
import me.Beheld.smpUtils.team.Team.Role;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * The player-facing {@code /team} menus. Unlike the op-only {@code /smputils} menus these are
 * recognised by their holder, not their title, so any player may use them safely. Buttons hold no
 * rules of their own: each one calls {@link TeamService}, which checks everything again.
 */
public class TeamMenus implements Listener {

    private static final int PAGE_SIZE = 45;

    /** One open menu: an inventory plus what each slot does. */
    private static final class Menu implements InventoryHolder {
        private final Inventory inventory;
        private final Map<Integer, Consumer<ClickType>> actions = new HashMap<>();

        private Menu(int rows, String title) {
            inventory = Bukkit.createInventory(this, rows * 9, Component.text(title, NamedTextColor.DARK_AQUA));
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }

        private void set(int slot, ItemStack item, Consumer<ClickType> action) {
            inventory.setItem(slot, item);
            if (action != null) actions.put(slot, action);
        }
    }

    private final SmpUtils plugin;
    private final ConfigManager config;
    private final TeamService service;
    /** Players being asked to type something in chat; read from the async chat event. */
    private final Map<UUID, Consumer<String>> prompts = new ConcurrentHashMap<>();

    public TeamMenus(SmpUtils plugin, ConfigManager config, TeamService service) {
        this.plugin = plugin;
        this.config = config;
        this.service = service;
    }

    // ── Main menu ──────────────────────────────────────────────

    public void openMain(Player player) {
        Team team = service.teamOf(player);
        if (team == null) openNoTeam(player);
        else openTeam(player, team);
    }

    private void openNoTeam(Player player) {
        Menu menu = new Menu(3, "Teams");
        double cost = config.isEconomyEnabled() ? config.getTeamCreateCost() : 0;
        menu.set(11, item(Material.LIME_BANNER, "Create a Team",
                        gray("Up to " + config.getTeamMaxSize() + " members"),
                        gray(cost > 0 ? "Costs " + service.money(cost) : "Free"),
                        yellow("Click, then type a name in chat")),
                click -> prompt(player, "Type a name for your team:", name -> service.create(player, name)));

        Map<Integer, String> invites = service.invitesFor(player);
        menu.set(13, item(Material.WRITABLE_BOOK, "Invites (" + invites.size() + ")",
                gray(invites.isEmpty() ? "Nobody has invited you yet" : "Click to answer them")),
                click -> openInvites(player));
        menu.set(15, item(Material.BOOKSHELF, "All Teams", yellow("Click to browse")),
                click -> openList(player, 0));
        show(player, menu);
    }

    private void openInvites(Player player) {
        Menu menu = new Menu(3, "Team Invites");
        int slot = 0;
        for (Map.Entry<Integer, String> invite : service.invitesFor(player).entrySet()) {
            if (slot >= 18) break;
            Team team = service.byId(invite.getKey());
            menu.set(slot++, item(Material.PAPER, team.name(),
                    gray("From " + invite.getValue()),
                    gray(team.size() + "/" + service.maxSize(team) + " members"),
                    yellow("Left-click: accept"), yellow("Right-click: deny")), click -> {
                service.answerInvite(player, team.name(), !click.isRightClick());
                openMain(player);
            });
        }
        back(menu, 22, () -> openMain(player));
        show(player, menu);
    }

    private void openTeam(Player player, Team team) {
        UUID uuid = player.getUniqueId();
        boolean owner = team.roleOf(uuid) == Role.OWNER;
        Menu menu = new Menu(5, "Team: " + team.name());

        menu.set(4, item(Material.NETHER_STAR, team.name(), describe(team, true).toArray(Component[]::new)), null);

        menu.set(19, item(Material.PLAYER_HEAD, "Members",
                gray(team.size() + "/" + service.maxSize(team)), yellow("Click to view and manage")),
                click -> openMembers(player));
        menu.set(20, item(Material.EMERALD, "Invite a Player", yellow("Click, then type their name in chat")),
                click -> prompt(player, "Type the name of the player to invite:",
                        name -> service.invite(player, name)));
        if (config.isTeamHomesEnabled()) {
            menu.set(21, item(Material.RED_BED, "Team Home",
                    gray(team.hasHome() ? "Set" : "Not set"),
                    yellow("Left-click: teleport"),
                    yellow("Right-click: set it here"),
                    yellow("Shift + right-click: remove it")), click -> {
                if (click == ClickType.SHIFT_RIGHT) {
                    service.deleteHome(player);
                    openMain(player);
                } else if (click.isRightClick()) {
                    service.setHome(player);
                    openMain(player);
                } else {
                    player.closeInventory();
                    service.home(player);
                }
            });
        }
        if (config.isTeamWarpsEnabled()) {
            menu.set(22, item(Material.ENDER_PEARL, "Warps",
                    gray(team.warps().size() + "/" + config.getTeamMaxWarps()), yellow("Click to open")),
                    click -> openWarps(player));
        }
        if (config.isTeamChestEnabled()) {
            menu.set(23, item(Material.ENDER_CHEST, "Team Chest",
                    gray("Shared by the whole team"), yellow("Click to open")), click -> service.openChest(player));
        }
        if (service.bankAvailable()) {
            menu.set(24, item(Material.GOLD_INGOT, "Team Bank",
                    gray("Balance: " + service.money(team.balance())),
                    yellow("Left-click: deposit"), yellow("Right-click: withdraw")), click -> {
                if (click.isRightClick()) {
                    prompt(player, "Type how much to withdraw:", amount -> service.withdraw(player, amount));
                } else {
                    prompt(player, "Type how much to deposit:", amount -> service.deposit(player, amount));
                }
            });
        }
        if (config.isTeamAlliesEnabled() || config.isTeamEnemiesEnabled()) {
            menu.set(25, item(Material.SHIELD, "Allies & Enemies", yellow("Click to open")),
                    click -> openRelations(player));
        }

        if (config.isTeamChatEnabled()) {
            boolean on = service.chatMode(uuid) == TeamService.ChatMode.TEAM;
            menu.set(28, item(Material.OAK_SIGN, "Team Chat", status(on), yellow("Click to toggle")), click -> {
                service.toggleChat(player, TeamService.ChatMode.TEAM);
                openMain(player);
            });
        }
        if (config.isTeamFriendlyFireAllowed()) {
            menu.set(29, item(Material.IRON_SWORD, "Friendly Fire",
                    status(team.friendlyFire()), yellow("Click to toggle")), click -> {
                service.toggleFriendlyFire(player);
                openMain(player);
            });
        }
        menu.set(30, item(Material.NAME_TAG, "Name & Prefix",
                gray("Prefix: " + (team.prefix() == null ? "none" : team.prefix())),
                yellow("Left-click: change the prefix"), yellow("Right-click: rename the team")), click -> {
            if (click.isRightClick()) {
                prompt(player, "Type the new team name:", name -> service.rename(player, name));
            } else {
                prompt(player, "Type the new prefix, or 'clear' to remove it:",
                        text -> service.setPrefix(player, text.equalsIgnoreCase("clear") ? null : text));
            }
        });
        menu.set(31, item(Material.CYAN_DYE, "Colour", yellow("Click to choose")), click -> openColors(player));
        menu.set(32, item(Material.WRITABLE_BOOK, "Team Message",
                gray(team.motd() == null ? "None" : team.motd()),
                gray("Shown to members when they join"), yellow("Click to change")),
                click -> prompt(player, "Type the team message, or 'clear' to remove it:",
                        text -> service.setMotd(player, text.equalsIgnoreCase("clear") ? null : text)));
        if (owner) {
            menu.set(33, item(Material.COMPARATOR, "Manager Permissions", yellow("Click to edit")),
                    click -> openPermissions(player));
        }
        menu.set(34, item(Material.BOOKSHELF, "All Teams", yellow("Click to browse")), click -> openList(player, 0));

        menu.set(40, item(Material.BARRIER, owner ? "Disband Team" : "Leave Team", yellow("Click to continue")),
                click -> confirm(player, owner ? "Disband " + team.name() + "?" : "Leave " + team.name() + "?", () -> {
                    if (owner) service.disband(player);
                    else service.leave(player);
                }));
        show(player, menu);
    }

    /** The summary lines shared by the menus and {@code /team info}. */
    public List<Component> describe(Team team, boolean insider) {
        List<Component> lines = new ArrayList<>();
        lines.add(gray("Owner: " + team.ownerName()));
        lines.add(gray("Members: " + team.size() + "/" + service.maxSize(team)));
        List<String> allies = service.related(team, Relation.ALLY).stream()
                .filter(other -> service.allied(team, other)).map(Team::name).toList();
        if (!allies.isEmpty()) lines.add(gray("Allies: " + String.join(", ", allies)));
        List<String> enemies = config.isTeamEnemiesEnabled()
                ? service.related(team, Relation.ENEMY).stream().map(Team::name).toList() : List.of();
        if (!enemies.isEmpty()) lines.add(gray("Enemies: " + String.join(", ", enemies)));
        if (insider && service.bankAvailable()) lines.add(gray("Bank: " + service.money(team.balance())));
        return lines;
    }

    // ── Members ────────────────────────────────────────────────

    private void openMembers(Player player) {
        Team team = service.teamOf(player);
        if (team == null) {
            openMain(player);
            return;
        }
        List<Map.Entry<UUID, Team.Member>> members = new ArrayList<>(team.members().entrySet());
        members.sort((a, b) -> {
            int byRole = b.getValue().role().compareTo(a.getValue().role());
            return byRole != 0 ? byRole : a.getValue().name().compareToIgnoreCase(b.getValue().name());
        });
        openMembers(player, members, 0);
    }

    private void openMembers(Player player, List<Map.Entry<UUID, Team.Member>> members, int page) {
        Menu menu = new Menu(6, "Team Members");
        paged(menu, members.size(), page, p -> openMembers(player, members, p), (slot, index) -> {
            UUID uuid = members.get(index).getKey();
            Team.Member member = members.get(index).getValue();
            menu.set(slot, head(uuid, member.name(), gray(member.role().label()),
                            gray(Bukkit.getPlayer(uuid) != null ? "Online" : "Offline"),
                            yellow("Click to manage")),
                    click -> openMember(player, uuid));
        });
        back(menu, 49, () -> openMain(player));
        show(player, menu);
    }

    private void openMember(Player player, UUID target) {
        Team team = service.teamOf(player);
        Team.Member member = team == null ? null : team.members().get(target);
        if (member == null) {
            openMembers(player);
            return;
        }
        Menu menu = new Menu(3, "Member: " + member.name());
        menu.set(4, head(target, member.name(), gray(member.role().label())), null);
        Role own = team.roleOf(player.getUniqueId());
        if (member.role().compareTo(own) < 0) {
            boolean promote = member.role() == Role.MEMBER;
            if (team.can(player.getUniqueId(), Permission.PROMOTE) && (promote || own == Role.OWNER)) {
                menu.set(11, item(promote ? Material.LIME_DYE : Material.GRAY_DYE,
                        promote ? "Promote to Manager" : "Demote to Member"), click -> {
                    service.setManager(player, target, promote);
                    openMember(player, target);
                });
            }
            if (team.can(player.getUniqueId(), Permission.KICK)) {
                menu.set(13, item(Material.IRON_BOOTS, "Kick"), click -> confirm(player,
                        "Kick " + member.name() + "?", () -> service.kick(player, target)));
            }
            if (own == Role.OWNER) {
                menu.set(15, item(Material.GOLDEN_HELMET, "Make Owner", gray("You become a manager")),
                        click -> confirm(player, "Give team to " + member.name() + "?",
                                () -> service.transfer(player, target)));
            }
        }
        back(menu, 22, () -> openMembers(player));
        show(player, menu);
    }

    // ── Warps, relations, permissions, colours ─────────────────

    private void openWarps(Player player) {
        Team team = service.teamOf(player);
        if (team == null) {
            openMain(player);
            return;
        }
        Menu menu = new Menu(4, "Team Warps");
        int slot = 0;
        for (Map.Entry<String, Team.Point> warp : team.warps().entrySet()) {
            if (slot >= 27) break;
            Team.Point at = warp.getValue();
            menu.set(slot++, item(Material.ENDER_PEARL, warp.getKey(),
                    gray(at.world() + "  " + (int) at.x() + ", " + (int) at.y() + ", " + (int) at.z()),
                    yellow("Left-click: teleport"), yellow("Shift + right-click: delete")), click -> {
                if (click == ClickType.SHIFT_RIGHT) {
                    service.deleteWarp(player, warp.getKey());
                    openWarps(player);
                } else if (click.isLeftClick()) {
                    player.closeInventory();
                    service.warp(player, warp.getKey());
                }
            });
        }
        menu.set(30, item(Material.LIME_DYE, "Add a Warp Here",
                gray(team.warps().size() + "/" + config.getTeamMaxWarps()),
                yellow("Click, then type a name in chat")),
                click -> prompt(player, "Type a name for the warp:", name -> service.setWarp(player, name)));
        back(menu, 32, () -> openMain(player));
        show(player, menu);
    }

    private void openRelations(Player player) {
        Team team = service.teamOf(player);
        if (team == null) {
            openMain(player);
            return;
        }
        Menu menu = new Menu(6, "Allies & Enemies");
        if (config.isTeamAlliesEnabled()) {
            menu.set(0, item(Material.LIME_DYE, "Add Ally",
                    gray(service.related(team, Relation.ALLY).size() + "/" + config.getTeamMaxAllies()),
                    gray("Both teams have to add each other"), yellow("Click, then type a team name")),
                    click -> prompt(player, "Type the name of the team to ally with:",
                            name -> service.addRelation(player, name, Relation.ALLY)));
            relationIcons(menu, player, team, Relation.ALLY, 1, 18);
        }
        if (config.isTeamEnemiesEnabled()) {
            menu.set(27, item(Material.RED_DYE, "Add Enemy",
                    gray(service.related(team, Relation.ENEMY).size() + "/" + config.getTeamMaxEnemies()),
                    yellow("Click, then type a team name")),
                    click -> prompt(player, "Type the name of the enemy team:",
                            name -> service.addRelation(player, name, Relation.ENEMY)));
            relationIcons(menu, player, team, Relation.ENEMY, 28, 45);
        }
        back(menu, 49, () -> openMain(player));
        show(player, menu);
    }

    private void relationIcons(Menu menu, Player player, Team team, Relation relation, int from, int to) {
        int slot = from;
        for (Team other : service.related(team, relation)) {
            if (slot >= to) break; // the rest stay reachable through /team ally|enemy
            boolean pending = relation == Relation.ALLY && !service.allied(team, other);
            menu.set(slot++, item(relation == Relation.ALLY ? Material.LIME_BANNER : Material.RED_BANNER, other.name(),
                    gray(relation == Relation.ENEMY ? "Enemy" : pending ? "Waiting for them to add you" : "Ally"),
                    yellow("Shift + right-click: remove")), click -> {
                if (click != ClickType.SHIFT_RIGHT) return;
                service.removeRelation(player, other.name(), relation);
                openRelations(player);
            });
        }
    }

    private void openPermissions(Player player) {
        Team team = service.teamOf(player);
        if (team == null) {
            openMain(player);
            return;
        }
        Menu menu = new Menu(3, "Manager Permissions");
        for (Permission permission : Permission.values()) {
            boolean on = team.managersMay(permission);
            menu.set(9 + permission.ordinal(), item(on ? Material.LIME_DYE : Material.GRAY_DYE, permission.label(),
                    status(on), yellow("Click to toggle")), click -> {
                service.togglePermission(player, permission);
                openPermissions(player);
            });
        }
        back(menu, 22, () -> openMain(player));
        show(player, menu);
    }

    /** "dark_aqua" -> "Dark Aqua". */
    private static String titleCase(NamedTextColor color) {
        StringBuilder out = new StringBuilder();
        for (String word : color.toString().split("_")) {
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    private void openColors(Player player) {
        Menu menu = new Menu(3, "Team Colour");
        int slot = 0;
        for (NamedTextColor color : NamedTextColor.NAMES.values()) {
            String name = titleCase(color);
            ItemStack icon = item(Material.PAPER, name, yellow("Click to use"));
            icon.editMeta(meta -> meta.displayName(Component.text(name, color, TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false)));
            menu.set(slot++, icon, click -> {
                service.setColor(player, color);
                openMain(player);
            });
        }
        back(menu, 22, () -> openMain(player));
        show(player, menu);
    }

    // ── Team list and confirmation ─────────────────────────────

    public void openList(Player player, int page) {
        List<Team> teams = service.sorted();
        Menu menu = new Menu(6, "All Teams");
        Team own = service.teamOf(player);
        paged(menu, teams.size(), page, p -> openList(player, p), (slot, index) -> {
            Team team = teams.get(index);
            menu.set(slot, item(team == own ? Material.LIME_BANNER : Material.WHITE_BANNER, team.name(),
                    describe(team, team == own).toArray(Component[]::new)), null);
        });
        back(menu, 49, () -> openMain(player));
        show(player, menu);
    }

    private void confirm(Player player, String question, Runnable action) {
        Menu menu = new Menu(3, question);
        menu.set(11, item(Material.LIME_CONCRETE, "Yes", gray(question)), click -> {
            player.closeInventory();
            action.run();
        });
        menu.set(15, item(Material.RED_CONCRETE, "No"), click -> openMain(player));
        show(player, menu);
    }

    private interface IconPlacer {
        void place(int slot, int index);
    }

    private void paged(Menu menu, int total, int requested, Consumer<Integer> open, IconPlacer placer) {
        int last = Math.max(0, (total - 1) / PAGE_SIZE);
        int page = Math.clamp(requested, 0, last);
        for (int i = page * PAGE_SIZE; i < Math.min(total, (page + 1) * PAGE_SIZE); i++) {
            placer.place(i - page * PAGE_SIZE, i);
        }
        if (page > 0) menu.set(45, item(Material.ARROW, "Previous Page"), click -> open.accept(page - 1));
        if (page < last) menu.set(53, item(Material.ARROW, "Next Page"), click -> open.accept(page + 1));
    }

    // ── Events ─────────────────────────────────────────────────

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Menu menu)) return;
        event.setCancelled(true); // also covers shift-clicks from the player's own inventory
        if (event.getClickedInventory() != menu.inventory) return;
        Consumer<ClickType> action = menu.actions.get(event.getSlot());
        if (action == null || !(event.getWhoClicked() instanceof Player player)) return;
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.4f, 1.0f);
        ClickType click = event.getClick();
        // Next tick: Bukkit forbids opening or closing inventories inside the click event.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && player.getOpenInventory().getTopInventory().equals(menu.inventory)) {
                action.accept(click);
            }
        });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Menu) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Consumer<String> handler = prompts.remove(player.getUniqueId());
        if (handler == null) return;
        event.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            if (text.equalsIgnoreCase("cancel")) {
                player.sendMessage(Component.text("Cancelled.", NamedTextColor.GRAY));
            } else {
                handler.accept(text);
            }
            if (config.isTeamsEnabled()) openMain(player);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        prompts.remove(event.getPlayer().getUniqueId());
    }

    private void prompt(Player player, String question, Consumer<String> handler) {
        prompts.put(player.getUniqueId(), handler);
        player.closeInventory();
        player.sendMessage(Component.text(question, NamedTextColor.AQUA)
                .append(Component.text(" (or 'cancel')", NamedTextColor.DARK_GRAY)));
    }

    // ── Item helpers ───────────────────────────────────────────

    private void show(Player player, Menu menu) {
        player.openInventory(menu.inventory);
    }

    private static void back(Menu menu, int slot, Runnable action) {
        menu.set(slot, item(Material.ARROW, "Back"), click -> action.run());
    }

    private static ItemStack item(Material material, String name, Component... lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.WHITE, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(Arrays.stream(lore).map(line -> line.decoration(TextDecoration.ITALIC, false)).toList());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        stack.setItemMeta(meta);
        return stack;
    }

    private static ItemStack head(UUID uuid, String name, Component... lore) {
        ItemStack stack = item(Material.PLAYER_HEAD, name, lore);
        stack.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(Bukkit.getOfflinePlayer(uuid)));
        return stack;
    }

    private static Component gray(String text) {
        return Component.text(text, NamedTextColor.GRAY);
    }

    private static Component yellow(String text) {
        return Component.text(text, NamedTextColor.YELLOW);
    }

    private static Component status(boolean on) {
        return Component.text(on ? "ON" : "OFF", on ? NamedTextColor.GREEN : NamedTextColor.RED);
    }
}
