package me.Beheld.smpUtils;

import me.Beheld.smpUtils.altar.AltarManager;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.bypass.BypassType;
import me.Beheld.smpUtils.altar.RecipeGuiListener;
import me.Beheld.smpUtils.listeners.VillagerRestockListener;
import me.Beheld.smpUtils.team.Team;
import me.Beheld.smpUtils.team.TeamService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionType;

import java.time.Duration;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;

public class GuiManager implements Listener {

    private static final String MAIN_GUI_TITLE = "SMP Utils";
    private static final String SUB_GUI_TITLE = "Manage: ";
    private static final String COOLDOWNS_GUI_TITLE = "Cooldowns";
    private static final String PVP_GUI_TITLE = "PvP";
    private static final String PVP_TIMER_GUI_TITLE = "Combat Timer";
    private static final String MISC_GUI_TITLE = "Misc";
    private static final String BYPASS_GUI_TITLE = "Bypass Players";
    private static final String TEAMS_GUI_TITLE = "Team Settings";
    private static final String TEAM_LIST_GUI_TITLE = "Manage Teams";
    private static final String TEAM_EDIT_GUI_TITLE = "Manage Team";
    private static final String START_GUI_TITLE = "Start Options";
    private static final String AFK_GUI_TITLE = "AFK Protection";
    private static final String LOCATOR_GUI_TITLE = "Locator Bar";
    private static final String RECIPES_GUI_TITLE = "Recipes";
    private static final String CUSTOM_RECIPES_GUI_TITLE = "Custom Recipes";
    private static final String CUSTOM_RECIPE_EDIT_GUI_TITLE = "Custom Recipe";
    private static final String NEW_PLAYER_GUI_TITLE = "New Player Settings";
    private static final String STARTER_KIT_GUI_TITLE = "Starter Kit";
    private static final String ALTARS_GUI_TITLE = "Altars";
    private static final String ALTAR_EDIT_GUI_TITLE = "Manage Altar";
    private static final String POTION_GUI_TITLE = "Potion Bans";
    private static final String MACE_GUI_TITLE = "Mace Settings";
    private static final String ENCHANT_GUI_TITLE = "Enchant Limits";
    private static final String TNT_GUI_TITLE = "TNT Minecarts";
    private static final String DAMAGE_GUI_TITLE = "Damage Limiters";
    private static final String NETHERITE_GUI_TITLE = "Ban Netherite";
    private static final String NETHERITE_CAT_GUI_PREFIX = "Netherite: ";
    private static final String ITEM_LIMITS_GUI_TITLE = "Item Limits";
    private static final String ITEM_LIMIT_ADD_GUI_TITLE = "Add Item Limit";
    private static final String ITEM_LIMIT_EDIT_GUI_PREFIX = "Limit: ";
    private static final String RITUALS_GUI_TITLE = "Item Rituals";
    private static final String RITUAL_ADD_GUI_TITLE = "Add Ritual";
    private static final String RITUAL_EDIT_GUI_PREFIX = "Ritual: ";
    private static final String STORAGE_BANS_GUI_TITLE = "Storage Bans";
    private static final String STORAGE_BAN_ADD_GUI_TITLE = "Add Storage Ban";
    private static final int MAIN_GUI_SIZE = 27; // 3 rows
    private static final int SUB_GUI_SIZE = 27;  // 3 rows
    private static final int COOLDOWNS_GUI_SIZE = 54; // 6 rows
    private static final int PVP_GUI_SIZE = 54; // 6 rows
    private static final int PVP_TIMER_GUI_SIZE = 27; // 3 rows
    private static final int MISC_GUI_SIZE = 54; // 6 rows
    private static final int BYPASS_GUI_SIZE = 54; // 6 rows
    private static final int TEAMS_GUI_SIZE = 54; // 6 rows
    private static final int TEAM_EDIT_GUI_SIZE = 27; // 3 rows
    private static final int ALTAR_EDIT_GUI_SIZE = 27; // 3 rows
    private static final int START_GUI_SIZE = 45; // 5 rows
    private static final int AFK_GUI_SIZE = 27; // 3 rows
    private static final int LOCATOR_GUI_SIZE = 27; // 3 rows
    private static final int RECIPES_GUI_SIZE = 27; // 3 rows
    private static final int CUSTOM_RECIPES_GUI_SIZE = 54; // 6 rows
    private static final int CUSTOM_RECIPE_EDIT_GUI_SIZE = 54; // 6 rows
    private static final int NEW_PLAYER_GUI_SIZE = 27; // 3 rows
    private static final int STARTER_KIT_GUI_SIZE = 27; // 3 rows of free-edit container space
    private static final int ALTARS_GUI_SIZE = 54; // 6 rows
    private static final int POTION_GUI_SIZE = 54; // 6 rows
    private static final int MACE_GUI_SIZE = 36; // 4 rows
    private static final int ENCHANT_GUI_SIZE = 54; // 6 rows
    private static final int TNT_GUI_SIZE = 27; // 3 rows
    private static final int DAMAGE_GUI_SIZE = 27; // 3 rows
    private static final int NETHERITE_GUI_SIZE = 27; // 3 rows
    private static final int ITEM_LIMITS_GUI_SIZE = 54; // 6 rows
    private static final int ITEM_LIMIT_ADD_GUI_SIZE = 27; // 3 rows
    private static final int ITEM_LIMIT_EDIT_GUI_SIZE = 27; // 3 rows
    private static final int RITUALS_GUI_SIZE = 54; // 6 rows
    private static final int RITUAL_ADD_GUI_SIZE = 27; // 3 rows
    private static final int RITUAL_EDIT_GUI_SIZE = 27; // 3 rows
    private static final int STORAGE_BANS_GUI_SIZE = 54; // 6 rows
    private static final int STORAGE_BAN_ADD_GUI_SIZE = 27; // 3 rows

    // Ritual edit-menu slots
    private static final int SLOT_RITUAL_ENABLED = 10;
    private static final int SLOT_RITUAL_DURATION = 12;
    private static final int SLOT_RITUAL_INFO = 13;
    private static final int SLOT_RITUAL_REMAINING = 14;
    private static final int SLOT_RITUAL_REMOVE = 16;

    private final ConfigManager configManager;
    private final CombatManager combatManager;

    // Track which GUI type each player has open
    private final Map<UUID, GuiType> openGuis = new HashMap<>();

    private enum GuiType { MAIN, SUB, SIMPLE_COOLDOWN, COOLDOWNS, PVP, PVP_TIMER, MISC, POTIONS, MACE, ENCHANT, NETHERITE, NETHERITE_CATEGORY, TNT, DAMAGE, ALTARS, START, AFK, ITEM_LIMITS, ITEM_LIMIT_ADD, ITEM_LIMIT_EDIT, RITUALS, RITUAL_ADD, RITUAL_EDIT, STORAGE_BANS, STORAGE_BAN_ADD, NEW_PLAYER, STARTER_KIT, LOCATOR, RECIPES, CUSTOM_RECIPES, CUSTOM_RECIPE_EDIT, BYPASS, TEAMS, TEAM_LIST, TEAM_EDIT, ALTAR_EDIT }

    // Per-player current netherite category being edited
    private final Map<UUID, String> netheriteCategory = new HashMap<>();
    // Custom recipe builder: the listed ids per viewer, and which id they are editing ("" = new).
    private final Map<UUID, List<String>> customRecipeEntries = new HashMap<>();
    private final Map<UUID, String> customRecipeEditing = new HashMap<>();

    // Track which item each player is managing in the sub-menu
    private final Map<UUID, TrackedItem> subEditors = new HashMap<>();

    // Track which single-value cooldown (shield / gapple) each player is managing in its sub-menu
    private final Map<UUID, SimpleCooldown> simpleEditors = new HashMap<>();

    // Track which cooldown (normal vs combat) is selected for editing per player
    private final Map<UUID, Boolean> selectedCombatCooldown = new HashMap<>();

    // Guard flag to prevent onInventoryClose from clearing state during GUI transitions
    private final Set<UUID> transitioning = new HashSet<>();

    // Combat timer cycle values
    private static final int[] COMBAT_TIMERS = {15, 20, 25, 30, 45, 60};

    // ── Main menu slots (3 category buttons, centered) ──
    private static final int SLOT_MAIN_COOLDOWNS = 11; // opens the Cooldowns sub-menu
    private static final int SLOT_MAIN_PVP = 13;       // opens the PvP sub-menu
    private static final int SLOT_MAIN_MISC = 15;      // opens the Misc sub-menu
    private static final int SLOT_MAIN_BYPASS = 10;    // opens the Bypass Players sub-menu
    private static final int SLOT_MAIN_TEAMS = 16;     // opens the Teams sub-menu

    // ── Teams sub-menu slots (the settings themselves carry their slot, see teamToggles()) ──
    private static final int SLOT_TEAMS_MANAGE = 13;
    private static final int SLOT_TEAM_LIST_PREV = 45;
    private static final int SLOT_TEAM_LIST_NEXT = 53;
    private static final int SLOT_ALTAR_RECIPE = 10;
    private static final int SLOT_ALTAR_TIME = 11;
    private static final int SLOT_ALTAR_REUSABLE = 12;
    private static final int SLOT_ALTAR_STAY = 13;
    private static final int SLOT_ALTAR_REMOVE = 16;
    private static final int SLOT_TEAM_EDIT_SIZE = 11;
    private static final int SLOT_TEAM_EDIT_RESET = 13;
    private static final int SLOT_TEAM_EDIT_DISBAND = 15;

    // ── Bypass Players sub-menu slots ──
    private static final int SLOT_BYPASS_TOGGLE = 49;  // master switch, on the bottom border

    // ── Cooldowns sub-menu slots (TrackedItems use their enum slots 20..24) ──
    private static final int SLOT_CD_SHIELD = 30;  // shield blocking delay
    private static final int SLOT_CD_GAPPLE = 32;  // enchanted golden apple cooldown

    // ── PvP sub-menu slots ──
    private static final int SLOT_PVP_DAMAGE = 20;    // opens the Damage Limiters sub-menu
    private static final int SLOT_PVP_ENCHANT = 21;   // opens the Enchant Limits sub-menu
    private static final int SLOT_PVP_TNT = 22;       // opens the TNT Minecarts sub-menu
    private static final int SLOT_PVP_MACE = 23;      // opens the Mace Settings sub-menu
    private static final int SLOT_PVP_POTIONS = 24;   // opens the Potion Bans sub-menu
    private static final int SLOT_PVP_TOGGLE = 29;    // toggles PvP
    private static final int SLOT_PVP_CRYSTAL = 30;   // toggles crystal PvP
    private static final int SLOT_PVP_TIMER = 31;     // cycles combat timer
    private static final int SLOT_PVP_NETHERITE = 32; // opens the Ban Netherite sub-menu
    private static final int SLOT_PVP_STASIS = 33;    // toggles the stasis ban

    // ── Combat Timer (PvP timer) sub-menu slots ──
    private static final int SLOT_PVP_TIMER_PUNISH = 11; // cycles the combat-log punishment
    private static final int SLOT_PVP_TIMER_RESTOCK = 13; // toggles container access while combat-tagged
    private static final int SLOT_PVP_TIMER_TOGGLE = 15; // toggles whether combat timers exist

    // ── AFK Protection sub-menu slots ──
    private static final int SLOT_AFK_TOGGLE = 11;    // enable/disable AFK protection
    private static final int SLOT_AFK_THRESHOLD = 15; // type the AFK threshold (seconds) in chat

    // ── Damage Limiters sub-menu slots (7 limiters at 10..16) ──
    private static final int SLOT_DAMAGE_START = 10;
    private static final int SLOT_DAMAGE_BACK = 22;

    // ── TNT Minecarts sub-menu slots (two options, centered on the middle column) ──
    private static final int SLOT_TNT_DAMAGE = 12;
    private static final int SLOT_TNT_MAXDAMAGE = 14;
    private static final int SLOT_TNT_BACK = 22;

    // ── Ban Netherite category sub-menu slots ──
    private static final int SLOT_NETHERITE_TOOLS = 10;
    private static final int SLOT_NETHERITE_ARMOR = 12;
    private static final int SLOT_NETHERITE_WEAPONS = 14;
    private static final int SLOT_NETHERITE_INGOT = 16;
    private static final int SLOT_NETHERITE_SCRAP = 20;
    private static final int SLOT_NETHERITE_TEMPLATE = 22;

    // ── Netherite category (ban-type) sub-menu slots ──
    private static final int SLOT_NB_ALL = 10;
    private static final int SLOT_NB_EQUIPPING = 12;
    private static final int SLOT_NB_CRAFTING = 14;
    private static final int SLOT_NB_PICKUP = 16;

    // ── Mace Settings sub-menu slots ──
    private static final int SLOT_MACE_RITUAL = 10;
    private static final int SLOT_MACE_ENCH_START = 11; // 3 enchantment toggles: 11, 12, 13
    private static final int SLOT_MACE_MAX = 14;
    private static final int SLOT_MACE_RESET = 15;
    private static final int SLOT_MACE_RITUAL_DURATION = 16; // type ritual length in chat
    private static final int SLOT_MACE_BAN = 22;             // ban maces outright (second row)

    // ── Misc sub-menu slots (catch-all: protections, world rules, dimensions, recipes) ──
    private static final int SLOT_MISC_LOCATOR = 19;
    private static final int SLOT_MISC_SLEEP = 20;
    private static final int SLOT_MISC_BED_BOMB = 21;
    private static final int SLOT_MISC_VILLAGERS = 22;
    private static final int SLOT_MISC_NAKED = 23;
    private static final int SLOT_MISC_AFK = 24;
    private static final int SLOT_MISC_RECIPES = 25;
    private static final int SLOT_MISC_END = 29;
    private static final int SLOT_MISC_NETHER = 30;
    private static final int SLOT_MISC_ARROWS = 31;
    private static final int SLOT_MISC_DEATHBAN = 32;
    private static final int SLOT_MISC_GOLDEN_HEAD = 33;
    private static final int SLOT_MISC_ALTARS = 34;
    private static final int SLOT_MISC_INVIS_NAMES = 28;
    private static final int SLOT_MISC_START = 10;
    private static final int SLOT_MISC_ITEM_LIMITS = 11;
    private static final int SLOT_MISC_RITUALS = 12;            // opens the custom Rituals list
    private static final int SLOT_MISC_STORAGE_BANS = 13;       // opens the Storage Bans list
    private static final int SLOT_MISC_VILLAGER_RESTOCK = 37;   // toggle infinite villager restocks
    private static final int SLOT_MISC_IMMORTAL_DROPS = 38;     // toggle immortal death drops
    private static final int SLOT_MISC_STRING_DUPERS = 39;      // toggle string dupers (restart req.)
    private static final int SLOT_MISC_VILLAGER_PICKUP = 40;    // toggle picking up villagers
    private static final int SLOT_MISC_AUCTION = 41;            // toggle the auction house
    private static final int SLOT_MISC_ECONOMY = 42;            // toggle the economy / money system
    private static final int SLOT_MISC_NEW_PLAYER = 14;         // opens the New Player Settings submenu
    private static final int SLOT_MISC_ENDER_GLOW = 15;         // toggle glowing for 10s after an ender pearl throw
    private static final int SLOT_MISC_HEAD_DROPS = 16;         // toggle players dropping their head on death
    private static final int SLOT_MISC_SPLASH_STRENGTH = 43;    // toggle the splash Strength II duration buff
    // The Misc interior (10-16, 19-25, 28-34, 37-43) is full, so this sits on the bottom border.
    private static final int SLOT_MISC_COBWEB_DECAY = 49;       // toggle / set player-placed cobweb decay
    private static final int SLOT_MISC_VILLAGER_DISCOUNT = 51;  // toggle / set the villager loyalty discount

    // ── Locator Bar sub-menu slots (Misc → right-click Locator Bar) ──
    private static final int SLOT_LOCATOR_OVERWORLD = 11;
    private static final int SLOT_LOCATOR_NETHER = 13;
    private static final int SLOT_LOCATOR_END = 15;

    // ── Recipes sub-menu slots (Misc → Recipes) ──
    private static final int SLOT_RECIPES_GAPS = 10;
    private static final int SLOT_RECIPES_WEBS = 11;
    private static final int SLOT_RECIPES_BREEZE = 12;
    private static final int SLOT_RECIPES_HARNESS = 13;
    private static final int SLOT_RECIPES_PICKAXE = 14;
    private static final int SLOT_RECIPES_CUSTOM = 16;   // opens the custom recipe builder

    // ── Custom recipe editor slots (a 3x3 grid plus a result slot; both freely editable) ──
    private static final int[] CUSTOM_RECIPE_GRID_SLOTS = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final int SLOT_CUSTOM_RECIPE_RESULT = 24;
    private static final int SLOT_CUSTOM_RECIPE_INFO = 34;

    // ── New Player Settings sub-menu slots ──
    private static final int SLOT_NEW_PLAYER_KIT = 11;      // opens the starter-kit container editor
    private static final int SLOT_NEW_PLAYER_SOFT_DEATH = 13; // left-click +1 / right-click -1 charge
    private static final int SLOT_NEW_PLAYER_GRACE = 15;   // type the grace duration (seconds) in chat

    // ── Item Limits add/edit sub-menu slots ──
    private static final int SLOT_ITEM_LIMIT_INPUT = 13;   // add menu: where the player drops the item
    private static final int SLOT_ITEM_LIMIT_REMOVE = 16;  // edit menu: delete this limit
    private static final int SLOT_ITEM_LIMIT_COMBAT = 10;  // edit menu: always vs in-combat-only

    // ── Start Options sub-menu slots ──
    private static final int SLOT_START_BORDER = 10;     // starting border radius (chat input)
    private static final int SLOT_START_BORDER_END = 11; // post-start border radius (chat input)
    private static final int SLOT_START_COUNTDOWN = 12;  // countdown toggle + duration
    private static final int SLOT_START_STEAK = 13;      // steak amount (left +1 / right -1)
    private static final int SLOT_START_GRACE = 14;      // grace period toggle + duration
    private static final int SLOT_START_EXPAND = 15;     // border expand speed (left cycle / right chat input)
    private static final int SLOT_START_CONFIRM = 16;    // apply starting border + disable PvP
    private static final int SLOT_START_GM_BEFORE = 20;  // cycle the pre-start gamemode
    private static final int SLOT_START_GM_AFTER = 24;   // cycle the post-start gamemode

    // Border-expand durations cycled by left-clicking the expand-speed item (seconds; 0 = instant).
    private static final int[] EXPAND_SPEED_PRESETS = {0, 15, 30, 60, 120, 300};

    // ── Sub menu slots ──
    private static final int SLOT_BACK = 0;
    private static final int SLOT_TOGGLE_LEFT = 3;   // used when an item has two toggles
    private static final int SLOT_TOGGLE_RIGHT = 5;
    private static final int SLOT_TOGGLE_CENTER = 4; // used when an item has a single toggle
    private static final int SLOT_NORMAL_CD = 11;
    private static final int SLOT_INFO = 13;
    private static final int SLOT_COMBAT_CD = 15;
    private static final int SLOT_MINUS_10 = 19;
    private static final int SLOT_MINUS_5 = 20;
    private static final int SLOT_MINUS_1 = 21;
    private static final int SLOT_PLUS_1 = 23;
    private static final int SLOT_PLUS_5 = 24;
    private static final int SLOT_PLUS_10 = 25;

    private final MaceManager maceManager;
    private final AltarManager altarManager;
    private final RecipeGuiListener recipeGui;
    private final StartManager startManager;
    private final NewPlayerManager newPlayerManager;
    private final CustomRecipeManager customRecipeManager;
    private final BypassManager bypassManager;
    private final JavaPlugin plugin;
    private TeamService teamService;

    // Teams menus: list page, slot -> team id, the team being edited, and the setting being typed
    private final Map<UUID, Integer> teamListPage = new HashMap<>();
    private final Map<UUID, Map<Integer, Integer>> teamListEntries = new HashMap<>();
    private final Map<UUID, Integer> teamEditing = new HashMap<>();
    private final Map<UUID, Integer> teamNumberEditing = new HashMap<>();

    // Per-player ordered altar keys backing the Altars list GUI (slot index → key)
    private final Map<UUID, List<AltarManager.AltarKey>> altarListEntries = new HashMap<>();
    // The altar each player is managing. Kept while they type a time in chat.
    private final Map<UUID, AltarManager.AltarKey> altarEditing = new HashMap<>();

    // Per-player ordered materials backing the Item Limits list GUI (slot index → material)
    private final Map<UUID, List<Material>> itemLimitEntries = new HashMap<>();

    // Which bypass-listed player each slot of the Bypass GUI is showing, per viewer. Rebuilt
    // on every open so a click always resolves against the list the viewer is looking at.
    private final Map<UUID, List<UUID>> bypassEntries = new HashMap<>();

    // Per-player material currently being edited in the Item Limit edit sub-menu
    private final Map<UUID, Material> itemLimitEditing = new HashMap<>();

    // Per-player ordered materials backing the Rituals list GUI, and the ritual being edited
    private final Map<UUID, List<Material>> ritualEntries = new HashMap<>();
    private final Map<UUID, Material> ritualEditing = new HashMap<>();

    // Per-player ordered materials backing the Storage Bans list GUI
    private final Map<UUID, List<Material>> storageBanEntries = new HashMap<>();

    // Players currently being prompted to type a value in chat (e.g. a border radius)
    private final Map<UUID, ChatInput> pendingChatInput = new HashMap<>();

    private enum ChatInput { START_BORDER, END_BORDER, COUNTDOWN_SECONDS, GRACE_SECONDS, EXPAND_SECONDS, INVIS_FORMAT, MACE_RITUAL_DURATION, AFK_THRESHOLD, NEW_PLAYER_GRACE, COBWEB_DECAY, VILLAGER_DISCOUNT, SPLASH_STRENGTH, BYPASS_ADD, TEAM_NUMBER, ALTAR_SECONDS }

    public GuiManager(JavaPlugin plugin, ConfigManager configManager, CombatManager combatManager,
                      MaceManager maceManager, AltarManager altarManager, RecipeGuiListener recipeGui,
                      StartManager startManager, NewPlayerManager newPlayerManager,
                      CustomRecipeManager customRecipeManager, BypassManager bypassManager) {
        this.bypassManager = bypassManager;
        this.plugin = plugin;
        this.configManager = configManager;
        this.combatManager = combatManager;
        this.maceManager = maceManager;
        this.altarManager = altarManager;
        this.recipeGui = recipeGui;
        this.startManager = startManager;
        this.newPlayerManager = newPlayerManager;
        this.customRecipeManager = customRecipeManager;
    }

    // ═══════════════════════════════════════════════════════
    //  GUI Item Types
    // ═══════════════════════════════════════════════════════

    private enum TrackedItem {
        //              displayName        material               slot  full   combat  cooldowns
        ENDER_PEARL(    "Ender Pearl",     Material.ENDER_PEARL,  20,   false, true,   true),
        WIND_CHARGE(    "Wind Charge",     Material.WIND_CHARGE,  21,   false, true,   true),
        SPEAR(          "Spear",           Material.DIAMOND_SPEAR, 22,  false, true,   true),
        RIPTIDE_TRIDENT("Riptide Trident", Material.TRIDENT,      23,   false, true,   true),
        ELYTRA(         "Elytra",          Material.ELYTRA,       24,   true,  true,   false),
        MACE(           "Mace",            Material.MACE,         25,   false, false,  true);

        final String displayName;
        final Material material;
        final int slot;
        final boolean hasFullToggle;    // full enable/disable toggle
        final boolean hasCombatToggle;  // "disabled in combat" toggle
        final boolean hasCooldowns;     // normal + combat cooldown editing

        TrackedItem(String displayName, Material material, int slot,
                    boolean hasFullToggle, boolean hasCombatToggle, boolean hasCooldowns) {
            this.displayName = displayName;
            this.material = material;
            this.slot = slot;
            this.hasFullToggle = hasFullToggle;
            this.hasCombatToggle = hasCombatToggle;
            this.hasCooldowns = hasCooldowns;
        }

        static TrackedItem fromMainSlot(int slot) {
            for (TrackedItem item : values()) {
                if (item.slot == slot) return item;
            }
            return null;
        }
    }

    /**
     * Single-value cooldowns (no normal/combat split or toggles) that still get a full management
     * sub-menu with adjustment buttons, mirroring the {@link TrackedItem} sub-menus.
     */
    private enum SimpleCooldown {
        //     displayName                        material                          slot            unitSingular unitPlural description
        SHIELD("Shield Cooldown",                 Material.SHIELD,                  SLOT_CD_SHIELD, "tick",   "ticks",   "Delay before a shield blocks (vanilla is 5)"),
        GAPPLE("Enchanted Golden Apple Cooldown", Material.ENCHANTED_GOLDEN_APPLE,  SLOT_CD_GAPPLE, "second", "seconds", "Cooldown after eating an enchanted golden apple");

        final String displayName;
        final Material material;
        final int slot;
        final String unitSingular;
        final String unitPlural;
        final String description;

        SimpleCooldown(String displayName, Material material, int slot,
                       String unitSingular, String unitPlural, String description) {
            this.displayName = displayName;
            this.material = material;
            this.slot = slot;
            this.unitSingular = unitSingular;
            this.unitPlural = unitPlural;
            this.description = description;
        }

        static SimpleCooldown fromCooldownSlot(int slot) {
            for (SimpleCooldown cd : values()) {
                if (cd.slot == slot) return cd;
            }
            return null;
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Open GUIs
    // ═══════════════════════════════════════════════════════

    /**
     * Records the GUI a player now has open and shows it. Plays a navigation chirp whenever this
     * is a move to a <em>different</em> menu (including the first open) but stays silent on a
     * same-menu refresh - e.g. redrawing the menu after a toggle/adjust, which already has its own
     * click/toggle sound. The transitioning guard keeps onInventoryClose from wiping per-player
     * state mid-swap.
     */
    private void showGui(Player player, GuiType type, Inventory gui) {
        UUID uuid = player.getUniqueId();
        if (openGuis.get(uuid) != type) playOpenSound(player);
        transitioning.add(uuid);
        openGuis.put(uuid, type);
        player.openInventory(gui);
        transitioning.remove(uuid);
    }

    public void openMainGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, MAIN_GUI_SIZE,
                Component.text(MAIN_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));

        // Only the outer border layer - interior is left empty (no inner filler layer)
        drawOuterBorder(gui, MAIN_GUI_SIZE);

        // Three category buttons, centered on the middle row
        gui.setItem(SLOT_MAIN_COOLDOWNS, createItem(
                Material.CLOCK,
                "Cooldowns",
                List.of(
                        Component.text("Spear, Wind Charge, Ender Pearl, Trident,", NamedTextColor.GRAY),
                        Component.text("Elytra, Shield & Gapple cooldowns", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MAIN_PVP, createItem(
                Material.DIAMOND_SWORD,
                "PvP",
                List.of(
                        Component.text("Damage & enchant limits, TNT carts,", NamedTextColor.GRAY),
                        Component.text("crystal PvP, netherite, mace, potions & more", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MAIN_MISC, createItem(
                Material.NETHER_STAR,
                "Misc",
                List.of(
                        Component.text("Protections, world rules, dimensions,", NamedTextColor.GRAY),
                        Component.text("recipes & more", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MAIN_BYPASS, createItem(
                Material.NAME_TAG,
                "Bypass Players",
                List.of(
                        statusLine("Status: ", configManager.isBypassEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Players listed here ignore cooldowns,", NamedTextColor.GRAY),
                        Component.text("item limits, netherite bans & more", NamedTextColor.GRAY),
                        Component.text(bypassManager.size() + " listed", NamedTextColor.DARK_GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MAIN_TEAMS, createItem(
                Material.WHITE_BANNER,
                "Teams",
                List.of(
                        statusLine("Status: ", configManager.isTeamsEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Max team size: " + configManager.getTeamMaxSize(), NamedTextColor.GRAY),
                        Component.text("Allies, homes, chest, bank & more", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        showGui(player, GuiType.MAIN, gui);
    }


    // ═══════════════════════════════════════════════════════
    //  Bypass Players sub-menu
    // ═══════════════════════════════════════════════════════

    /**
     * Lists the players excused from the plugin's restrictions, one head each, plus a button to add
     * another and the master toggle.
     *
     * <p>Only the explicit list is shown and editable here. Players excused through a
     * {@code smputils.bypass.*} permission are deliberately absent: those are granted in a
     * permissions plugin, and showing them in a menu whose clicks cannot remove them would be
     * misleading. {@code /bypass check <player>} reports both sources.</p>
     */
    public void openBypassGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, BYPASS_GUI_SIZE,
                Component.text(BYPASS_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, BYPASS_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Main Menu",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        List<UUID> entries = new ArrayList<>(bypassManager.listed().keySet());
        entries.sort(Comparator.comparing(id -> bypassManager.nameOf(id).toLowerCase()));
        int max = interiorSlotCount(BYPASS_GUI_SIZE) - 1; // last interior slot holds the Add button
        if (entries.size() > max) entries = new ArrayList<>(entries.subList(0, max));
        bypassEntries.put(player.getUniqueId(), entries);

        int[] slots = bypassSlots(entries.size());
        for (int i = 0; i < entries.size(); i++) {
            gui.setItem(slots[i], bypassIcon(entries.get(i)));
        }

        gui.setItem(slots[entries.size()], createItem(
                Material.LIME_DYE,
                "Add Player",
                List.of(
                        Component.text("Type a player's name in chat to", NamedTextColor.GRAY),
                        Component.text("excuse them from every restriction", NamedTextColor.GRAY),
                        Component.text("Click to add", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_BYPASS_TOGGLE, createItem(
                Material.REDSTONE_TORCH,
                "Bypassing",
                List.of(
                        statusLine("Status: ", configManager.isBypassEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Off means nobody is excused from", NamedTextColor.GRAY),
                        Component.text("anything - the list is kept, not cleared", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        showGui(player, GuiType.BYPASS, gui);
    }

    /** {@code count + 1} interior slots: one per listed player, plus the trailing Add button. */
    private int[] bypassSlots(int count) {
        int[] slots = new int[count + 1];
        int slot = 10;
        for (int i = 0; i <= count; i++) {
            while (isBorderSlotFor(slot, BYPASS_GUI_SIZE)) slot++;
            slots[i] = slot;
            slot++;
        }
        return slots;
    }

    private ItemStack bypassIcon(UUID uuid) {
        String name = bypassManager.nameOf(uuid);
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("Bypasses every restriction:", NamedTextColor.GREEN));
        for (BypassType type : BypassType.values()) {
            lore.add(Component.text("  - " + type.label(), NamedTextColor.DARK_GRAY));
        }
        if (!configManager.isBypassEnabled()) {
            lore.add(Component.text("Bypassing is switched OFF", NamedTextColor.RED));
        }
        lore.add(Component.text("Click to remove", NamedTextColor.YELLOW));

        ItemStack stack = createItem(Material.PLAYER_HEAD, name, lore);
        // The skin only resolves for a player the server knows; the head stays blank otherwise,
        // which is cosmetic - the name in the title is what identifies the entry.
        if (stack.getItemMeta() instanceof org.bukkit.inventory.meta.SkullMeta skull) {
            skull.setOwningPlayer(Bukkit.getOfflinePlayer(uuid));
            stack.setItemMeta(skull);
        }
        return stack;
    }

    private void handleBypassGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot == SLOT_BACK) {
            openMainGui(player);
            return;
        }

        if (slot == SLOT_BYPASS_TOGGLE) {
            configManager.setBypassEnabled(!configManager.isBypassEnabled());
            configManager.save();
            playToggleSound(player, configManager.isBypassEnabled());
            player.sendMessage(Component.text("Restriction bypassing is now ", NamedTextColor.GRAY)
                    .append(enabledText(configManager.isBypassEnabled(), "ENABLED", "DISABLED")));
            openBypassGui(player);
            return;
        }

        List<UUID> entries = bypassEntries.get(player.getUniqueId());
        if (entries == null) return;
        int[] slots = bypassSlots(entries.size());

        if (slot == slots[entries.size()]) {
            promptChatInput(player, ChatInput.BYPASS_ADD,
                    "Type the name of the player to add to the bypass list:");
            return;
        }

        for (int i = 0; i < entries.size(); i++) {
            if (slots[i] != slot) continue;
            UUID uuid = entries.get(i);
            String name = bypassManager.nameOf(uuid);
            bypassManager.remove(uuid);
            playToggleSound(player, false);
            player.sendMessage(Component.text(name, NamedTextColor.YELLOW)
                    .append(Component.text(" is back under the normal restrictions.", NamedTextColor.GRAY)));
            openBypassGui(player);
            return;
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Teams sub-menu
    // ═══════════════════════════════════════════════════════

    private record TeamToggle(int slot, Material icon, String name, String description,
                              BooleanSupplier get, Consumer<Boolean> set) {
    }

    private record TeamNumber(int slot, Material icon, String name, String description, String unit,
                              String zeroText, double step, DoubleSupplier get, DoubleConsumer set) {
    }

    private List<TeamToggle> teamToggles() {
        ConfigManager c = configManager;
        return List.of(
                new TeamToggle(10, Material.WHITE_BANNER, "Teams", "The whole /team system",
                        c::isTeamsEnabled, c::setTeamsEnabled),
                new TeamToggle(14, Material.PAINTING, "Team Name in Tab List", "Shows [Team] in its colour before names",
                        c::isTeamTabListEnabled, c::setTeamTabListEnabled),
                new TeamToggle(11, Material.NAME_TAG, "Team Tag on Nametags", "Shows [Team] above players' heads",
                        c::isTeamNametagsEnabled, c::setTeamNametagsEnabled),
                new TeamToggle(15, Material.IRON_SWORD, "Allow Friendly Fire", "Lets each team turn friendly fire on",
                        c::isTeamFriendlyFireAllowed, c::setTeamFriendlyFireAllowed),
                new TeamToggle(16, Material.WOODEN_SWORD, "New Teams: Friendly Fire", "What a new team starts with",
                        c::isTeamDefaultFriendlyFire, c::setTeamDefaultFriendlyFire),
                new TeamToggle(28, Material.RED_BED, "Team Homes", "/team home and /team sethome",
                        c::isTeamHomesEnabled, c::setTeamHomesEnabled),
                new TeamToggle(29, Material.ENDER_PEARL, "Team Warps", "/team warp and /team setwarp",
                        c::isTeamWarpsEnabled, c::setTeamWarpsEnabled),
                new TeamToggle(30, Material.ENDER_CHEST, "Team Chest", "A shared chest for each team",
                        c::isTeamChestEnabled, c::setTeamChestEnabled),
                new TeamToggle(31, Material.GOLD_INGOT, "Team Bank", "Shared money; needs the economy enabled",
                        c::isTeamBankEnabled, c::setTeamBankEnabled),
                new TeamToggle(32, Material.LIME_BANNER, "Allies", "Allied teams can't hurt each other",
                        c::isTeamAlliesEnabled, c::setTeamAlliesEnabled),
                new TeamToggle(33, Material.RED_BANNER, "Enemies", "Teams can declare enemies (label only)",
                        c::isTeamEnemiesEnabled, c::setTeamEnemiesEnabled),
                new TeamToggle(34, Material.OAK_SIGN, "Team & Ally Chat", "/tc and /ac",
                        c::isTeamChatEnabled, c::setTeamChatEnabled),
                new TeamToggle(41, Material.SHIELD, "Block Teleports in Combat", "For team homes and warps",
                        c::isTeamTeleportCombatBlocked, c::setTeamTeleportCombatBlocked),
                new TeamToggle(42, Material.NAME_TAG, "Team Tag in Chat", "Shows [Team] before players' names",
                        c::isTeamChatPrefixEnabled, c::setTeamChatPrefixEnabled),
                new TeamToggle(43, Material.BELL, "Join & Leave Messages", "Tells the team who joined or left",
                        c::isTeamAnnounceMembership, c::setTeamAnnounceMembership));
    }

    private List<TeamNumber> teamNumbers() {
        ConfigManager c = configManager;
        return List.of(
                new TeamNumber(12, Material.PLAYER_HEAD, "Max Team Size",
                        "Teams already above it keep their members", " players", null, 1,
                        c::getTeamMaxSize, v -> c.setTeamMaxSize((int) v)),
                new TeamNumber(19, Material.LIME_DYE, "Max Allies", "Per team", "", null, 1,
                        c::getTeamMaxAllies, v -> c.setTeamMaxAllies((int) v)),
                new TeamNumber(20, Material.RED_DYE, "Max Enemies", "Per team", "", null, 1,
                        c::getTeamMaxEnemies, v -> c.setTeamMaxEnemies((int) v)),
                new TeamNumber(21, Material.ENDER_EYE, "Max Warps", "Per team", "", null, 1,
                        c::getTeamMaxWarps, v -> c.setTeamMaxWarps((int) v)),
                new TeamNumber(22, Material.CHEST, "Team Chest Rows", "Rows holding items are never cut off",
                        " rows", null, 1, c::getTeamChestRows, v -> c.setTeamChestRows((int) v)),
                new TeamNumber(23, Material.SUNFLOWER, "Cost to Create a Team", "Needs the economy enabled",
                        "", "free", 10, c::getTeamCreateCost, c::setTeamCreateCost),
                new TeamNumber(24, Material.GOLD_BLOCK, "Team Bank Limit", "The most a team can store",
                        "", "unlimited", 1000, c::getTeamBankLimit, c::setTeamBankLimit),
                new TeamNumber(25, Material.PAPER, "Invite Expiry", "How long an invite can be accepted",
                        " seconds", null, 10, c::getTeamInviteExpirySeconds, v -> c.setTeamInviteExpirySeconds((int) v)),
                new TeamNumber(37, Material.FEATHER, "Teleport Delay", "Standing still before a home or warp",
                        " seconds", "instant", 1, c::getTeamTeleportDelay, v -> c.setTeamTeleportDelay((int) v)),
                new TeamNumber(38, Material.CLOCK, "Teleport Cooldown", "Between team teleports",
                        " seconds", "none", 10, c::getTeamTeleportCooldown, v -> c.setTeamTeleportCooldown((int) v)),
                new TeamNumber(39, Material.WRITABLE_BOOK, "Max Name Length", "For team names", " letters", null, 1,
                        c::getTeamNameMaxLength, v -> c.setTeamNameMaxLength((int) v)),
                new TeamNumber(40, Material.WRITTEN_BOOK, "Max Prefix Length", "For the chat tag", " letters", null, 1,
                        c::getTeamPrefixMaxLength, v -> c.setTeamPrefixMaxLength((int) v)),
                new TeamNumber(49, Material.BOOK, "Min Name Length", "For team names", " letters", null, 1,
                        c::getTeamNameMinLength, v -> c.setTeamNameMinLength((int) v)));
    }

    /** Set after construction: the team service needs the economy, which is built later. */
    public void setTeamService(TeamService teamService) {
        this.teamService = teamService;
    }

    public void openTeamsGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, TEAMS_GUI_SIZE,
                Component.text(TEAMS_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, TEAMS_GUI_SIZE);
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Main Menu",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        for (TeamToggle t : teamToggles()) {
            gui.setItem(t.slot(), createItem(t.icon(), t.name(), List.of(
                    statusLine("Status: ", t.get().getAsBoolean(), "ENABLED", "DISABLED"),
                    Component.text(t.description(), NamedTextColor.GRAY),
                    clickToToggle())));
        }
        for (TeamNumber n : teamNumbers()) {
            String step = formatTeamNumber(n.step());
            gui.setItem(n.slot(), createItem(n.icon(), n.name(), List.of(
                    Component.text("Current: ", NamedTextColor.GRAY)
                            .append(Component.text(teamNumberText(n), NamedTextColor.GOLD)),
                    Component.text(n.description(), NamedTextColor.GRAY),
                    Component.text("Left: +" + step + "  Right: -" + step + "  (Shift: x5)", NamedTextColor.YELLOW),
                    Component.text("Drop key (Q): type an exact value", NamedTextColor.YELLOW))));
        }
        gui.setItem(SLOT_TEAMS_MANAGE, createItem(Material.BOOKSHELF, "Manage Teams", List.of(
                Component.text(teamService.sorted().size() + " teams", NamedTextColor.GRAY),
                Component.text("Give one team its own size limit, or", NamedTextColor.GRAY),
                Component.text("disband it", NamedTextColor.GRAY),
                Component.text("Click to open", NamedTextColor.YELLOW))));

        showGui(player, GuiType.TEAMS, gui);
    }

    private String teamNumberText(TeamNumber n) {
        double value = n.get().getAsDouble();
        return value == 0 && n.zeroText() != null ? n.zeroText() : formatTeamNumber(value) + n.unit();
    }

    private String formatTeamNumber(double value) {
        return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private void handleTeamsGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        int slot = event.getSlot();
        if (slot == SLOT_BACK) {
            openMainGui(player);
            return;
        }
        if (slot == SLOT_TEAMS_MANAGE) {
            openTeamListGui(player, 0);
            return;
        }
        for (TeamToggle t : teamToggles()) {
            if (t.slot() != slot) continue;
            boolean on = !t.get().getAsBoolean();
            t.set().accept(on);
            configManager.save();
            playToggleSound(player, on);
            sendEnabledMessage(player, t.name(), on);
            openTeamsGui(player);
            return;
        }
        for (TeamNumber n : teamNumbers()) {
            if (n.slot() != slot) continue;
            if (event.getClick() == ClickType.DROP) {
                teamNumberEditing.put(player.getUniqueId(), slot);
                promptChatInput(player, ChatInput.TEAM_NUMBER, "Type a value for " + n.name() + ":");
                return;
            }
            if (!event.isLeftClick() && !event.isRightClick()) return;
            double change = n.step() * (event.isShiftClick() ? 5 : 1) * (event.isLeftClick() ? 1 : -1);
            n.set().accept(n.get().getAsDouble() + change); // the config setter clamps it
            configManager.save();
            playClickSound(player);
            openTeamsGui(player);
            return;
        }
    }

    private void openTeamListGui(Player player, int page) {
        List<Team> teams = teamService.sorted();
        int perPage = 28; // the interior of a six-row menu
        int last = Math.max(0, (teams.size() - 1) / perPage);
        int shown = Math.clamp(page, 0, last);
        teamListPage.put(player.getUniqueId(), shown);

        Inventory gui = Bukkit.createInventory(null, TEAMS_GUI_SIZE,
                Component.text(TEAM_LIST_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, TEAMS_GUI_SIZE);
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Team Settings",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));
        if (shown > 0) gui.setItem(SLOT_TEAM_LIST_PREV, createItem(Material.ARROW, "Previous Page"));
        if (shown < last) gui.setItem(SLOT_TEAM_LIST_NEXT, createItem(Material.ARROW, "Next Page"));

        Map<Integer, Integer> entries = new HashMap<>();
        int slot = 10;
        for (Team team : teams.subList(shown * perPage, Math.min(teams.size(), (shown + 1) * perPage))) {
            while (isBorderSlotFor(slot, TEAMS_GUI_SIZE)) slot++;
            entries.put(slot, team.id());
            gui.setItem(slot++, createItem(Material.WHITE_BANNER, team.name(), List.of(
                    Component.text("Owner: " + team.ownerName(), NamedTextColor.GRAY),
                    teamSizeLine(team),
                    Component.text("Click to manage", NamedTextColor.YELLOW))));
        }
        teamListEntries.put(player.getUniqueId(), entries);
        showGui(player, GuiType.TEAM_LIST, gui);
    }

    private Component teamSizeLine(Team team) {
        return Component.text("Members: " + team.size() + "/" + teamService.maxSize(team)
                + (team.sizeOverride() > 0 ? " (own limit)" : " (server limit)"), NamedTextColor.GRAY);
    }

    private void handleTeamListClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        int page = teamListPage.getOrDefault(player.getUniqueId(), 0);
        switch (event.getSlot()) {
            case SLOT_BACK -> openTeamsGui(player);
            case SLOT_TEAM_LIST_PREV -> { if (page > 0) openTeamListGui(player, page - 1); }
            case SLOT_TEAM_LIST_NEXT -> openTeamListGui(player, page + 1);
            default -> {
                Integer id = teamListEntries.getOrDefault(player.getUniqueId(), Map.of()).get(event.getSlot());
                if (id != null) openTeamEditGui(player, id);
            }
        }
    }

    private void openTeamEditGui(Player player, int teamId) {
        Team team = teamService.byId(teamId);
        if (team == null) { // disbanded while the list was open
            openTeamListGui(player, teamListPage.getOrDefault(player.getUniqueId(), 0));
            return;
        }
        teamEditing.put(player.getUniqueId(), teamId);
        Inventory gui = Bukkit.createInventory(null, TEAM_EDIT_GUI_SIZE,
                Component.text(TEAM_EDIT_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, TEAM_EDIT_GUI_SIZE);
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Manage Teams",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        gui.setItem(SLOT_TEAM_EDIT_SIZE, createItem(Material.PLAYER_HEAD, "Size Limit: " + team.name(), List.of(
                teamSizeLine(team),
                Component.text("Left: +1  Right: -1  (Shift: x5)", NamedTextColor.YELLOW))));
        gui.setItem(SLOT_TEAM_EDIT_RESET, createItem(Material.CLOCK, "Use the Server Limit", List.of(
                Component.text("Currently " + configManager.getTeamMaxSize(), NamedTextColor.GRAY),
                Component.text("Click to reset", NamedTextColor.YELLOW))));
        gui.setItem(SLOT_TEAM_EDIT_DISBAND, createItem(Material.TNT, "Disband " + team.name(), List.of(
                Component.text("You receive the team chest's items; the", NamedTextColor.GRAY),
                Component.text("bank goes to the team's owner", NamedTextColor.GRAY),
                Component.text("Shift + right-click to disband", NamedTextColor.RED))));
        showGui(player, GuiType.TEAM_EDIT, gui);
    }

    private void handleTeamEditClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        int page = teamListPage.getOrDefault(player.getUniqueId(), 0);
        Integer id = teamEditing.get(player.getUniqueId());
        Team team = id == null ? null : teamService.byId(id);
        if (team == null || event.getSlot() == SLOT_BACK) {
            openTeamListGui(player, page);
            return;
        }
        switch (event.getSlot()) {
            case SLOT_TEAM_EDIT_SIZE -> {
                if (!event.isLeftClick() && !event.isRightClick()) return;
                int change = (event.isShiftClick() ? 5 : 1) * (event.isLeftClick() ? 1 : -1);
                teamService.setSizeOverride(team, Math.max(1, teamService.maxSize(team) + change));
                playClickSound(player);
                openTeamEditGui(player, id);
            }
            case SLOT_TEAM_EDIT_RESET -> {
                teamService.setSizeOverride(team, 0);
                playClickSound(player);
                openTeamEditGui(player, id);
            }
            case SLOT_TEAM_EDIT_DISBAND -> {
                if (event.getClick() != ClickType.SHIFT_RIGHT) return;
                teamService.disband(team, player, player);
                openTeamListGui(player, page);
            }
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Cooldowns sub-menu
    // ═══════════════════════════════════════════════════════

    public void openCooldownsGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, COOLDOWNS_GUI_SIZE,
                Component.text(COOLDOWNS_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));

        drawOuterBorder(gui, COOLDOWNS_GUI_SIZE);

        // Back button (top-left corner)
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Main Menu",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        // Combat items - each opens its own management sub-menu
        for (TrackedItem item : TrackedItem.values()) {
            gui.setItem(item.slot, createMainItemIcon(item));
        }

        // Shield & gapple - each opens its own management sub-menu (like the combat items above)
        for (SimpleCooldown cd : SimpleCooldown.values()) {
            gui.setItem(cd.slot, createSimpleCooldownIcon(cd));
        }

        showGui(player, GuiType.COOLDOWNS, gui);
    }

    private void handleCooldownsGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot == SLOT_BACK) {
            openMainGui(player);
            return;
        }

        // Combat items → open management sub-menu
        TrackedItem item = TrackedItem.fromMainSlot(slot);
        if (item != null) {
            selectedCombatCooldown.put(player.getUniqueId(), false);
            openSubGui(player, item);
            return;
        }

        // Shield & gapple → open their management sub-menu
        SimpleCooldown simple = SimpleCooldown.fromCooldownSlot(slot);
        if (simple != null) {
            selectedCombatCooldown.put(player.getUniqueId(), false);
            openSimpleCooldownGui(player, simple);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  PvP sub-menu
    // ═══════════════════════════════════════════════════════

    public void openPvpGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, PVP_GUI_SIZE,
                Component.text(PVP_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));

        drawOuterBorder(gui, PVP_GUI_SIZE);

        // Back button (top-left corner)
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Main Menu",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        gui.setItem(SLOT_PVP_DAMAGE, createItem(
                Material.IRON_SWORD,
                "Damage Limiters",
                List.of(
                        Component.text("Cap damage from spears, maces, TNT,", NamedTextColor.GRAY),
                        Component.text("fall, crystals & anchors", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_PVP_ENCHANT, createItem(
                Material.ENCHANTING_TABLE,
                "Enchant Limits",
                List.of(
                        Component.text("Per-enchant max levels & bans", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_PVP_TNT, createItem(
                Material.TNT_MINECART,
                "TNT Minecarts",
                List.of(
                        Component.text("Damage, max-damage cap & triggers", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_PVP_MACE, createItem(
                Material.MACE,
                "Mace Settings",
                List.of(
                        Component.text("Ritual, enchantments, max maces & registry", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_PVP_POTIONS, createItem(
                Material.POTION,
                "Potion Bans",
                List.of(
                        Component.text("Ban potions by tier (base+extended / strong)", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_PVP_TOGGLE, createItem(
                Material.DIAMOND_SWORD,
                "PVP",
                List.of(
                        statusLine("Status: ", configManager.isPvpEnabled(), "ENABLED", "DISABLED"),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_PVP_CRYSTAL, createItem(
                Material.END_CRYSTAL,
                "Crystal PvP",
                List.of(
                        statusLine("Status: ", configManager.isCrystalPvpEnabled(), "ENABLED", "DISABLED"),
                        Component.text("End crystal & respawn anchor damage", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_PVP_TIMER, createItem(
                Material.CLOCK,
                "Combat Timer",
                List.of(
                        Component.text("Duration: ", NamedTextColor.GRAY)
                                .append(Component.text(configManager.getCombatDurationSeconds() + "s", NamedTextColor.GOLD)),
                        Component.text("Timers: ", NamedTextColor.GRAY)
                                .append(enabledText(configManager.isCombatTimersEnabled(), "ENABLED", "DISABLED")),
                        Component.text("Left-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("cycle " + formatCombatTimers(), NamedTextColor.WHITE)),
                        Component.text("Right-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("open timer settings", NamedTextColor.WHITE))
                )
        ));

        gui.setItem(SLOT_PVP_NETHERITE, createItem(
                Material.NETHERITE_INGOT,
                "Ban Netherite",
                List.of(
                        Component.text("Tools, armor & weapons ban controls", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_PVP_STASIS, createItem(
                Material.ENDER_PEARL,
                "Ban Stasis",
                List.of(
                        statusLine("Status: ", configManager.isBanStasis(), "ENABLED", "DISABLED"),
                        Component.text("Kills ender pearls older than 30s,", NamedTextColor.GRAY),
                        Component.text("breaking stasis chambers", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        showGui(player, GuiType.PVP, gui);
    }

    private void handlePvpGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();

        switch (slot) {
            case SLOT_BACK -> openMainGui(player);
            case SLOT_PVP_DAMAGE -> openDamageGui(player);
            case SLOT_PVP_ENCHANT -> openEnchantGui(player);
            case SLOT_PVP_TNT -> openTntMinecartSubmenu(player);
            case SLOT_PVP_MACE -> openMaceGui(player);
            case SLOT_PVP_POTIONS -> openPotionGui(player);
            case SLOT_PVP_NETHERITE -> openNetheriteGui(player);
            case SLOT_PVP_STASIS -> {
                configManager.setBanStasis(!configManager.isBanStasis());
                configManager.save();
                playToggleSound(player, configManager.isBanStasis());
                player.sendMessage(Component.text("Ban stasis is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isBanStasis(), "ENABLED", "DISABLED")));
                openPvpGui(player);
            }
            case SLOT_PVP_TOGGLE -> {
                configManager.setPvpEnabled(!configManager.isPvpEnabled());
                configManager.save();
                startManager.onPvpToggled(configManager.isPvpEnabled());
                playToggleSound(player, configManager.isPvpEnabled());
                player.sendMessage(Component.text("PVP is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isPvpEnabled(), "ENABLED", "DISABLED")));
                openPvpGui(player);
            }
            case SLOT_PVP_CRYSTAL -> {
                configManager.setCrystalPvpEnabled(!configManager.isCrystalPvpEnabled());
                configManager.save();
                playToggleSound(player, configManager.isCrystalPvpEnabled());
                player.sendMessage(Component.text("Crystal PvP is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isCrystalPvpEnabled(), "ENABLED", "DISABLED")));
                openPvpGui(player);
            }
            case SLOT_PVP_TIMER -> {
                if (event.getClick().isRightClick()) {
                    openPvpTimerSubmenu(player);
                    return;
                }
                int current = configManager.getCombatDurationSeconds();
                int currentIndex = 0;
                for (int i = 0; i < COMBAT_TIMERS.length; i++) {
                    if (COMBAT_TIMERS[i] == current) {
                        currentIndex = i;
                        break;
                    }
                }
                int nextIndex = (currentIndex + 1) % COMBAT_TIMERS.length;
                configManager.setCombatDurationSeconds(COMBAT_TIMERS[nextIndex]);
                configManager.save();
                playClickSound(player);
                player.sendMessage(Component.text("Combat timer set to ", NamedTextColor.GRAY)
                        .append(Component.text(COMBAT_TIMERS[nextIndex] + "s", NamedTextColor.GOLD)));
                openPvpGui(player);
            }
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Combat Timer sub-menu (PvP → right-click Combat Timer)
    // ═══════════════════════════════════════════════════════

    public void openPvpTimerSubmenu(Player player) {
        Inventory gui = Bukkit.createInventory(null, PVP_TIMER_GUI_SIZE,
                Component.text(PVP_TIMER_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, PVP_TIMER_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to PvP",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        gui.setItem(SLOT_PVP_TIMER_PUNISH, createItem(
                Material.IRON_SWORD,
                "Combat-Log Punishment",
                List.of(
                        Component.text("Current: ", NamedTextColor.GRAY)
                                .append(Component.text(punishmentLabel(configManager.getCombatLogPunishment()), NamedTextColor.GOLD)),
                        Component.text(punishmentDescription(configManager.getCombatLogPunishment()), NamedTextColor.DARK_GRAY),
                        Component.text("Click to cycle the punishment", NamedTextColor.YELLOW)
                )));

        gui.setItem(SLOT_PVP_TIMER_RESTOCK, createItem(
                configManager.isRestockingEnabled() ? Material.CHEST : Material.BARRIER,
                "Combat Restocking",
                List.of(
                        statusLine("Status: ", configManager.isRestockingEnabled(), "ALLOWED", "BLOCKED"),
                        Component.text("When blocked, combat-tagged players", NamedTextColor.GRAY),
                        Component.text("can't open storage containers", NamedTextColor.GRAY),
                        clickToToggle()
                )));

        gui.setItem(SLOT_PVP_TIMER_TOGGLE, createItem(
                configManager.isCombatTimersEnabled() ? Material.CLOCK : Material.BARRIER,
                "Combat Timers",
                List.of(
                        statusLine("Status: ", configManager.isCombatTimersEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Whether players are combat-tagged at all", NamedTextColor.GRAY),
                        clickToToggle()
                )));

        showGui(player, GuiType.PVP_TIMER, gui);
    }

    private void handlePvpTimerSubmenuClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        switch (event.getSlot()) {
            case SLOT_BACK -> openPvpGui(player);
            case SLOT_PVP_TIMER_PUNISH -> {
                configManager.cycleCombatLogPunishment();
                configManager.save();
                playClickSound(player);
                player.sendMessage(Component.text("Combat-log punishment set to ", NamedTextColor.GRAY)
                        .append(Component.text(punishmentLabel(configManager.getCombatLogPunishment()), NamedTextColor.GOLD)));
                openPvpTimerSubmenu(player);
            }
            case SLOT_PVP_TIMER_RESTOCK -> {
                configManager.setRestockingEnabled(!configManager.isRestockingEnabled());
                configManager.save();
                playToggleSound(player, configManager.isRestockingEnabled());
                player.sendMessage(Component.text("Combat restocking is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isRestockingEnabled(), "ALLOWED", "BLOCKED")));
                openPvpTimerSubmenu(player);
            }
            case SLOT_PVP_TIMER_TOGGLE -> {
                configManager.setCombatTimersEnabled(!configManager.isCombatTimersEnabled());
                configManager.save();
                playToggleSound(player, configManager.isCombatTimersEnabled());
                player.sendMessage(Component.text("Combat timers are now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isCombatTimersEnabled(), "ENABLED", "DISABLED")));
                openPvpTimerSubmenu(player);
            }
        }
    }

    /** Human-readable label for a combat-log punishment key. */
    private String punishmentLabel(String punishment) {
        return switch (punishment) {
            case "KILL" -> "Kill";
            case "DROP_ITEMS" -> "Drop Items";
            case "VILLAGER" -> "Villager";
            case "NOTHING" -> "Nothing";
            default -> punishment;
        };
    }

    private String punishmentDescription(String punishment) {
        return switch (punishment) {
            case "KILL" -> "Drops their items and kills them";
            case "DROP_ITEMS" -> "Drops their items (no death)";
            case "VILLAGER" -> "Drops items + leaves a 20hp villager;\n kill it to kill them";
            case "NOTHING" -> "No penalty for logging in combat";
            default -> "";
        };
    }

    // ═══════════════════════════════════════════════════════
    //  AFK Protection sub-menu (Misc → AFK Protection)
    // ═══════════════════════════════════════════════════════

    public void openAfkGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, AFK_GUI_SIZE,
                Component.text(AFK_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, AFK_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Misc",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        gui.setItem(SLOT_AFK_TOGGLE, createItem(
                configManager.isAfkProtectionEnabled() ? Material.GOLDEN_CHESTPLATE : Material.BARRIER,
                "AFK Protection",
                List.of(
                        statusLine("Status: ", configManager.isAfkProtectionEnabled(), "ENABLED", "DISABLED"),
                        Component.text("AFK players take no damage", NamedTextColor.GRAY),
                        clickToToggle()
                )));

        gui.setItem(SLOT_AFK_THRESHOLD, createItem(
                Material.CLOCK,
                "AFK Threshold",
                List.of(
                        Component.text("Delay: ", NamedTextColor.GRAY)
                                .append(Component.text(configManager.getAfkProtectionSeconds() + "s", NamedTextColor.GOLD)),
                        Component.text("Time standing still before going AFK", NamedTextColor.DARK_GRAY),
                        Component.text("Click to type the delay (seconds) in chat", NamedTextColor.YELLOW)
                )));

        showGui(player, GuiType.AFK, gui);
    }

    private void handleAfkGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        switch (event.getSlot()) {
            case SLOT_BACK -> openMiscGui(player);
            case SLOT_AFK_TOGGLE -> {
                configManager.setAfkProtectionEnabled(!configManager.isAfkProtectionEnabled());
                configManager.save();
                playToggleSound(player, configManager.isAfkProtectionEnabled());
                player.sendMessage(Component.text("AFK Protection is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isAfkProtectionEnabled(), "ENABLED", "DISABLED")));
                openAfkGui(player);
            }
            case SLOT_AFK_THRESHOLD -> promptChatInput(player, ChatInput.AFK_THRESHOLD,
                    "Type the AFK protection threshold in seconds in chat:");
        }
    }

    // ═══════════════════════════════════════════════════════
    //  New Player Settings sub-menu (Misc → New Player Settings)
    // ═══════════════════════════════════════════════════════

    public void openNewPlayerGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, NEW_PLAYER_GUI_SIZE,
                Component.text(NEW_PLAYER_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, NEW_PLAYER_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Misc",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        int kitSize = newPlayerManager.getStarterKitContents().length;
        gui.setItem(SLOT_NEW_PLAYER_KIT, createItem(
                Material.CHEST,
                "Starter Kit",
                List.of(
                        Component.text("Contents: ", NamedTextColor.GRAY)
                                .append(kitSize > 0
                                        ? Component.text(kitSize + " item stack" + (kitSize == 1 ? "" : "s"), NamedTextColor.GOLD)
                                        : Component.text("empty", NamedTextColor.RED)),
                        Component.text("Given to every player on first join", NamedTextColor.GRAY),
                        Component.text("Click to open the kit container", NamedTextColor.YELLOW),
                        Component.text("(drop items in, close to save)", NamedTextColor.DARK_GRAY)
                )));

        int charges = configManager.getNewPlayerSoftDeathCharges();
        gui.setItem(SLOT_NEW_PLAYER_SOFT_DEATH, createItem(
                charges > 0 ? Material.TOTEM_OF_UNDYING : Material.BARRIER,
                "Soft Death",
                List.of(
                        Component.text("Charges: ", NamedTextColor.GRAY)
                                .append(Component.text(String.valueOf(charges), charges > 0 ? NamedTextColor.GOLD : NamedTextColor.RED)),
                        Component.text("New players keep their inventory on", NamedTextColor.GRAY),
                        Component.text("death until their charges run out", NamedTextColor.GRAY),
                        Component.text("0 = disabled", NamedTextColor.DARK_GRAY),
                        Component.text("Left-click: +1   Right-click: -1", NamedTextColor.YELLOW)
                )));

        int grace = configManager.getNewPlayerGraceSeconds();
        gui.setItem(SLOT_NEW_PLAYER_GRACE, createItem(
                Material.CLOCK,
                "Grace Timer",
                List.of(
                        Component.text("Duration: ", NamedTextColor.GRAY)
                                .append(grace > 0
                                        ? Component.text(formatGrace(grace), NamedTextColor.GOLD)
                                        : Component.text("off", NamedTextColor.RED)),
                        Component.text("New players have PvP off this long", NamedTextColor.GRAY),
                        Component.text("When it ends, their soft deaths are", NamedTextColor.GRAY),
                        Component.text("removed too", NamedTextColor.GRAY),
                        Component.text("Click to type the duration in chat", NamedTextColor.YELLOW)
                )));

        showGui(player, GuiType.NEW_PLAYER, gui);
    }

    private void handleNewPlayerGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        switch (event.getSlot()) {
            case SLOT_BACK -> openMiscGui(player);
            case SLOT_NEW_PLAYER_KIT -> openStarterKitGui(player);
            case SLOT_NEW_PLAYER_SOFT_DEATH -> {
                int current = configManager.getNewPlayerSoftDeathCharges();
                int updated = event.getClick().isRightClick() ? Math.max(0, current - 1) : current + 1;
                configManager.setNewPlayerSoftDeathCharges(updated);
                configManager.save();
                playClickSound(player);
                player.sendMessage(Component.text("New-player soft-death charges set to ", NamedTextColor.GRAY)
                        .append(Component.text(String.valueOf(updated), NamedTextColor.GOLD)));
                openNewPlayerGui(player);
            }
            case SLOT_NEW_PLAYER_GRACE -> promptChatInput(player, ChatInput.NEW_PLAYER_GRACE,
                    "Type the new-player grace period in seconds in chat (0 = off):");
        }
    }

    /**
     * Opens the starter-kit container: a plain 27-slot chest pre-filled with the saved kit. Clicks
     * here are NOT cancelled (the OP freely arranges items); the contents are saved on close.
     */
    public void openStarterKitGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, STARTER_KIT_GUI_SIZE,
                Component.text(STARTER_KIT_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        gui.setContents(newPlayerManager.getStarterKitContents());
        showGui(player, GuiType.STARTER_KIT, gui);
        player.sendMessage(Component.text("Place items for the starter kit, then close to save.", NamedTextColor.AQUA));
    }

    /** Persists whatever the OP left in the starter-kit container. */
    private void saveStarterKit(Player player, Inventory inventory) {
        newPlayerManager.setStarterKitContents(inventory.getContents());
        player.sendMessage(Component.text("Starter kit saved.", NamedTextColor.GREEN));
    }

    private String formatGrace(int totalSeconds) {
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        if (minutes <= 0) return seconds + "s";
        return minutes + "m " + String.format("%02d", seconds) + "s";
    }

    // ═════════════════════════════════════════════════════
    //  Locator Bar sub-menu (Misc → right-click Locator Bar)
    // ═════════════════════════════════════════════════════

    public void openLocatorGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, LOCATOR_GUI_SIZE,
                Component.text(LOCATOR_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, LOCATOR_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Misc",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        gui.setItem(SLOT_LOCATOR_OVERWORLD,
                locatorDimensionIcon(Material.GRASS_BLOCK, "Overworld", configManager.isLocatorBarOverworld()));
        gui.setItem(SLOT_LOCATOR_NETHER,
                locatorDimensionIcon(Material.NETHERRACK, "The Nether", configManager.isLocatorBarNether()));
        gui.setItem(SLOT_LOCATOR_END,
                locatorDimensionIcon(Material.END_STONE, "The End", configManager.isLocatorBarEnd()));

        showGui(player, GuiType.LOCATOR, gui);
    }

    private ItemStack locatorDimensionIcon(Material icon, String name, boolean on) {
        return createItem(icon, name, List.of(
                statusLine("Locator bar: ", on, "ENABLED", "DISABLED"),
                Component.text("Only applies while the locator bar", NamedTextColor.DARK_GRAY),
                Component.text("itself is enabled", NamedTextColor.DARK_GRAY),
                clickToToggle()));
    }

    private void handleLocatorGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        switch (event.getSlot()) {
            case SLOT_BACK -> openMiscGui(player);
            case SLOT_LOCATOR_OVERWORLD -> {
                configManager.setLocatorBarOverworld(!configManager.isLocatorBarOverworld());
                applyLocatorChange(player, "Overworld", configManager.isLocatorBarOverworld());
            }
            case SLOT_LOCATOR_NETHER -> {
                configManager.setLocatorBarNether(!configManager.isLocatorBarNether());
                applyLocatorChange(player, "The Nether", configManager.isLocatorBarNether());
            }
            case SLOT_LOCATOR_END -> {
                configManager.setLocatorBarEnd(!configManager.isLocatorBarEnd());
                applyLocatorChange(player, "The End", configManager.isLocatorBarEnd());
            }
        }
    }

    /** Saves, re-applies the bar to everyone (each in their own dimension) and redraws the menu. */
    private void applyLocatorChange(Player player, String dimension, boolean on) {
        configManager.save();
        WorldRules.applyLocatorBar(configManager);
        playToggleSound(player, on);
        player.sendMessage(Component.text("Locator bar in ", NamedTextColor.GRAY)
                .append(Component.text(dimension, NamedTextColor.GOLD))
                .append(Component.text(" is now ", NamedTextColor.GRAY))
                .append(enabledText(on, "ENABLED", "DISABLED")));
        openLocatorGui(player);
    }

    /** Short "all / none / Overworld, Nether" summary for the Misc button lore. */
    private String locatorDimensionSummary() {
        List<String> on = new ArrayList<>();
        if (configManager.isLocatorBarOverworld()) on.add("Overworld");
        if (configManager.isLocatorBarNether()) on.add("Nether");
        if (configManager.isLocatorBarEnd()) on.add("End");
        if (on.isEmpty()) return "none";
        if (on.size() == 3) return "all";
        return String.join(", ", on);
    }

    // ═══════════════════════════════════════════════════════
    //  Recipes sub-menu (Misc → Recipes)
    // ═══════════════════════════════════════════════════════

    public void openRecipesGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, RECIPES_GUI_SIZE,
                Component.text(RECIPES_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, RECIPES_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Misc",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        gui.setItem(SLOT_RECIPES_GAPS, createItem(
                Material.GOLDEN_APPLE,
                "Easy Gaps",
                List.of(
                        statusLine("Status: ", configManager.isEasyGapsEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Cross of 4 gold ingots + 1 apple", NamedTextColor.GRAY),
                        clickToToggle()
                )));

        gui.setItem(SLOT_RECIPES_WEBS, createItem(
                Material.COBWEB,
                "Easy Webs",
                List.of(
                        statusLine("Status: ", configManager.isEasyWebsEnabled(), "ENABLED", "DISABLED"),
                        Component.text("An X of 5 string", NamedTextColor.GRAY),
                        clickToToggle()
                )));

        gui.setItem(SLOT_RECIPES_BREEZE, createItem(
                Material.BREEZE_ROD,
                "Breeze Rods",
                List.of(
                        statusLine("Status: ", configManager.isBreezeRodsEnabled(), "ENABLED", "DISABLED"),
                        Component.text("3 diamonds on the diagonal", NamedTextColor.GRAY),
                        Component.text("(top-right, centre, bottom-left)", NamedTextColor.DARK_GRAY),
                        Component.text("makes 4 breeze rods", NamedTextColor.GRAY),
                        clickToToggle()
                )));

        gui.setItem(SLOT_RECIPES_HARNESS, createItem(
                Material.BLACK_HARNESS,
                "Netherite Ghast Harness",
                List.of(
                        statusLine("Status: ", configManager.isGhastHarnessEnabled(), "ENABLED", "DISABLED"),
                        Component.text("A harness with 4 netherite ingots around it", NamedTextColor.GRAY),
                        Component.text("Turning it off only stops crafting", NamedTextColor.DARK_GRAY),
                        clickToToggle()
                )));

        gui.setItem(SLOT_RECIPES_PICKAXE, createItem(
                Material.DIAMOND_PICKAXE,
                "Amethyst Pickaxe",
                List.of(
                        statusLine("Status: ", configManager.isAmethystPickaxeEnabled(), "ENABLED", "DISABLED"),
                        Component.text("2 amethyst blocks, 1 diamond block,", NamedTextColor.GRAY),
                        Component.text("2 blaze rods, in a pickaxe shape", NamedTextColor.GRAY),
                        Component.text("Turning it off only stops crafting", NamedTextColor.DARK_GRAY),
                        clickToToggle()
                )));

        gui.setItem(SLOT_RECIPES_CUSTOM, createItem(
                Material.CRAFTING_TABLE,
                "Custom Recipes",
                List.of(
                        Component.text("Count: ", NamedTextColor.GRAY)
                                .append(Component.text(String.valueOf(customRecipeManager.ids().size()), NamedTextColor.GOLD)),
                        Component.text("Build your own shaped recipes", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )));

        showGui(player, GuiType.RECIPES, gui);
    }

    private void handleRecipesGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        switch (event.getSlot()) {
            case SLOT_BACK -> openMiscGui(player);
            case SLOT_RECIPES_GAPS -> {
                configManager.setEasyGapsEnabled(!configManager.isEasyGapsEnabled());
                applyRecipeToggle(player, "Easy Gaps", configManager.isEasyGapsEnabled());
            }
            case SLOT_RECIPES_WEBS -> {
                configManager.setEasyWebsEnabled(!configManager.isEasyWebsEnabled());
                applyRecipeToggle(player, "Easy Webs", configManager.isEasyWebsEnabled());
            }
            case SLOT_RECIPES_HARNESS -> {
                configManager.setGhastHarnessEnabled(!configManager.isGhastHarnessEnabled());
                applyRecipeToggle(player, "Netherite Ghast Harness", configManager.isGhastHarnessEnabled());
            }
            case SLOT_RECIPES_PICKAXE -> {
                configManager.setAmethystPickaxeEnabled(!configManager.isAmethystPickaxeEnabled());
                applyRecipeToggle(player, "Amethyst Pickaxe", configManager.isAmethystPickaxeEnabled());
            }
            case SLOT_RECIPES_CUSTOM -> openCustomRecipesGui(player);
            case SLOT_RECIPES_BREEZE -> {
                configManager.setBreezeRodsEnabled(!configManager.isBreezeRodsEnabled());
                applyRecipeToggle(player, "Breeze Rods", configManager.isBreezeRodsEnabled());
            }
        }
    }

    /** Saves, re-registers the optional recipes and redraws the menu. */
    private void applyRecipeToggle(Player player, String label, boolean on) {
        configManager.save();
        RecipeManager.apply(plugin, configManager);
        playToggleSound(player, on);
        player.sendMessage(Component.text(label + " is now ", NamedTextColor.GRAY)
                .append(enabledText(on, "ENABLED", "DISABLED")));
        openRecipesGui(player);
    }

    // ═══════════════════════════════════════════════════════
    //  Custom recipe builder (Misc → Recipes → Custom Recipes)
    // ═══════════════════════════════════════════════════════

    public void openCustomRecipesGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, CUSTOM_RECIPES_GUI_SIZE,
                Component.text(CUSTOM_RECIPES_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, CUSTOM_RECIPES_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Recipes",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        List<String> ids = customRecipeManager.ids();
        customRecipeEntries.put(player.getUniqueId(), ids);

        int[] slots = customRecipeSlots(ids.size());
        for (int i = 0; i < ids.size(); i++) {
            gui.setItem(slots[i], customRecipeIcon(ids.get(i)));
        }
        gui.setItem(slots[ids.size()], createItem(
                Material.LIME_DYE,
                "Add New Recipe",
                List.of(
                        Component.text("Lay out a 3x3 shape and a result", NamedTextColor.GRAY),
                        Component.text("Click to add", NamedTextColor.YELLOW)
                )));

        showGui(player, GuiType.CUSTOM_RECIPES, gui);
    }

    /** {@code count + 1} interior slots - one per recipe plus a trailing Add button. */
    private int[] customRecipeSlots(int count) {
        int[] slots = new int[count + 1];
        int slot = 10;
        for (int i = 0; i <= count; i++) {
            while (isBorderSlotFor(slot, CUSTOM_RECIPES_GUI_SIZE)) slot++;
            slots[i] = slot;
            slot++;
        }
        return slots;
    }

    private ItemStack customRecipeIcon(String id) {
        CustomRecipeManager.CustomRecipe recipe = customRecipeManager.get(id);
        ItemStack result = recipe == null ? null : recipe.result();
        if (result == null || result.getType().isAir()) {
            return createItem(Material.BARRIER, id, List.of(
                    Component.text("Broken recipe", NamedTextColor.RED)));
        }

        // Summarise the ingredients rather than redrawing the grid in lore.
        Map<Material, Integer> counts = new LinkedHashMap<>();
        for (Material material : recipe.grid()) {
            if (material == null || material.isAir()) continue;
            counts.merge(material, 1, Integer::sum);
        }

        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("Makes: ", NamedTextColor.GRAY)
                .append(Component.text(result.getAmount() + "x " + formatMaterialName(result.getType()), NamedTextColor.GOLD)));
        if (counts.isEmpty()) {
            lore.add(Component.text("No ingredients", NamedTextColor.RED));
        } else {
            lore.add(Component.text("Ingredients:", NamedTextColor.GRAY));
            for (Map.Entry<Material, Integer> entry : counts.entrySet()) {
                lore.add(Component.text("  " + entry.getValue() + "x " + formatMaterialName(entry.getKey()),
                        NamedTextColor.WHITE));
            }
        }
        lore.add(Component.text("Click to edit", NamedTextColor.YELLOW));
        lore.add(Component.text("Drop (Q): delete", NamedTextColor.YELLOW));
        return createItem(result.getType(), formatMaterialName(result.getType()), lore);
    }

    private void handleCustomRecipesGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();
        if (slot == SLOT_BACK) {
            openRecipesGui(player);
            return;
        }

        List<String> ids = customRecipeEntries.get(player.getUniqueId());
        if (ids == null) return;
        int[] slots = customRecipeSlots(ids.size());

        if (slot == slots[ids.size()]) {
            openCustomRecipeEditGui(player, "");
            return;
        }
        for (int i = 0; i < ids.size(); i++) {
            if (slots[i] != slot) continue;
            String id = ids.get(i);
            if (event.getClick() == org.bukkit.event.inventory.ClickType.DROP
                    || event.getClick() == org.bukkit.event.inventory.ClickType.CONTROL_DROP) {
                customRecipeManager.remove(id);
                playClickSound(player);
                player.sendMessage(Component.text("Deleted custom recipe ", NamedTextColor.GRAY)
                        .append(Component.text(id, NamedTextColor.GOLD)));
                openCustomRecipesGui(player);
            } else {
                openCustomRecipeEditGui(player, id);
            }
            return;
        }
    }

    /**
     * The recipe editor: a freely editable 3x3 grid plus a result slot. Everything the author places
     * is handed back when the menu closes - only the <em>materials</em> are recorded, so laying out a
     * recipe never costs items.
     */
    public void openCustomRecipeEditGui(Player player, String id) {
        Inventory gui = Bukkit.createInventory(null, CUSTOM_RECIPE_EDIT_GUI_SIZE,
                Component.text(CUSTOM_RECIPE_EDIT_GUI_TITLE, NamedTextColor.DARK_AQUA, TextDecoration.BOLD));

        ItemStack filler = createItem(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < CUSTOM_RECIPE_EDIT_GUI_SIZE; i++) gui.setItem(i, filler);
        for (int slot : CUSTOM_RECIPE_GRID_SLOTS) gui.setItem(slot, null);
        gui.setItem(SLOT_CUSTOM_RECIPE_RESULT, null);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Save & go back",
                List.of(Component.text("Click to save and return", NamedTextColor.YELLOW))));
        gui.setItem(SLOT_CUSTOM_RECIPE_INFO, createItem(Material.BOOK, "How this works",
                List.of(
                        Component.text("Place ingredients in the 3x3 grid", NamedTextColor.GRAY),
                        Component.text("and the finished item in the right slot", NamedTextColor.GRAY),
                        Component.text("Ingredients match by material only", NamedTextColor.DARK_GRAY),
                        Component.text("Your items are returned when you close", NamedTextColor.DARK_GRAY)
                )));

        // Pre-fill from the stored recipe so an edit starts from what is already there.
        CustomRecipeManager.CustomRecipe existing = id.isEmpty() ? null : customRecipeManager.get(id);
        if (existing != null) {
            Material[] grid = existing.grid();
            for (int i = 0; i < CUSTOM_RECIPE_GRID_SLOTS.length; i++) {
                if (grid[i] != null && !grid[i].isAir()) {
                    gui.setItem(CUSTOM_RECIPE_GRID_SLOTS[i], new ItemStack(grid[i]));
                }
            }
            gui.setItem(SLOT_CUSTOM_RECIPE_RESULT, existing.result());
        }

        customRecipeEditing.put(player.getUniqueId(), id);
        showGui(player, GuiType.CUSTOM_RECIPE_EDIT, gui);
        player.sendMessage(Component.text(
                "Lay out the shape and the result, then close or click the arrow to save.", NamedTextColor.AQUA));
    }

    private boolean isCustomRecipeEditSlot(int rawSlot) {
        if (rawSlot == SLOT_CUSTOM_RECIPE_RESULT) return true;
        for (int slot : CUSTOM_RECIPE_GRID_SLOTS) {
            if (slot == rawSlot) return true;
        }
        return false;
    }

    private void handleCustomRecipeEditClick(InventoryClickEvent event, Player player) {
        Inventory top = event.getView().getTopInventory();
        int raw = event.getRawSlot();

        // Raw-slot bounds rather than comparing Inventory references: raw slots below the top
        // inventory's size are the menu, everything at or above it is the player's own inventory.
        if (raw >= 0 && raw < top.getSize()) {
            if (isCustomRecipeEditSlot(raw)) return; // the 3x3 grid and the result slot are editable
            event.setCancelled(true);
            if (raw == SLOT_BACK) {
                saveCustomRecipeFromEditor(player, top);
                openCustomRecipesGui(player);
            }
            return;
        }

        // The author's own inventory stays fully usable - including shift-click, which can only ever
        // land in the grid/result slots because every other menu slot is already filled.
    }

    /**
     * Reads the grid and result out of the editor, stores the recipe, and hands every placed item
     * back to the author.
     */
    private void saveCustomRecipeFromEditor(Player player, Inventory top) {
        String id = customRecipeEditing.remove(player.getUniqueId());
        if (id == null) return;

        Material[] grid = new Material[9];
        List<ItemStack> toReturn = new ArrayList<>();
        boolean anyIngredient = false;
        for (int i = 0; i < CUSTOM_RECIPE_GRID_SLOTS.length; i++) {
            ItemStack placed = top.getItem(CUSTOM_RECIPE_GRID_SLOTS[i]);
            if (placed == null || placed.getType().isAir()) continue;
            grid[i] = placed.getType();
            anyIngredient = true;
            toReturn.add(placed);
            top.setItem(CUSTOM_RECIPE_GRID_SLOTS[i], null);
        }

        ItemStack result = top.getItem(SLOT_CUSTOM_RECIPE_RESULT);
        ItemStack resultCopy = (result == null || result.getType().isAir()) ? null : result.clone();
        if (result != null && !result.getType().isAir()) {
            toReturn.add(result);
            top.setItem(SLOT_CUSTOM_RECIPE_RESULT, null);
        }

        // Handing items back (and re-registering recipes) inside an inventory event desyncs the
        // client, which looks like a frozen inventory - so do it on the next tick and resync.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            for (ItemStack stack : toReturn) giveOrDrop(player, stack);
            player.updateInventory();
        });

        if (resultCopy == null || !anyIngredient) {
            player.sendMessage(Component.text(
                    "Recipe not saved: it needs at least one ingredient and a result.", NamedTextColor.RED));
            return;
        }

        String savedId = customRecipeManager.put(id.isEmpty() ? null : id, grid, resultCopy);
        playClickSound(player);
        player.sendMessage(Component.text("Saved custom recipe ", NamedTextColor.GRAY)
                .append(Component.text(savedId, NamedTextColor.GOLD))
                .append(Component.text(", which makes ", NamedTextColor.GRAY))
                .append(Component.text(resultCopy.getAmount() + "x " + formatMaterialName(resultCopy.getType()),
                        NamedTextColor.GOLD)));
    }

    public void openMiscGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, MISC_GUI_SIZE,
                Component.text(MISC_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));

        // Only the outer border layer - interior left empty
        drawOuterBorder(gui, MISC_GUI_SIZE);

        // Back button (top-left corner)
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Main Menu",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        gui.setItem(SLOT_MISC_START, createItem(
                Material.GREEN_BANNER,
                "Start Options",
                List.of(
                        Component.text("World border, countdown, steak", NamedTextColor.GRAY),
                        Component.text("& grace period for the start", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MISC_ITEM_LIMITS, createItem(
                Material.HOPPER,
                "Item Limits",
                List.of(
                        Component.text("Cap how many of an item a", NamedTextColor.GRAY),
                        Component.text("player can hold (0 = banned)", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MISC_RITUALS, createItem(
                Material.HEAVY_CORE,
                "Item Rituals",
                List.of(
                        Component.text("Gate crafting of an item behind", NamedTextColor.GRAY),
                        Component.text("a mace-style ritual", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MISC_STORAGE_BANS, createItem(
                Material.CHEST,
                "Storage Bans",
                List.of(
                        Component.text("Items that can't be put in chests,", NamedTextColor.GRAY),
                        Component.text("barrels, shulkers, frames, etc.", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MISC_NEW_PLAYER, createItem(
                Material.PLAYER_HEAD,
                "New Player Settings",
                List.of(
                        Component.text("Starter kit, soft-death charges", NamedTextColor.GRAY),
                        Component.text("& a PvP grace period for new players", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MISC_ENDER_GLOW, createItem(
                Material.ENDER_PEARL,
                "Ender Pearl Glow",
                List.of(
                        statusLine("Status: ", configManager.isEnderPearlGlowEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Throwing an ender pearl makes the", NamedTextColor.GRAY),
                        Component.text("thrower glow for 10 seconds", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_HEAD_DROPS, createItem(
                Material.PLAYER_HEAD,
                "Player Head Drops",
                List.of(
                        statusLine("Status: ", configManager.isPlayerHeadDropsEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Players drop their own head", NamedTextColor.GRAY),
                        Component.text("when they die", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_SPLASH_STRENGTH, createItem(
                Material.SPLASH_POTION,
                "Splash Strength II Buff",
                List.of(
                        statusLine("Status: ", configManager.isSplashStrengthBuffEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Duration: ", NamedTextColor.GRAY)
                                .append(Component.text(formatGrace(configManager.getSplashStrengthDurationSeconds()), NamedTextColor.GOLD)),
                        Component.text("Vanilla splash Strength II is 1:30", NamedTextColor.DARK_GRAY),
                        Component.text("Still scales with splash intensity", NamedTextColor.DARK_GRAY),
                        Component.text("Left-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("toggle on/off", NamedTextColor.WHITE)),
                        Component.text("Right-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("type the duration in chat", NamedTextColor.WHITE))
                )
        ));

        gui.setItem(SLOT_MISC_VILLAGER_DISCOUNT, createItem(
                Material.EMERALD,
                "Villager Loyalty Discount",
                List.of(
                        statusLine("Status: ", configManager.isVillagerTradeDiscountEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Per trade: ", NamedTextColor.GRAY)
                                .append(Component.text("-" + configManager.getVillagerTradeDiscountPerTrade(), NamedTextColor.GOLD)),
                        Component.text("Prices drop the more you trade with", NamedTextColor.GRAY),
                        Component.text("a villager (tracked per villager)", NamedTextColor.GRAY),
                        Component.text("Vanilla still floors any price at 1", NamedTextColor.DARK_GRAY),
                        Component.text("Left-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("toggle on/off", NamedTextColor.WHITE)),
                        Component.text("Right-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("type the per-trade amount", NamedTextColor.WHITE))
                )
        ));

        gui.setItem(SLOT_MISC_COBWEB_DECAY, createItem(
                Material.COBWEB,
                "Cobweb Decay",
                List.of(
                        statusLine("Status: ", configManager.isCobwebDecayEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Decays after: ", NamedTextColor.GRAY)
                                .append(Component.text(formatGrace(configManager.getCobwebDecaySeconds()), NamedTextColor.GOLD)),
                        Component.text("Only webs players place. Natural", NamedTextColor.DARK_GRAY),
                        Component.text("mineshaft webs are never removed", NamedTextColor.DARK_GRAY),
                        Component.text("Left-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("toggle on/off", NamedTextColor.WHITE)),
                        Component.text("Right-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("type the delay in chat", NamedTextColor.WHITE))
                )
        ));

        gui.setItem(SLOT_MISC_LOCATOR, createItem(
                Material.COMPASS,
                "Locator Bar",
                List.of(
                        statusLine("Status: ", configManager.isLocatorBarEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Dimensions: ", NamedTextColor.GRAY)
                                .append(Component.text(locatorDimensionSummary(), NamedTextColor.WHITE)),
                        Component.text("Left-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("toggle on/off", NamedTextColor.WHITE)),
                        Component.text("Right-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("per-dimension settings", NamedTextColor.WHITE))
                )
        ));

        gui.setItem(SLOT_MISC_SLEEP, createItem(
                Material.RED_BED,
                "One Player Sleep",
                List.of(
                        statusLine("Status: ", configManager.isOnePlayerSleepEnabled(), "ENABLED", "DISABLED"),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_BED_BOMB, createItem(
                Material.TNT,
                "Ban Bed Bombing",
                List.of(
                        statusLine("Status: ", configManager.isBanBedBombing(), "BANNED", "ALLOWED"),
                        Component.text("Blocks using beds in the Nether/End", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_VILLAGERS, createItem(
                Material.VILLAGER_SPAWN_EGG,
                "Ban Killing Villagers",
                List.of(
                        statusLine("Status: ", configManager.isBanKillingVillagers(), "BANNED", "ALLOWED"),
                        Component.text("Players can't damage villagers", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_NAKED, createItem(
                Material.LEATHER_CHESTPLATE,
                "Naked Protection",
                List.of(
                        statusLine("Status: ", configManager.isNakedProtectionEnabled(), "ENABLED", "DISABLED"),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_AFK, createItem(
                Material.GOLDEN_CHESTPLATE,
                "AFK Protection",
                List.of(
                        statusLine("Status: ", configManager.isAfkProtectionEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Toggle & set the AFK delay", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MISC_RECIPES, createItem(
                Material.CRAFTING_TABLE,
                "Recipes",
                List.of(
                        Component.text("Optional crafting recipes and your", NamedTextColor.GRAY),
                        Component.text("own custom recipes", NamedTextColor.GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MISC_END, createItem(
                Material.ENDER_EYE,
                "The End",
                List.of(
                        statusLine("Status: ", configManager.isEndOpen(), "OPEN", "CLOSED"),
                        Component.text("Blocks End portal travel when closed", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_NETHER, createItem(
                Material.NETHERRACK,
                "The Nether",
                List.of(
                        statusLine("Status: ", configManager.isNetherOpen(), "OPEN", "CLOSED"),
                        Component.text("Blocks Nether portal travel when closed", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_ARROWS, createItem(
                Material.ARROW,
                "Arrows",
                List.of(
                        statusLine("Status: ", configManager.isArrowsEnabled(), "ALLOWED", "BLOCKED"),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_DEATHBAN, createItem(
                configManager.isDeathBanEnabled() ? Material.WITHER_SKELETON_SKULL : Material.TOTEM_OF_UNDYING,
                "Death Ban",
                List.of(
                        statusLine("Status: ", configManager.isDeathBanEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Bans players when they die", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_GOLDEN_HEAD, createItem(
                Material.PLAYER_HEAD,
                "Golden Head Recipe",
                List.of(
                        statusLine("Status: ", configManager.isGoldenHeadEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Apple ringed by 8 gold nuggets", NamedTextColor.GRAY),
                        Component.text("Eat for Regen 5s + Absorption II 2m", NamedTextColor.DARK_GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_INVIS_NAMES, invisibilityPotionIcon(
                "Obfuscate Invisible Names",
                List.of(
                        statusLine("Status: ", configManager.isObfuscateInvisibleNames(), "ENABLED", "DISABLED"),
                        Component.text("Garbles an invisible player's or mob's", NamedTextColor.GRAY),
                        Component.text("name in death & kill messages", NamedTextColor.GRAY),
                        Component.text("Format: ", NamedTextColor.GRAY)
                                .append(Component.text(configManager.getObfuscateInvisibleNamesFormat(), NamedTextColor.WHITE)),
                        Component.text("Left: toggle  Right: edit format", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MISC_ALTARS, createItem(
                Material.ENCHANTING_TABLE,
                "Altars",
                List.of(
                        Component.text("Manage altar recipes", NamedTextColor.GRAY),
                        Component.text("Create with /alter create", NamedTextColor.DARK_GRAY),
                        Component.text("Click to open", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_MISC_VILLAGER_RESTOCK, createItem(
                Material.EMERALD,
                "Infinite Villager Restocks",
                List.of(
                        statusLine("Status: ", configManager.isInfiniteVillagerRestocks(), "ENABLED", "DISABLED"),
                        Component.text("Villager trades never lock out", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_IMMORTAL_DROPS, createItem(
                Material.NETHER_STAR,
                "Immortal Death Drops",
                List.of(
                        statusLine("Status: ", configManager.isImmortalDeathDrops(), "ENABLED", "DISABLED"),
                        Component.text("Items dropped on death never despawn", NamedTextColor.GRAY),
                        Component.text("and can't burn/blow up", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_STRING_DUPERS, createItem(
                Material.STRING,
                "String Dupers",
                List.of(
                        statusLine("Status: ", configManager.isStringDupersEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Re-enables tripwire string dupers", NamedTextColor.GRAY),
                        Component.text("Requires a server restart to apply", NamedTextColor.RED),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_VILLAGER_PICKUP, createItem(
                Material.VILLAGER_SPAWN_EGG,
                "Villager Pickup",
                List.of(
                        statusLine("Status: ", configManager.isVillagerPickup(), "ENABLED", "DISABLED"),
                        Component.text("Sneak + right-click a villager to pick", NamedTextColor.GRAY),
                        Component.text("it up; place the head to set it down", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_AUCTION, createItem(
                Material.GOLD_BLOCK,
                "Auction House (beta)",
                List.of(
                        statusLine("Status: ", configManager.isAuctionHouseEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Players buy & sell items with /ah", NamedTextColor.GRAY),
                        Component.text("Requires the economy to be enabled", NamedTextColor.DARK_GRAY),
                        clickToToggle()
                )
        ));

        gui.setItem(SLOT_MISC_ECONOMY, createItem(
                Material.SUNFLOWER,
                "Economy & Money (beta)",
                List.of(
                        statusLine("Status: ", configManager.isEconomyEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Kill rewards: ", NamedTextColor.GRAY)
                                .append(enabledText(configManager.isKillRewardEnabled(), "ON", "OFF")),
                        Component.text("Balance in tab list: ", NamedTextColor.GRAY)
                                .append(enabledText(configManager.isTablistBalanceEnabled(), "ON", "OFF")),
                        Component.text("Left: toggle economy", NamedTextColor.YELLOW),
                        Component.text("Right: toggle kill rewards", NamedTextColor.YELLOW)
                )
        ));

        showGui(player, GuiType.MISC, gui);
    }

    public void openMaceGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, MACE_GUI_SIZE,
                Component.text(MACE_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));

        // Only the outer border layer - interior left empty
        drawOuterBorder(gui, MACE_GUI_SIZE);

        // Back button (top-left corner)
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to PvP",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        // 1. Ritual toggle
        gui.setItem(SLOT_MACE_RITUAL, createItem(
                Material.HEAVY_CORE,
                "Ritual",
                List.of(
                        statusLine("Status: ", configManager.isMaceRitualEnabled(), "ENABLED", "DISABLED"),
                        clickToToggle()
                )
        ));

        // 2. Enchantment toggles (one per mace enchantment)
        List<String> enchants = ConfigManager.MACE_ENCHANTMENTS;
        for (int i = 0; i < enchants.size(); i++) {
            String name = enchants.get(i);
            boolean enabled = configManager.isMaceEnchantmentEnabled(name);
            gui.setItem(SLOT_MACE_ENCH_START + i, createItem(
                    enabled ? Material.ENCHANTED_BOOK : Material.BOOK,
                    formatEnchantName(name),
                    List.of(
                            statusLine("Status: ", enabled, "ENABLED", "DISABLED"),
                            Component.text("Stripped from equipped maces when disabled", NamedTextColor.DARK_GRAY),
                            clickToToggle()
                    )
            ));
        }

        // 3. Max maces (click to cycle 1-10 then unlimited)
        int max = configManager.getMaceMaxMaces();
        gui.setItem(SLOT_MACE_MAX, createItem(
                Material.MACE,
                "Max Maces",
                List.of(
                        Component.text("Limit: ", NamedTextColor.GRAY)
                                .append(Component.text(formatMaxMaces(max), NamedTextColor.GOLD)),
                        Component.text("Click to cycle: ", NamedTextColor.YELLOW)
                                .append(Component.text("1-10, Unlimited", NamedTextColor.WHITE))
                )
        ));

        // 4. Reset mace registry (action button)
        gui.setItem(SLOT_MACE_RESET, createItem(
                Material.BARRIER,
                "Reset Mace Registry",
                List.of(
                        Component.text("Registered maces: ", NamedTextColor.GRAY)
                                .append(Component.text(String.valueOf(maceManager.getTotalMaces()), NamedTextColor.GOLD)),
                        Component.text("Zeroes the count & ritual (keeps players' maces)", NamedTextColor.DARK_GRAY),
                        Component.text("Click to reset", NamedTextColor.YELLOW)
                )
        ));

        // 5. Ritual duration (type the new length in chat)
        gui.setItem(SLOT_MACE_RITUAL_DURATION, createItem(
                Material.CLOCK,
                "Ritual Duration",
                List.of(
                        Component.text("Length: ", NamedTextColor.GRAY)
                                .append(Component.text(formatRitualDuration(configManager.getMaceRitualDuration()), NamedTextColor.GOLD)),
                        Component.text("How long the ritual countdown lasts", NamedTextColor.DARK_GRAY),
                        Component.text("Click to type the duration (seconds) in chat", NamedTextColor.YELLOW)
                )
        ));

        // 6. Ban maces outright
        boolean maceBanned = configManager.isMaceBanned();
        gui.setItem(SLOT_MACE_BAN, createItem(
                maceBanned ? Material.BARRIER : Material.MACE,
                "Ban Maces",
                List.of(
                        statusLine("Status: ", maceBanned, "BANNED", "ALLOWED"),
                        Component.text("Blocks crafting, attacking with", NamedTextColor.GRAY),
                        Component.text("and picking up maces", NamedTextColor.GRAY),
                        clickToToggle()
                )
        ));

        showGui(player, GuiType.MACE, gui);
    }

    private void handleMaceGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot == SLOT_BACK) {
            openPvpGui(player);
            return;
        }

        if (slot == SLOT_MACE_RITUAL) {
            configManager.setMaceRitualEnabled(!configManager.isMaceRitualEnabled());
            configManager.save();
            playToggleSound(player, configManager.isMaceRitualEnabled());
            player.sendMessage(Component.text("Mace ritual is now ", NamedTextColor.GRAY)
                    .append(enabledText(configManager.isMaceRitualEnabled(), "ENABLED", "DISABLED")));
            openMaceGui(player);
            return;
        }

        List<String> enchants = ConfigManager.MACE_ENCHANTMENTS;
        if (slot >= SLOT_MACE_ENCH_START && slot < SLOT_MACE_ENCH_START + enchants.size()) {
            String name = enchants.get(slot - SLOT_MACE_ENCH_START);
            configManager.toggleMaceEnchantment(name);
            configManager.save();
            playToggleSound(player, configManager.isMaceEnchantmentEnabled(name));
            player.sendMessage(Component.text(formatEnchantName(name) + " maces are now ", NamedTextColor.GRAY)
                    .append(enabledText(configManager.isMaceEnchantmentEnabled(name), "ENABLED", "DISABLED")));
            openMaceGui(player);
            return;
        }

        if (slot == SLOT_MACE_MAX) {
            configManager.setMaceMaxMaces(nextMaxMaces(configManager.getMaceMaxMaces()));
            configManager.save();
            playClickSound(player);
            player.sendMessage(Component.text("Max maces set to ", NamedTextColor.GRAY)
                    .append(Component.text(formatMaxMaces(configManager.getMaceMaxMaces()), NamedTextColor.GOLD)));
            openMaceGui(player);
            return;
        }

        if (slot == SLOT_MACE_RITUAL_DURATION) {
            promptChatInput(player, ChatInput.MACE_RITUAL_DURATION,
                    "Type the mace ritual duration in seconds in chat:");
            return;
        }

        if (slot == SLOT_MACE_BAN) {
            configManager.setMaceBanned(!configManager.isMaceBanned());
            configManager.save();
            playToggleSound(player, configManager.isMaceBanned());
            player.sendMessage(Component.text("Maces are now ", NamedTextColor.GRAY)
                    .append(enabledText(!configManager.isMaceBanned(), "ALLOWED", "BANNED")));
            openMaceGui(player);
            return;
        }

        if (slot == SLOT_MACE_RESET) {
            maceManager.resetRegistry();
            player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 0.6f, 1.0f);
            player.sendMessage(Component.text("Mace registry reset to ", NamedTextColor.GRAY)
                    .append(Component.text("0", NamedTextColor.GOLD)));
            openMaceGui(player);
        }
    }

    /** Formats a ritual duration in seconds as a compact "Xm Ys" / "Xm" / "Ys" string. */
    private String formatRitualDuration(int seconds) {
        if (seconds < 60) return seconds + "s";
        int minutes = seconds / 60;
        int rem = seconds % 60;
        return rem == 0 ? minutes + "m" : minutes + "m " + rem + "s";
    }

    private int nextMaxMaces(int current) {
        if (current == -1) return 1;     // unlimited -> 1
        if (current >= 10) return -1;    // 10 -> unlimited
        if (current < 1) return 1;       // guard
        return current + 1;
    }

    private String formatMaxMaces(int max) {
        return max == -1 ? "Unlimited" : String.valueOf(max);
    }

    /**
     * Converts an enchantment key like WIND_BURST into "Wind Burst".
     */
    private String formatEnchantName(String name) {
        StringBuilder sb = new StringBuilder();
        for (String word : name.toLowerCase().split("_")) {
            if (word.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return sb.toString();
    }

    /**
     * Draws a single (outer) ring of glass panes around the edge of the inventory,
     * leaving the interior empty.
     */
    private void drawOuterBorder(Inventory gui, int size) {
        ItemStack border = createItem(Material.GRAY_STAINED_GLASS_PANE, " ");
        int rows = size / 9;
        for (int col = 0; col < 9; col++) {
            gui.setItem(col, border);                 // Top row
            gui.setItem((rows - 1) * 9 + col, border); // Bottom row
        }
        for (int row = 0; row < rows; row++) {
            gui.setItem(row * 9, border);     // Left column
            gui.setItem(row * 9 + 8, border); // Right column
        }
    }

    public void openPotionGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, POTION_GUI_SIZE,
                Component.text(POTION_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));

        // Only the outer border layer - interior left empty
        drawOuterBorder(gui, POTION_GUI_SIZE);

        List<PotionType> families = displayablePotionFamilies();
        int idx = 0;
        for (int s = 0; s < POTION_GUI_SIZE && idx < families.size(); s++) {
            if (isBorderSlot(s)) continue; // keep items inside the border
            gui.setItem(s, potionEntryIcon(families.get(idx)));
            idx++;
        }

        // Back button (top-left corner)
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to PvP",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        showGui(player, GuiType.POTIONS, gui);
    }

    private void handlePotionGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot == SLOT_BACK) {
            openPvpGui(player);
            return;
        }

        // Map the clicked slot back to a potion family using the same iteration as openPotionGui
        List<PotionType> families = displayablePotionFamilies();
        int idx = 0;
        for (int s = 0; s < POTION_GUI_SIZE && idx < families.size(); s++) {
            if (isBorderSlot(s)) continue;
            if (s == slot) {
                PotionType family = families.get(idx);
                boolean nowBanned;
                switch (event.getClick()) {
                    case RIGHT, SHIFT_RIGHT -> {                                     // strong (amplified)
                        configManager.toggleTier2(family);
                        nowBanned = configManager.isTier2Banned(family);
                    }
                    case DROP, CONTROL_DROP -> {                                     // both tiers
                        configManager.toggleFullBan(family);
                        nowBanned = configManager.isTier1Banned(family);
                    }
                    default -> {                                                     // base (left-click)
                        configManager.toggleTier1(family);
                        nowBanned = configManager.isTier1Banned(family);
                    }
                }
                configManager.save();
                playToggleSound(player, nowBanned);
                openPotionGui(player);
                return;
            }
            idx++;
        }
    }

    /**
     * A coloured potion icon for a base potion family, showing tier-1 / tier-2 ban state and the
     * three-action controls (left = tier 1, right = tier 2, drop = full ban).
     */
    private ItemStack potionEntryIcon(PotionType family) {
        boolean tier1 = configManager.isTier1Banned(family);
        boolean tier2 = configManager.isTier2Banned(family);
        List<Component> lore = List.of(
                Component.text("Tier 1 (Base + extended): ", NamedTextColor.GRAY)
                        .append(Component.text(tier1 ? "BANNED" : "Allowed", tier1 ? NamedTextColor.RED : NamedTextColor.GREEN)),
                Component.text("Tier 2 (Strong): ", NamedTextColor.GRAY)
                        .append(Component.text(tier2 ? "BANNED" : "Allowed", tier2 ? NamedTextColor.RED : NamedTextColor.GREEN)),
                Component.text("Left-click: ", NamedTextColor.YELLOW).append(Component.text("toggle Tier 1", NamedTextColor.WHITE)),
                Component.text("Right-click: ", NamedTextColor.YELLOW).append(Component.text("toggle Tier 2", NamedTextColor.WHITE)),
                Component.text("Drop (Q): ", NamedTextColor.YELLOW).append(Component.text("toggle full ban", NamedTextColor.WHITE))
        );
        ItemStack stack = createItem(Material.POTION, formatPotionFamily(family), lore);
        if (stack.getItemMeta() instanceof PotionMeta meta) {
            meta.setBasePotionType(family);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    /** A Potion of Invisibility icon (used for the Obfuscate Invisible Names toggle). */
    private ItemStack invisibilityPotionIcon(String name, List<Component> lore) {
        ItemStack stack = createItem(Material.POTION, name, lore);
        if (stack.getItemMeta() instanceof PotionMeta meta) {
            meta.setBasePotionType(PotionType.INVISIBILITY);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private boolean isBorderSlot(int slot) {
        int rows = POTION_GUI_SIZE / 9;
        int row = slot / 9, col = slot % 9;
        return row == 0 || row == rows - 1 || col == 0 || col == 8;
    }

    /**
     * Base potion families that have an actual brewable potion (so each entry shows its own
     * potion item). Includes Turtle Master; skips the empty base potions.
     */
    private List<PotionType> displayablePotionFamilies() {
        List<PotionType> list = new ArrayList<>();
        for (PotionType type : PotionType.values()) {
            String name = type.name();
            if (name.startsWith("LONG_") || name.startsWith("STRONG_")) continue; // base families only
            if (name.equals("WATER") || name.equals("MUNDANE")
                    || name.equals("THICK") || name.equals("AWKWARD")) continue;
            if (type.getPotionEffects().isEmpty()) continue;
            list.add(type);
        }
        return list;
    }

    /**
     * Converts a potion family name like FIRE_RESISTANCE into "Fire Resistance".
     */
    private String formatPotionFamily(PotionType family) {
        StringBuilder sb = new StringBuilder();
        for (String word : family.name().toLowerCase().split("_")) {
            if (word.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return sb.toString();
    }

    // ═══════════════════════════════════════════════════════
    //  Enchant Limits (per-enchant max level + ban)
    // ═══════════════════════════════════════════════════════

    /** All enchantments, sorted by key, for a stable GUI ordering. */
    private List<Enchantment> allEnchantments() {
        List<Enchantment> list = new ArrayList<>();
        for (Enchantment enchantment : Registry.ENCHANTMENT) {
            list.add(enchantment);
        }
        list.sort(Comparator.comparing(e -> e.getKey().getKey()));
        return list;
    }

    public void openEnchantGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, ENCHANT_GUI_SIZE,
                Component.text(ENCHANT_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));

        List<Enchantment> enchantments = allEnchantments();
        int count = Math.min(enchantments.size(), ENCHANT_GUI_SIZE - 1); // last slot = back button
        for (int i = 0; i < count; i++) {
            gui.setItem(i, enchantIcon(enchantments.get(i)));
        }

        gui.setItem(ENCHANT_GUI_SIZE - 1, createItem(Material.ARROW, "Back to PvP",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        showGui(player, GuiType.ENCHANT, gui);
    }

    private ItemStack enchantIcon(Enchantment enchantment) {
        boolean banned = configManager.isEnchantBanned(enchantment);
        List<Component> lore = new ArrayList<>();
        if (banned) {
            lore.add(Component.text("Status: ", NamedTextColor.GRAY)
                    .append(Component.text("BANNED", NamedTextColor.RED)));
        } else {
            lore.add(Component.text("Max Level: ", NamedTextColor.GRAY)
                    .append(Component.text(String.valueOf(configManager.getEnchantMax(enchantment)), NamedTextColor.GOLD)));
        }
        lore.add(Component.text("Left: +1  Right: -1", NamedTextColor.YELLOW));
        lore.add(Component.text("Drop: " + capitalize(banned ? "unban" : "ban"), NamedTextColor.YELLOW));
        return createItem(banned ? Material.BARRIER : Material.ENCHANTED_BOOK,
                formatEnchantName(enchantment.getKey().getKey()), lore);
    }

    private void handleEnchantGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();
        if (slot == ENCHANT_GUI_SIZE - 1) {
            openPvpGui(player);
            return;
        }

        List<Enchantment> enchantments = allEnchantments();
        int count = Math.min(enchantments.size(), ENCHANT_GUI_SIZE - 1);
        if (slot < 0 || slot >= count) return;

        Enchantment enchantment = enchantments.get(slot);
        switch (event.getClick()) {
            case DROP, CONTROL_DROP -> {
                configManager.toggleEnchantBanned(enchantment);
                playToggleSound(player, configManager.isEnchantBanned(enchantment));
            }
            case RIGHT, SHIFT_RIGHT -> {
                configManager.setEnchantMax(enchantment, configManager.getEnchantMax(enchantment) - 1);
                playClickSound(player);
            }
            default -> {
                configManager.setEnchantMax(enchantment, configManager.getEnchantMax(enchantment) + 1);
                playClickSound(player);
            }
        }
        configManager.save();
        openEnchantGui(player);
    }

    // ═══════════════════════════════════════════════════════
    //  Ban Netherite
    // ═══════════════════════════════════════════════════════

    public void openNetheriteGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, NETHERITE_GUI_SIZE,
                Component.text(NETHERITE_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, NETHERITE_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to PvP",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        gui.setItem(SLOT_NETHERITE_TOOLS, netheriteCategoryIcon("tools", Material.NETHERITE_PICKAXE, "Netherite Tools"));
        gui.setItem(SLOT_NETHERITE_ARMOR, netheriteCategoryIcon("armor", Material.NETHERITE_CHESTPLATE, "Netherite Armor"));
        gui.setItem(SLOT_NETHERITE_WEAPONS, netheriteCategoryIcon("weapons", Material.NETHERITE_SWORD, "Netherite Weapons"));
        gui.setItem(SLOT_NETHERITE_INGOT, netheriteCategoryIcon("ingot", Material.NETHERITE_INGOT, "Netherite Ingot"));
        gui.setItem(SLOT_NETHERITE_SCRAP, netheriteCategoryIcon("scrap", Material.NETHERITE_SCRAP, "Netherite Scrap"));
        gui.setItem(SLOT_NETHERITE_TEMPLATE, netheriteCategoryIcon("template", Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, "Netherite Upgrade Template"));

        showGui(player, GuiType.NETHERITE, gui);
    }

    private ItemStack netheriteCategoryIcon(String category, Material icon, String name) {
        List<Component> lore = new ArrayList<>();
        for (String banType : banTypesFor(category)) {
            boolean on = configManager.isNetheriteBan(category, banType);
            lore.add(Component.text(banTypeLabel(category, banType) + ": ", NamedTextColor.GRAY)
                    .append(Component.text(on ? "ON" : "OFF", on ? NamedTextColor.RED : NamedTextColor.DARK_GRAY)));
        }
        lore.add(Component.text("Click to manage", NamedTextColor.YELLOW));
        return createItem(icon, name, lore);
    }

    /**
     * Ban types shown for a category. Raw materials (ingot/scrap/template) aren't equipped, so they
     * only expose the applicable bans: the ingot a crafting ban; scrap a pickup / full ban; the
     * (duplicatable) upgrade template a crafting / pickup / full ban.
     */
    private List<String> banTypesFor(String category) {
        return switch (category) {
            case "ingot" -> List.of("ban-crafting");
            case "scrap" -> List.of("ban-all", "ban-pickup");
            case "template" -> List.of("ban-all", "ban-crafting", "ban-pickup");
            default -> ConfigManager.NETHERITE_BAN_TYPES;
        };
    }

    private int slotForBanType(String banType) {
        return switch (banType) {
            case "ban-all" -> SLOT_NB_ALL;
            case "ban-equipping" -> SLOT_NB_EQUIPPING;
            case "ban-crafting" -> SLOT_NB_CRAFTING;
            case "ban-pickup" -> SLOT_NB_PICKUP;
            default -> -1;
        };
    }

    /** "Ban Use" for tools/weapons (and the ingot label), "Ban Equipping" for armor. */
    private String banTypeLabel(String category, String banType) {
        return switch (banType) {
            case "ban-all" -> "Ban All";
            case "ban-equipping" -> category.equals("armor") ? "Ban Equipping" : "Ban Use";
            case "ban-crafting" -> "Ban Crafting";
            case "ban-pickup" -> "Ban Pickup";
            default -> banType;
        };
    }

    private void handleNetheriteGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();
        switch (slot) {
            case SLOT_BACK -> openPvpGui(player);
            case SLOT_NETHERITE_TOOLS -> openNetheriteCategoryGui(player, "tools");
            case SLOT_NETHERITE_ARMOR -> openNetheriteCategoryGui(player, "armor");
            case SLOT_NETHERITE_WEAPONS -> openNetheriteCategoryGui(player, "weapons");
            case SLOT_NETHERITE_INGOT -> openNetheriteCategoryGui(player, "ingot");
            case SLOT_NETHERITE_SCRAP -> openNetheriteCategoryGui(player, "scrap");
            case SLOT_NETHERITE_TEMPLATE -> openNetheriteCategoryGui(player, "template");
        }
    }

    public void openNetheriteCategoryGui(Player player, String category) {
        Inventory gui = Bukkit.createInventory(null, NETHERITE_GUI_SIZE,
                Component.text(NETHERITE_CAT_GUI_PREFIX + capitalize(category), NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, NETHERITE_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Ban Netherite",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        for (String banType : banTypesFor(category)) {
            gui.setItem(slotForBanType(banType), netheriteToggleIcon(category, banType));
        }

        netheriteCategory.put(player.getUniqueId(), category);
        showGui(player, GuiType.NETHERITE_CATEGORY, gui);
    }

    private ItemStack netheriteToggleIcon(String category, String banType) {
        boolean on = configManager.isNetheriteBan(category, banType);
        return createItem(on ? Material.BARRIER : Material.NETHERITE_INGOT, banTypeLabel(category, banType),
                List.of(
                        statusLine("Status: ", on, "ENABLED", "DISABLED"),
                        Component.text(banTypeDescription(category, banType), NamedTextColor.GRAY),
                        clickToToggle()
                ));
    }

    private void handleNetheriteCategoryClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();
        String category = netheriteCategory.get(player.getUniqueId());
        if (category == null) {
            openNetheriteGui(player);
            return;
        }
        if (slot == SLOT_BACK) {
            openNetheriteGui(player);
            return;
        }
        String banType = switch (slot) {
            case SLOT_NB_ALL -> "ban-all";
            case SLOT_NB_EQUIPPING -> "ban-equipping";
            case SLOT_NB_CRAFTING -> "ban-crafting";
            case SLOT_NB_PICKUP -> "ban-pickup";
            default -> null;
        };
        // Only act on ban types actually shown for this category (the ingot only has crafting)
        if (banType != null && banTypesFor(category).contains(banType)) {
            configManager.toggleNetheriteBan(category, banType);
            configManager.save();
            playToggleSound(player, configManager.isNetheriteBan(category, banType));
            openNetheriteCategoryGui(player, category);
        }
    }

    private String banTypeDescription(String category, String banType) {
        return switch (banType) {
            case "ban-all" -> "Bans crafting + equipping + pickup";
            case "ban-equipping" -> category.equals("armor")
                    ? "Blocks wearing only" : "Blocks holding / using only";
            case "ban-crafting" -> "Blocks crafting + smithing only";
            case "ban-pickup" -> "Blocks picking up from ground only";
            default -> "";
        };
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // ═══════════════════════════════════════════════════════
    //  Damage Limiters submenu
    // ═══════════════════════════════════════════════════════

    public void openDamageGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, DAMAGE_GUI_SIZE,
                Component.text(DAMAGE_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, DAMAGE_GUI_SIZE);

        List<String> limiters = ConfigManager.DAMAGE_LIMITERS;
        for (int i = 0; i < limiters.size(); i++) {
            gui.setItem(SLOT_DAMAGE_START + i, damageLimiterIcon(limiters.get(i)));
        }

        gui.setItem(SLOT_DAMAGE_BACK, createItem(Material.ARROW, "Back to PvP",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        showGui(player, GuiType.DAMAGE, gui);
    }

    private ItemStack damageLimiterIcon(String key) {
        double cap = configManager.getDamageLimit(key);
        String capText = cap >= 100.0 ? "No limit" : String.valueOf(cap);
        return createItem(damageLimiterMaterial(key), formatEnchantName(key),
                List.of(
                        Component.text("Max damage: ", NamedTextColor.GRAY)
                                .append(Component.text(capText, NamedTextColor.GOLD)),
                        Component.text("Left: +1  Right: -1", NamedTextColor.YELLOW)
                ));
    }

    private Material damageLimiterMaterial(String key) {
        return switch (key) {
            case "spear" -> Material.DIAMOND_SPEAR;
            case "mace" -> Material.MACE;
            case "tnt" -> Material.TNT;
            case "fall" -> Material.FEATHER;
            case "arrows" -> Material.ARROW;
            case "crystals" -> Material.END_CRYSTAL;
            case "anchors" -> Material.RESPAWN_ANCHOR;
            default -> Material.IRON_SWORD;
        };
    }

    private void handleDamageGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();
        if (slot == SLOT_DAMAGE_BACK) {
            openPvpGui(player);
            return;
        }
        List<String> limiters = ConfigManager.DAMAGE_LIMITERS;
        int index = slot - SLOT_DAMAGE_START;
        if (index < 0 || index >= limiters.size()) return;

        String key = limiters.get(index);
        double current = configManager.getDamageLimit(key);
        double next;
        if (event.getClick().isRightClick()) {
            // Decreasing from "No limit" (100) jumps straight to 20 rather than crawling down 1 at a time.
            next = current >= 100.0 ? 20.0 : current - 1.0;
        } else {
            // Increasing beyond 25 means "No limit" (100) rather than continuing 26, 27, ...
            next = current >= 25.0 ? 100.0 : current + 1.0;
        }
        configManager.setDamageLimit(key, next);
        configManager.save();
        playClickSound(player);
        openDamageGui(player);
    }

    // ═══════════════════════════════════════════════════════
    //  TNT Minecarts submenu
    // ═══════════════════════════════════════════════════════

    public void openTntMinecartSubmenu(Player player) {
        Inventory gui = Bukkit.createInventory(null, TNT_GUI_SIZE,
                Component.text(TNT_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, TNT_GUI_SIZE);

        // Option 1 - Cart Damage toggle
        gui.setItem(SLOT_TNT_DAMAGE, createItem(Material.TNT, "Cart Damage",
                List.of(
                        statusLine("Status: ", configManager.isTntCartDamageEnabled(), "ENABLED", "DISABLED"),
                        clickToToggle()
                )));

        // Option 2 - Max Damage cap
        gui.setItem(SLOT_TNT_MAXDAMAGE, createItem(Material.IRON_SWORD, "Max Damage",
                List.of(
                        Component.text("Current: ", NamedTextColor.GRAY)
                                .append(Component.text(String.valueOf(configManager.getTntCartMaxDamage()), NamedTextColor.GOLD)),
                        Component.text("Left click: +1  Right click: -1", NamedTextColor.YELLOW)
                )));

        // Back button
        gui.setItem(SLOT_TNT_BACK, createItem(Material.ARROW, "Back",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        showGui(player, GuiType.TNT, gui);
    }

    private void handleTntMinecartClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();
        boolean right = event.getClick().isRightClick();

        switch (slot) {
            case SLOT_TNT_DAMAGE -> {
                configManager.setTntCartDamageEnabled(!configManager.isTntCartDamageEnabled());
                configManager.save();
                playToggleSound(player, configManager.isTntCartDamageEnabled());
                openTntMinecartSubmenu(player);
            }
            case SLOT_TNT_MAXDAMAGE -> {
                double current = configManager.getTntCartMaxDamage();
                configManager.setTntCartMaxDamage(right ? current - 1.0 : current + 1.0);
                configManager.save();
                playClickSound(player);
                openTntMinecartSubmenu(player);
            }
            case SLOT_TNT_BACK -> openPvpGui(player);
        }
    }

    public void openSubGui(Player player, TrackedItem item) {
        Inventory gui = Bukkit.createInventory(null, SUB_GUI_SIZE,
                Component.text(SUB_GUI_TITLE + item.displayName, NamedTextColor.DARK_AQUA, TextDecoration.BOLD));

        ItemStack background = createItem(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < SUB_GUI_SIZE; i++) gui.setItem(i, background);

        // Back button
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Cooldowns",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        // ── Disable toggles ──
        // Items with a cooldown section keep their toggles on the top row; items without one
        // (the Elytra) drop them down a row so they sit centered in the middle of the menu.
        int toggleOffset = item.hasCooldowns ? 0 : 9;
        if (item.hasFullToggle && item.hasCombatToggle) {
            gui.setItem(SLOT_TOGGLE_LEFT + toggleOffset, createFullToggleItem(item));
            gui.setItem(SLOT_TOGGLE_RIGHT + toggleOffset, createCombatToggleItem(item));
        } else if (item.hasFullToggle) {
            gui.setItem(SLOT_TOGGLE_CENTER + toggleOffset, createFullToggleItem(item));
        } else if (item.hasCombatToggle) {
            gui.setItem(SLOT_TOGGLE_CENTER + toggleOffset, createCombatToggleItem(item));
        }

        // ── Cooldown editing (centered) ──
        if (item.hasCooldowns) {
            boolean isCombat = selectedCombatCooldown.getOrDefault(player.getUniqueId(), false);
            int normalCooldown = getNormalCooldown(item);
            int combatCooldown = getCombatCooldown(item);

            gui.setItem(SLOT_NORMAL_CD, createItem(
                    Material.CLOCK,
                    "Out of Combat Cooldown",
                    List.of(
                            Component.text("Value: ", NamedTextColor.GRAY)
                                    .append(Component.text(normalCooldown + "s", NamedTextColor.GREEN)),
                            Component.text("Click to select for editing", NamedTextColor.YELLOW)
                    ),
                    !isCombat
            ));

            gui.setItem(SLOT_INFO, createItem(item.material, item.displayName,
                    List.of(
                            Component.text("Editing: ", NamedTextColor.GRAY)
                                    .append(Component.text(isCombat ? "In Combat" : "Out of Combat",
                                            isCombat ? NamedTextColor.RED : NamedTextColor.GREEN)),
                            Component.text("Use the buttons below to adjust", NamedTextColor.DARK_GRAY)
                    )
            ));

            gui.setItem(SLOT_COMBAT_CD, createItem(
                    Material.CLOCK,
                    "In Combat Cooldown",
                    List.of(
                            Component.text("Value: ", NamedTextColor.GRAY)
                                    .append(Component.text(combatCooldown + "s", NamedTextColor.RED)),
                            Component.text("Click to select for editing", NamedTextColor.YELLOW)
                    ),
                    isCombat
            ));

            // Adjustment buttons (centered around the middle column)
            gui.setItem(SLOT_MINUS_10, createItem(Material.RED_CONCRETE, "-10 seconds", List.of()));
            gui.setItem(SLOT_MINUS_5, createItem(Material.RED_CONCRETE, "-5 seconds", List.of()));
            gui.setItem(SLOT_MINUS_1, createItem(Material.RED_CONCRETE, "-1 second", List.of()));
            gui.setItem(SLOT_PLUS_1, createItem(Material.GREEN_CONCRETE, "+1 second", List.of()));
            gui.setItem(SLOT_PLUS_5, createItem(Material.GREEN_CONCRETE, "+5 seconds", List.of()));
            gui.setItem(SLOT_PLUS_10, createItem(Material.GREEN_CONCRETE, "+10 seconds", List.of()));
        }

        subEditors.put(player.getUniqueId(), item);
        simpleEditors.remove(player.getUniqueId());

        showGui(player, GuiType.SUB, gui);
    }

    /**
     * Management sub-menu for a single-value cooldown (shield / gapple). Mirrors the {@link
     * #openSubGui} layout - back button, a centered info icon and the same ±10/±5/±1 adjustment
     * buttons - but without the normal/combat split or toggles those items don't have.
     */
    public void openSimpleCooldownGui(Player player, SimpleCooldown cd) {
        Inventory gui = Bukkit.createInventory(null, SUB_GUI_SIZE,
                Component.text(SUB_GUI_TITLE + cd.displayName, NamedTextColor.DARK_AQUA, TextDecoration.BOLD));

        ItemStack background = createItem(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < SUB_GUI_SIZE; i++) gui.setItem(i, background);

        // Back button
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Cooldowns",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        // ── Normal / combat cooldown selectors (centered, mirroring the combat-item sub-menu) ──
        boolean isCombat = selectedCombatCooldown.getOrDefault(player.getUniqueId(), false);

        gui.setItem(SLOT_NORMAL_CD, createItem(
                Material.CLOCK,
                "Out of Combat Cooldown",
                List.of(
                        Component.text("Value: ", NamedTextColor.GRAY)
                                .append(Component.text(simpleValueText(cd, getSimpleNormal(cd)), NamedTextColor.GREEN)),
                        Component.text("Click to select for editing", NamedTextColor.YELLOW)
                ),
                !isCombat
        ));

        gui.setItem(SLOT_INFO, createItem(cd.material, cd.displayName,
                List.of(
                        Component.text("Editing: ", NamedTextColor.GRAY)
                                .append(Component.text(isCombat ? "In Combat" : "Out of Combat",
                                        isCombat ? NamedTextColor.RED : NamedTextColor.GREEN)),
                        Component.text(cd.description, NamedTextColor.DARK_GRAY)
                )));

        gui.setItem(SLOT_COMBAT_CD, createItem(
                Material.CLOCK,
                "In Combat Cooldown",
                List.of(
                        Component.text("Value: ", NamedTextColor.GRAY)
                                .append(Component.text(simpleValueText(cd, getSimpleCombat(cd)), NamedTextColor.RED)),
                        Component.text("Click to select for editing", NamedTextColor.YELLOW)
                ),
                isCombat
        ));

        // Adjustment buttons (centered around the middle column)
        gui.setItem(SLOT_MINUS_10, createItem(Material.RED_CONCRETE, "-10 " + cd.unitPlural, List.of()));
        gui.setItem(SLOT_MINUS_5, createItem(Material.RED_CONCRETE, "-5 " + cd.unitPlural, List.of()));
        gui.setItem(SLOT_MINUS_1, createItem(Material.RED_CONCRETE, "-1 " + cd.unitSingular, List.of()));
        gui.setItem(SLOT_PLUS_1, createItem(Material.GREEN_CONCRETE, "+1 " + cd.unitSingular, List.of()));
        gui.setItem(SLOT_PLUS_5, createItem(Material.GREEN_CONCRETE, "+5 " + cd.unitPlural, List.of()));
        gui.setItem(SLOT_PLUS_10, createItem(Material.GREEN_CONCRETE, "+10 " + cd.unitPlural, List.of()));

        simpleEditors.put(player.getUniqueId(), cd);
        subEditors.remove(player.getUniqueId());

        showGui(player, GuiType.SIMPLE_COOLDOWN, gui);
    }

    // ═══════════════════════════════════════════════════════
    //  Event Handling
    // ═══════════════════════════════════════════════════════

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        // These are OP-only admin menus. Dispatch must be gated on the plugin having
        // actually opened a GUI for this player - never on the window title alone.
        // Otherwise any player could rename a chest to "SMP Utils" so its title matches
        // MAIN_GUI_TITLE below, and the button handlers would hand them the full menu
        // (and every submenu) without OP. Every legitimate open path records an entry in
        // openGuis and originates from the OP-gated /smputils command, so this closes the hole.
        if (!player.isOp() || !openGuis.containsKey(player.getUniqueId())) return;

        String title = getPlainTitle(event.getView().title());
        if (title == null) return;

        if (title.equals(MAIN_GUI_TITLE)) {
            handleMainGuiClick(event, player);
        } else if (title.equals(COOLDOWNS_GUI_TITLE)) {
            handleCooldownsGuiClick(event, player);
        } else if (title.equals(PVP_GUI_TITLE)) {
            handlePvpGuiClick(event, player);
        } else if (title.equals(PVP_TIMER_GUI_TITLE)) {
            handlePvpTimerSubmenuClick(event, player);
        } else if (title.equals(MISC_GUI_TITLE)) {
            handleMiscGuiClick(event, player);
        } else if (title.equals(BYPASS_GUI_TITLE)) {
            handleBypassGuiClick(event, player);
        } else if (title.equals(TEAMS_GUI_TITLE)) {
            handleTeamsGuiClick(event, player);
        } else if (title.equals(TEAM_LIST_GUI_TITLE)) {
            handleTeamListClick(event, player);
        } else if (title.equals(TEAM_EDIT_GUI_TITLE)) {
            handleTeamEditClick(event, player);
        } else if (title.equals(START_GUI_TITLE)) {
            handleStartGuiClick(event, player);
        } else if (title.equals(AFK_GUI_TITLE)) {
            handleAfkGuiClick(event, player);
        } else if (title.equals(LOCATOR_GUI_TITLE)) {
            handleLocatorGuiClick(event, player);
        } else if (title.equals(RECIPES_GUI_TITLE)) {
            handleRecipesGuiClick(event, player);
        } else if (title.equals(CUSTOM_RECIPES_GUI_TITLE)) {
            handleCustomRecipesGuiClick(event, player);
        } else if (title.equals(CUSTOM_RECIPE_EDIT_GUI_TITLE)) {
            handleCustomRecipeEditClick(event, player);
        } else if (title.equals(NEW_PLAYER_GUI_TITLE)) {
            handleNewPlayerGuiClick(event, player);
        } else if (title.equals(STARTER_KIT_GUI_TITLE)) {
            // Intentionally NOT cancelled: the starter-kit container is freely editable. Contents
            // are saved in onInventoryClose. Nothing to dispatch here.
            return;
        } else if (title.equals(ALTARS_GUI_TITLE)) {
            handleAltarsGuiClick(event, player);
        } else if (title.equals(ALTAR_EDIT_GUI_TITLE)) {
            handleAltarEditClick(event, player);
        } else if (title.equals(POTION_GUI_TITLE)) {
            handlePotionGuiClick(event, player);
        } else if (title.equals(MACE_GUI_TITLE)) {
            handleMaceGuiClick(event, player);
        } else if (title.equals(ENCHANT_GUI_TITLE)) {
            handleEnchantGuiClick(event, player);
        } else if (title.equals(TNT_GUI_TITLE)) {
            handleTntMinecartClick(event, player);
        } else if (title.equals(DAMAGE_GUI_TITLE)) {
            handleDamageGuiClick(event, player);
        } else if (title.equals(NETHERITE_GUI_TITLE)) {
            handleNetheriteGuiClick(event, player);
        } else if (title.equals(ITEM_LIMITS_GUI_TITLE)) {
            handleItemLimitsGuiClick(event, player);
        } else if (title.equals(ITEM_LIMIT_ADD_GUI_TITLE)) {
            handleItemLimitAddClick(event, player);
        } else if (title.equals(RITUALS_GUI_TITLE)) {
            handleRitualsGuiClick(event, player);
        } else if (title.equals(RITUAL_ADD_GUI_TITLE)) {
            handleRitualAddClick(event, player);
        } else if (title.equals(STORAGE_BANS_GUI_TITLE)) {
            handleStorageBansGuiClick(event, player);
        } else if (title.equals(STORAGE_BAN_ADD_GUI_TITLE)) {
            handleStorageBanAddClick(event, player);
        } else if (title.startsWith(RITUAL_EDIT_GUI_PREFIX)) {
            handleRitualEditClick(event, player);
        } else if (title.startsWith(NETHERITE_CAT_GUI_PREFIX)) {
            handleNetheriteCategoryClick(event, player);
        } else if (title.startsWith(ITEM_LIMIT_EDIT_GUI_PREFIX)) {
            handleItemLimitEditClick(event, player);
        } else if (title.startsWith(SUB_GUI_TITLE)) {
            handleSubGuiClick(event, player);
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            UUID uuid = player.getUniqueId();
            // Don't clear state if we're transitioning between GUIs
            if (transitioning.contains(uuid)) return;
            // Closing the Add Item Limit menu (e.g. via Esc) - hand back whatever the player
            // left in the input slot so the item isn't lost.
            GuiType open = openGuis.get(uuid);
            if (open == GuiType.ITEM_LIMIT_ADD || open == GuiType.RITUAL_ADD || open == GuiType.STORAGE_BAN_ADD) {
                returnItemLimitInput(player, event.getInventory());
            }
            // Closing the starter-kit container saves whatever the OP arranged inside it.
            if (open == GuiType.STARTER_KIT) {
                saveStarterKit(player, event.getInventory());
            }
            // Closing the recipe editor saves the layout and returns the author's items.
            if (open == GuiType.CUSTOM_RECIPE_EDIT) {
                saveCustomRecipeFromEditor(player, event.getInventory());
            }
            subEditors.remove(uuid);
            simpleEditors.remove(uuid);
            selectedCombatCooldown.remove(uuid);
            netheriteCategory.remove(uuid);
            customRecipeEntries.remove(uuid);
            customRecipeEditing.remove(uuid);
            altarListEntries.remove(uuid);
            itemLimitEntries.remove(uuid);
            bypassEntries.remove(uuid);
            teamListPage.remove(uuid);
            teamListEntries.remove(uuid);
            teamEditing.remove(uuid);
            itemLimitEditing.remove(uuid);
            ritualEntries.remove(uuid);
            ritualEditing.remove(uuid);
            storageBanEntries.remove(uuid);
            openGuis.remove(uuid);
        }
    }

    private void handleMainGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();

        switch (slot) {
            case SLOT_MAIN_COOLDOWNS -> openCooldownsGui(player);
            case SLOT_MAIN_PVP -> openPvpGui(player);
            case SLOT_MAIN_MISC -> openMiscGui(player);
            case SLOT_MAIN_BYPASS -> openBypassGui(player);
            case SLOT_MAIN_TEAMS -> openTeamsGui(player);
        }
    }

    /**
     * Announces a dimension state change to the whole server: an on-screen title plus a
     * thematic sound played to every online player.
     */
    private void announceDimension(String name, boolean open, Sound sound) {
        Component heading = Component.text(name + " is " + (open ? "Open" : "Closed"),
                open ? NamedTextColor.GREEN : NamedTextColor.RED, TextDecoration.BOLD);
        Component subtitle = Component.text(open ? "Travel is now allowed" : "Travel is now blocked",
                NamedTextColor.GRAY);
        Title title = Title.title(heading, subtitle,
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofSeconds(1)));

        for (Player online : Bukkit.getOnlinePlayers()) {
            online.showTitle(title);
            online.playSound(online.getLocation(), sound, 1.0f, 1.0f);
        }
    }

    private void handleMiscGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();

        switch (slot) {
            case SLOT_BACK -> openMainGui(player);
            case SLOT_MISC_START -> openStartGui(player);
            case SLOT_MISC_ITEM_LIMITS -> openItemLimitsGui(player);
            case SLOT_MISC_RITUALS -> openRitualsGui(player);
            case SLOT_MISC_STORAGE_BANS -> openStorageBansGui(player);
            case SLOT_MISC_NEW_PLAYER -> openNewPlayerGui(player);
            case SLOT_MISC_ENDER_GLOW -> {
                configManager.setEnderPearlGlowEnabled(!configManager.isEnderPearlGlowEnabled());
                configManager.save();
                playToggleSound(player, configManager.isEnderPearlGlowEnabled());
                player.sendMessage(Component.text("Ender pearl glow is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isEnderPearlGlowEnabled(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_HEAD_DROPS -> {
                configManager.setPlayerHeadDropsEnabled(!configManager.isPlayerHeadDropsEnabled());
                configManager.save();
                playToggleSound(player, configManager.isPlayerHeadDropsEnabled());
                player.sendMessage(Component.text("Player head drops are now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isPlayerHeadDropsEnabled(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_SPLASH_STRENGTH -> {
                if (event.getClick().isRightClick()) {
                    promptChatInput(player, ChatInput.SPLASH_STRENGTH,
                            "Type how many seconds splash Strength II should last in chat:");
                    return;
                }
                configManager.setSplashStrengthBuffEnabled(!configManager.isSplashStrengthBuffEnabled());
                configManager.save();
                playToggleSound(player, configManager.isSplashStrengthBuffEnabled());
                player.sendMessage(Component.text("Splash Strength II buff is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isSplashStrengthBuffEnabled(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_VILLAGER_DISCOUNT -> {
                if (event.getClick().isRightClick()) {
                    promptChatInput(player, ChatInput.VILLAGER_DISCOUNT,
                            "Type how many items to knock off per trade in chat:");
                    return;
                }
                configManager.setVillagerTradeDiscountEnabled(!configManager.isVillagerTradeDiscountEnabled());
                configManager.save();
                playToggleSound(player, configManager.isVillagerTradeDiscountEnabled());
                player.sendMessage(Component.text("Villager loyalty discount is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isVillagerTradeDiscountEnabled(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_COBWEB_DECAY -> {
                if (event.getClick().isRightClick()) {
                    promptChatInput(player, ChatInput.COBWEB_DECAY,
                            "Type how many seconds a placed cobweb should last in chat:");
                    return;
                }
                configManager.setCobwebDecayEnabled(!configManager.isCobwebDecayEnabled());
                configManager.save();
                playToggleSound(player, configManager.isCobwebDecayEnabled());
                player.sendMessage(Component.text("Cobweb decay is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isCobwebDecayEnabled(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_LOCATOR -> {
                if (event.getClick().isRightClick()) {
                    openLocatorGui(player);
                    return;
                }
                configManager.setLocatorBarEnabled(!configManager.isLocatorBarEnabled());
                configManager.save();
                WorldRules.applyLocatorBar(configManager);
                playToggleSound(player, configManager.isLocatorBarEnabled());
                player.sendMessage(Component.text("Locator Bar is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isLocatorBarEnabled(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_SLEEP -> {
                configManager.setOnePlayerSleepEnabled(!configManager.isOnePlayerSleepEnabled());
                configManager.save();
                WorldRules.applyOnePlayerSleep(configManager);
                playToggleSound(player, configManager.isOnePlayerSleepEnabled());
                player.sendMessage(Component.text("One Player Sleep is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isOnePlayerSleepEnabled(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_BED_BOMB -> {
                configManager.setBanBedBombing(!configManager.isBanBedBombing());
                configManager.save();
                playToggleSound(player, configManager.isBanBedBombing());
                player.sendMessage(Component.text("Bed bombing is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isBanBedBombing(), "BANNED", "ALLOWED")));
                openMiscGui(player);
            }
            case SLOT_MISC_VILLAGERS -> {
                configManager.setBanKillingVillagers(!configManager.isBanKillingVillagers());
                configManager.save();
                playToggleSound(player, configManager.isBanKillingVillagers());
                player.sendMessage(Component.text("Killing villagers is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isBanKillingVillagers(), "BANNED", "ALLOWED")));
                openMiscGui(player);
            }
            case SLOT_MISC_NAKED -> {
                configManager.setNakedProtectionEnabled(!configManager.isNakedProtectionEnabled());
                configManager.save();
                playToggleSound(player, configManager.isNakedProtectionEnabled());
                player.sendMessage(Component.text("Naked Protection is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isNakedProtectionEnabled(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_AFK -> openAfkGui(player);
            case SLOT_MISC_RECIPES -> openRecipesGui(player);
            case SLOT_MISC_END -> {
                configManager.setEndOpen(!configManager.isEndOpen());
                configManager.save();
                announceDimension("The End", configManager.isEndOpen(), Sound.ENTITY_ENDER_DRAGON_GROWL);
                openMiscGui(player);
            }
            case SLOT_MISC_NETHER -> {
                configManager.setNetherOpen(!configManager.isNetherOpen());
                configManager.save();
                announceDimension("The Nether", configManager.isNetherOpen(), Sound.ENTITY_ENDER_DRAGON_GROWL);
                openMiscGui(player);
            }
            case SLOT_MISC_ARROWS -> {
                configManager.setArrowsEnabled(!configManager.isArrowsEnabled());
                configManager.save();
                playToggleSound(player, configManager.isArrowsEnabled());
                player.sendMessage(Component.text("Arrows are now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isArrowsEnabled(), "ALLOWED", "BLOCKED")));
                openMiscGui(player);
            }
            case SLOT_MISC_DEATHBAN -> {
                configManager.setDeathBanEnabled(!configManager.isDeathBanEnabled());
                configManager.save();
                playToggleSound(player, configManager.isDeathBanEnabled());
                player.sendMessage(Component.text("Death Ban is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isDeathBanEnabled(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_GOLDEN_HEAD -> {
                configManager.setGoldenHeadEnabled(!configManager.isGoldenHeadEnabled());
                configManager.save();
                RecipeManager.apply(plugin, configManager);
                playToggleSound(player, configManager.isGoldenHeadEnabled());
                player.sendMessage(Component.text("Golden Head recipe is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isGoldenHeadEnabled(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_INVIS_NAMES -> {
                if (event.getClick().isRightClick()) {
                    // Right-click edits the replacement format via chat input.
                    promptChatInput(player, ChatInput.INVIS_FORMAT,
                            "Type the obfuscation format (%name% = real name, & colour codes). Current: "
                                    + configManager.getObfuscateInvisibleNamesFormat());
                } else {
                    configManager.setObfuscateInvisibleNames(!configManager.isObfuscateInvisibleNames());
                    configManager.save();
                    playToggleSound(player, configManager.isObfuscateInvisibleNames());
                    player.sendMessage(Component.text("Obfuscate invisible names is now ", NamedTextColor.GRAY)
                            .append(enabledText(configManager.isObfuscateInvisibleNames(), "ENABLED", "DISABLED")));
                    openMiscGui(player);
                }
            }
            case SLOT_MISC_ALTARS -> openAltarsGui(player);
            case SLOT_MISC_VILLAGER_RESTOCK -> {
                configManager.setInfiniteVillagerRestocks(!configManager.isInfiniteVillagerRestocks());
                configManager.save();
                // Turning it on clears any existing demand-based price inflation right away.
                if (configManager.isInfiniteVillagerRestocks()) {
                    VillagerRestockListener.normalizeLoadedVillagers();
                }
                playToggleSound(player, configManager.isInfiniteVillagerRestocks());
                player.sendMessage(Component.text("Infinite villager restocks is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isInfiniteVillagerRestocks(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_IMMORTAL_DROPS -> {
                configManager.setImmortalDeathDrops(!configManager.isImmortalDeathDrops());
                configManager.save();
                playToggleSound(player, configManager.isImmortalDeathDrops());
                player.sendMessage(Component.text("Immortal death drops is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isImmortalDeathDrops(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_STRING_DUPERS -> {
                configManager.setStringDupersEnabled(!configManager.isStringDupersEnabled());
                configManager.save();
                playToggleSound(player, configManager.isStringDupersEnabled());
                player.sendMessage(Component.text("String dupers is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isStringDupersEnabled(), "ENABLED", "DISABLED"))
                        .append(Component.text(". Restart the server to apply.", NamedTextColor.RED)));
                openMiscGui(player);
            }
            case SLOT_MISC_VILLAGER_PICKUP -> {
                configManager.setVillagerPickup(!configManager.isVillagerPickup());
                configManager.save();
                playToggleSound(player, configManager.isVillagerPickup());
                player.sendMessage(Component.text("Villager pickup is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isVillagerPickup(), "ENABLED", "DISABLED")));
                openMiscGui(player);
            }
            case SLOT_MISC_AUCTION -> {
                configManager.setAuctionHouseEnabled(!configManager.isAuctionHouseEnabled());
                configManager.save();
                playToggleSound(player, configManager.isAuctionHouseEnabled());
                player.sendMessage(Component.text("Auction House is now ", NamedTextColor.GRAY)
                        .append(enabledText(configManager.isAuctionHouseEnabled(), "ENABLED", "DISABLED")));
                if (configManager.isAuctionHouseEnabled() && !configManager.isEconomyEnabled()) {
                    player.sendMessage(Component.text("Note: the economy is disabled. Enable it for the auction house to work.", NamedTextColor.RED));
                }
                openMiscGui(player);
            }
            case SLOT_MISC_ECONOMY -> {
                if (event.getClick().isRightClick()) {
                    configManager.setKillRewardEnabled(!configManager.isKillRewardEnabled());
                    configManager.save();
                    playToggleSound(player, configManager.isKillRewardEnabled());
                    player.sendMessage(Component.text("Kill rewards are now ", NamedTextColor.GRAY)
                            .append(enabledText(configManager.isKillRewardEnabled(), "ENABLED", "DISABLED")));
                } else {
                    configManager.setEconomyEnabled(!configManager.isEconomyEnabled());
                    configManager.save();
                    playToggleSound(player, configManager.isEconomyEnabled());
                    player.sendMessage(Component.text("Economy is now ", NamedTextColor.GRAY)
                            .append(enabledText(configManager.isEconomyEnabled(), "ENABLED", "DISABLED")));
                }
                openMiscGui(player);
            }
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Altars list (Misc → Altars) - click an altar to manage it
    // ═══════════════════════════════════════════════════════

    public void openAltarsGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, ALTARS_GUI_SIZE,
                Component.text(ALTARS_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, ALTARS_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Misc",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        List<AltarManager.AltarKey> keys = new ArrayList<>(altarManager.getAltarKeys());
        altarListEntries.put(player.getUniqueId(), keys);

        int slot = 10;
        for (AltarManager.AltarKey key : keys) {
            if (slot >= ALTARS_GUI_SIZE - 1) break;
            while (isBorderSlotFor(slot, ALTARS_GUI_SIZE)) slot++;
            if (slot >= ALTARS_GUI_SIZE - 1) break;
            gui.setItem(slot, altarIcon(key));
            slot++;
        }

        if (keys.isEmpty()) {
            gui.setItem(22, createItem(Material.BARRIER, "No altars yet",
                    List.of(
                            Component.text("Create one with ", NamedTextColor.GRAY)
                                    .append(Component.text("/alter create", NamedTextColor.YELLOW)),
                            Component.text("while looking at a block and", NamedTextColor.DARK_GRAY),
                            Component.text("holding the item to forge.", NamedTextColor.DARK_GRAY)
                    )));
        }

        showGui(player, GuiType.ALTARS, gui);
    }

    private ItemStack altarIcon(AltarManager.AltarKey key) {
        ItemStack result = altarManager.getResultItem(key);
        Material icon = result != null ? result.getType() : Material.ENCHANTING_TABLE;
        Location loc = altarManager.getLocation(key);
        String where = loc == null || loc.getWorld() == null
                ? "unknown"
                : loc.getWorld().getName() + " " + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ();
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("Location: ", NamedTextColor.GRAY).append(Component.text(where, NamedTextColor.WHITE)));
        if (altarManager.isRitualActive(key)) {
            lore.add(Component.text("Ritual in progress", NamedTextColor.RED));
        } else {
            lore.add(Component.text("Click to manage", NamedTextColor.YELLOW));
        }
        String name = result != null ? "Altar: " + AltarManager.itemNameForChat(result) : "Altar";
        return createItem(icon, name, lore);
    }

    private boolean isBorderSlotFor(int slot, int size) {
        int rows = size / 9;
        int row = slot / 9, col = slot % 9;
        return row == 0 || row == rows - 1 || col == 0 || col == 8;
    }

    private void handleAltarsGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();
        if (slot == SLOT_BACK) {
            openMiscGui(player);
            return;
        }

        List<AltarManager.AltarKey> keys = altarListEntries.get(player.getUniqueId());
        if (keys == null) return;

        // Recompute which key sits in this slot using the same border-skipping layout as openAltarsGui
        int s = 10;
        for (AltarManager.AltarKey key : keys) {
            if (s >= ALTARS_GUI_SIZE - 1) break;
            while (isBorderSlotFor(s, ALTARS_GUI_SIZE)) s++;
            if (s >= ALTARS_GUI_SIZE - 1) break;
            if (s == slot) {
                if (altarManager.isRitualActive(key)) {
                    player.sendMessage(Component.text("You cannot edit this altar while a ritual is active.", NamedTextColor.RED));
                } else {
                    openAltarEditGui(player, key);
                }
                return;
            }
            s++;
        }
    }

    private void openAltarEditGui(Player player, AltarManager.AltarKey key) {
        ItemStack result = altarManager.getResultItem(key);
        if (result == null) { // forged or removed while a menu was open
            openAltarsGui(player);
            return;
        }
        altarEditing.put(player.getUniqueId(), key);
        Inventory gui = Bukkit.createInventory(null, ALTAR_EDIT_GUI_SIZE,
                Component.text(ALTAR_EDIT_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, ALTAR_EDIT_GUI_SIZE);
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Altars",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        gui.setItem(SLOT_ALTAR_RECIPE, createItem(Material.WRITABLE_BOOK, "Recipe", List.of(
                Component.text("Forges: ", NamedTextColor.GRAY)
                        .append(Component.text(AltarManager.itemNameForChat(result), NamedTextColor.GOLD)),
                Component.text("Click to edit the ingredients", NamedTextColor.YELLOW))));
        gui.setItem(SLOT_ALTAR_TIME, createItem(Material.CLOCK, "Ritual Time", List.of(
                Component.text("Current: ", NamedTextColor.GRAY)
                        .append(Component.text(AltarManager.formatTime(altarManager.getSeconds(key)), NamedTextColor.GOLD)),
                Component.text("Left: +1 minute  Right: -1 minute  (Shift: x5)", NamedTextColor.YELLOW),
                Component.text("Drop key (Q): type the seconds", NamedTextColor.YELLOW))));
        gui.setItem(SLOT_ALTAR_REUSABLE, createItem(Material.ANVIL, "Reusable", List.of(
                statusLine("Status: ", altarManager.isReusable(key), "ENABLED", "DISABLED"),
                Component.text("Off: the altar is gone after one ritual", NamedTextColor.GRAY),
                clickToToggle())));
        int stay = altarManager.getStayRadius(key);
        gui.setItem(SLOT_ALTAR_STAY, createItem(Material.LEAD, "Stay Nearby", List.of(
                Component.text("Current: ", NamedTextColor.GRAY)
                        .append(Component.text(stay == 0 ? "Off" : "within " + stay + " blocks", NamedTextColor.GOLD)),
                Component.text("The player who starts the ritual must stay", NamedTextColor.GRAY),
                Component.text("close; leaving for over " + AltarManager.STAY_GRACE + "s cancels it", NamedTextColor.GRAY),
                Component.text("Left: +1  Right: -1  (Shift: x5)  0 = Off", NamedTextColor.YELLOW))));
        gui.setItem(SLOT_ALTAR_REMOVE, createItem(Material.TNT, "Remove Altar", List.of(
                Component.text("Shift + right-click to remove", NamedTextColor.RED))));
        showGui(player, GuiType.ALTAR_EDIT, gui);
    }

    private void handleAltarEditClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        AltarManager.AltarKey key = altarEditing.get(player.getUniqueId());
        Location loc = key == null ? null : altarManager.getLocation(key);
        if (loc == null || event.getSlot() == SLOT_BACK) {
            openAltarsGui(player);
            return;
        }
        if (altarManager.isRitualActive(key)) {
            player.sendMessage(Component.text("You cannot edit this altar while a ritual is active.", NamedTextColor.RED));
            return;
        }
        switch (event.getSlot()) {
            case SLOT_ALTAR_RECIPE -> recipeGui.openRecipeEditor(player, key);
            case SLOT_ALTAR_TIME -> {
                if (event.getClick() == ClickType.DROP) {
                    promptChatInput(player, ChatInput.ALTAR_SECONDS, "Type how many seconds the ritual takes:");
                    return;
                }
                if (!event.isLeftClick() && !event.isRightClick()) return;
                int change = (event.isShiftClick() ? 300 : 60) * (event.isLeftClick() ? 1 : -1);
                altarManager.setSeconds(key, altarManager.getSeconds(key) + change);
                playClickSound(player);
                openAltarEditGui(player, key);
            }
            case SLOT_ALTAR_REUSABLE -> {
                boolean on = !altarManager.isReusable(key);
                altarManager.setReusable(key, on);
                playToggleSound(player, on);
                sendEnabledMessage(player, "Reusable altar", on);
                openAltarEditGui(player, key);
            }
            case SLOT_ALTAR_STAY -> {
                if (!event.isLeftClick() && !event.isRightClick()) return;
                int change = (event.isShiftClick() ? 5 : 1) * (event.isLeftClick() ? 1 : -1);
                altarManager.setStayRadius(key, altarManager.getStayRadius(key) + change);
                playClickSound(player);
                openAltarEditGui(player, key);
            }
            case SLOT_ALTAR_REMOVE -> {
                if (event.getClick() != ClickType.SHIFT_RIGHT) return;
                altarManager.clearAltar(loc);
                player.sendMessage(Component.text("Altar removed.", NamedTextColor.GREEN));
                openAltarsGui(player);
            }
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Start Options (Misc → Start Options)
    // ═══════════════════════════════════════════════════════

    public void openStartGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, START_GUI_SIZE,
                Component.text(START_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, START_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Misc",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        gui.setItem(SLOT_START_BORDER, createItem(
                Material.BLUE_ICE,
                "Starting Border",
                List.of(
                        Component.text("Radius: ", NamedTextColor.GRAY)
                                .append(Component.text(borderText(configManager.getStartBorderRadius()), NamedTextColor.GOLD)),
                        Component.text("Centered on 0,0", NamedTextColor.DARK_GRAY),
                        Component.text("Click to type a new radius in chat", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_START_BORDER_END, createItem(
                Material.PACKED_ICE,
                "Post-Start Border",
                List.of(
                        Component.text("Radius: ", NamedTextColor.GRAY)
                                .append(Component.text(borderText(configManager.getStartBorderEndRadius()), NamedTextColor.GOLD)),
                        Component.text("Border expands to this on /start", NamedTextColor.DARK_GRAY),
                        Component.text("Click to type a new radius in chat", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_START_COUNTDOWN, createItem(
                Material.CLOCK,
                "Countdown",
                List.of(
                        statusLine("Status: ", configManager.isStartCountdownEnabled(), "ENABLED", "DISABLED"),
                        Component.text("Duration: ", NamedTextColor.GRAY)
                                .append(Component.text(configManager.getStartCountdownSeconds() + "s", NamedTextColor.GOLD)),
                        Component.text("Left-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("toggle", NamedTextColor.WHITE)),
                        Component.text("Right-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("type duration in chat", NamedTextColor.WHITE))
                )
        ));

        gui.setItem(SLOT_START_STEAK, createItem(
                Material.COOKED_BEEF,
                "Start Steak",
                List.of(
                        Component.text("Amount: ", NamedTextColor.GRAY)
                                .append(Component.text(String.valueOf(configManager.getStartSteakAmount()), NamedTextColor.GOLD)),
                        Component.text("Given to players at the start", NamedTextColor.DARK_GRAY),
                        Component.text("Left-click: +1  Right-click: -1", NamedTextColor.YELLOW)
                )
        ));

        boolean graceOn = !configManager.isPvpEnabled();
        gui.setItem(SLOT_START_GRACE, createItem(
                graceOn ? Material.SHIELD : Material.IRON_SWORD,
                "Grace Period",
                List.of(
                        statusLine("Status: ", graceOn, "ON (PvP off)", "OFF (PvP on)"),
                        Component.text("Duration: ", NamedTextColor.GRAY)
                                .append(Component.text(configManager.getGraceSeconds() + "s", NamedTextColor.GOLD)),
                        Component.text("Left-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("toggle (mirrors PvP)", NamedTextColor.WHITE)),
                        Component.text("Right-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("type duration in chat", NamedTextColor.WHITE))
                )
        ));

        int expandSeconds = configManager.getStartBorderExpandSeconds();
        gui.setItem(SLOT_START_EXPAND, createItem(
                Material.FIREWORK_ROCKET,
                "Border Expand Speed",
                List.of(
                        Component.text("Duration: ", NamedTextColor.GRAY)
                                .append(Component.text(expandSpeedText(expandSeconds), NamedTextColor.GOLD)),
                        Component.text("Time the border takes to reach", NamedTextColor.DARK_GRAY),
                        Component.text("the post-start radius on /start", NamedTextColor.DARK_GRAY),
                        Component.text("Lower = faster expansion", NamedTextColor.DARK_GRAY),
                        Component.text("Left-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("cycle speed", NamedTextColor.WHITE)),
                        Component.text("Right-click: ", NamedTextColor.YELLOW)
                                .append(Component.text("type seconds in chat", NamedTextColor.WHITE))
                )
        ));

        gui.setItem(SLOT_START_CONFIRM, createItem(
                Material.LIME_CONCRETE,
                "Confirm",
                List.of(
                        Component.text("Sets the border to the starting", NamedTextColor.GRAY),
                        Component.text("radius and disables PvP", NamedTextColor.GRAY),
                        Component.text("Run /start afterwards to begin", NamedTextColor.DARK_GRAY),
                        Component.text("Click to confirm", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_START_GM_BEFORE, createItem(
                gamemodeIcon(configManager.getStartGamemodeBefore()),
                "Gamemode Before Start",
                List.of(
                        Component.text("Current: ", NamedTextColor.GRAY)
                                .append(Component.text(formatGamemode(configManager.getStartGamemodeBefore()), NamedTextColor.GOLD)),
                        Component.text("Applied to everyone on Confirm", NamedTextColor.DARK_GRAY),
                        Component.text("(the pre-start / grace phase)", NamedTextColor.DARK_GRAY),
                        Component.text("Click to cycle the gamemode", NamedTextColor.YELLOW)
                )
        ));

        gui.setItem(SLOT_START_GM_AFTER, createItem(
                gamemodeIcon(configManager.getStartGamemodeAfter()),
                "Gamemode After Start",
                List.of(
                        Component.text("Current: ", NamedTextColor.GRAY)
                                .append(Component.text(formatGamemode(configManager.getStartGamemodeAfter()), NamedTextColor.GOLD)),
                        Component.text("Applied to everyone when /start runs", NamedTextColor.DARK_GRAY),
                        Component.text("Click to cycle the gamemode", NamedTextColor.YELLOW)
                )
        ));

        showGui(player, GuiType.START, gui);
    }

    /** Cycles a gamemode in the fixed order Survival → Creative → Adventure → Spectator → Survival. */
    private GameMode nextGamemode(GameMode current) {
        return switch (current) {
            case SURVIVAL -> GameMode.CREATIVE;
            case CREATIVE -> GameMode.ADVENTURE;
            case ADVENTURE -> GameMode.SPECTATOR;
            case SPECTATOR -> GameMode.SURVIVAL;
        };
    }

    /** A representative icon for a gamemode button. */
    private Material gamemodeIcon(GameMode mode) {
        return switch (mode) {
            case SURVIVAL -> Material.GRASS_BLOCK;
            case CREATIVE -> Material.COMMAND_BLOCK;
            case ADVENTURE -> Material.FILLED_MAP;
            case SPECTATOR -> Material.ENDER_EYE;
        };
    }

    private String formatGamemode(GameMode mode) {
        String name = mode.name();
        return name.charAt(0) + name.substring(1).toLowerCase();
    }

    private String borderText(int radius) {
        return "±" + radius + " (" + (radius * 2) + " wide)";
    }

    private String expandSpeedText(int seconds) {
        return seconds <= 0 ? "Instant" : seconds + "s";
    }

    /** Returns the next preset expand duration above {@code current}, wrapping back to the first. */
    private int nextExpandSpeed(int current) {
        for (int preset : EXPAND_SPEED_PRESETS) {
            if (preset > current) return preset;
        }
        return EXPAND_SPEED_PRESETS[0];
    }

    private void handleStartGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();
        boolean right = event.getClick().isRightClick();

        switch (slot) {
            case SLOT_BACK -> openMiscGui(player);
            case SLOT_START_BORDER -> promptChatInput(player, ChatInput.START_BORDER,
                    "Type the starting border radius (distance from 0,0) in chat:");
            case SLOT_START_BORDER_END -> promptChatInput(player, ChatInput.END_BORDER,
                    "Type the post-start border radius (distance from 0,0) in chat:");
            case SLOT_START_COUNTDOWN -> {
                if (right) {
                    promptChatInput(player, ChatInput.COUNTDOWN_SECONDS,
                            "Type the countdown duration in seconds in chat:");
                } else {
                    configManager.setStartCountdownEnabled(!configManager.isStartCountdownEnabled());
                    configManager.save();
                    playToggleSound(player, configManager.isStartCountdownEnabled());
                    openStartGui(player);
                }
            }
            case SLOT_START_STEAK -> {
                int amount = configManager.getStartSteakAmount();
                configManager.setStartSteakAmount(right ? amount - 1 : amount + 1);
                configManager.save();
                playClickSound(player);
                openStartGui(player);
            }
            case SLOT_START_GRACE -> {
                if (right) {
                    promptChatInput(player, ChatInput.GRACE_SECONDS,
                            "Type the grace period duration in seconds in chat:");
                } else {
                    // Grace on = PvP off, so toggling grace toggles PvP (and keeps them in sync).
                    boolean pvpNow = !configManager.isPvpEnabled();
                    configManager.setPvpEnabled(pvpNow);
                    configManager.save();
                    startManager.onPvpToggled(pvpNow);
                    playToggleSound(player, !pvpNow); // grace on when pvp off
                    player.sendMessage(Component.text("Grace period is now ", NamedTextColor.GRAY)
                            .append(enabledText(!pvpNow, "ON", "OFF"))
                            .append(Component.text(" (PvP ", NamedTextColor.GRAY))
                            .append(enabledText(pvpNow, "ENABLED", "DISABLED"))
                            .append(Component.text(").", NamedTextColor.GRAY)));
                    openStartGui(player);
                }
            }
            case SLOT_START_EXPAND -> {
                if (right) {
                    promptChatInput(player, ChatInput.EXPAND_SECONDS,
                            "Type the border expand duration in seconds in chat (0 = instant):");
                } else {
                    configManager.setStartBorderExpandSeconds(
                            nextExpandSpeed(configManager.getStartBorderExpandSeconds()));
                    configManager.save();
                    playClickSound(player);
                    openStartGui(player);
                }
            }
            case SLOT_START_CONFIRM -> {
                startManager.confirm(player);
                playClickSound(player);
                openStartGui(player);
            }
            case SLOT_START_GM_BEFORE -> {
                GameMode next = nextGamemode(configManager.getStartGamemodeBefore());
                configManager.setStartGamemodeBefore(next);
                configManager.save();
                playClickSound(player);
                player.sendMessage(Component.text("Pre-start gamemode set to ", NamedTextColor.GRAY)
                        .append(Component.text(formatGamemode(next), NamedTextColor.GOLD)));
                openStartGui(player);
            }
            case SLOT_START_GM_AFTER -> {
                GameMode next = nextGamemode(configManager.getStartGamemodeAfter());
                configManager.setStartGamemodeAfter(next);
                configManager.save();
                playClickSound(player);
                player.sendMessage(Component.text("Post-start gamemode set to ", NamedTextColor.GRAY)
                        .append(Component.text(formatGamemode(next), NamedTextColor.GOLD)));
                openStartGui(player);
            }
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Item Limits (Misc → Item Limits)
    // ═══════════════════════════════════════════════════════

    /**
     * Lists every configured item limit (click an item to configure it, drop/Q to remove it) plus a
     * trailing "Add New Limit" button that opens the add menu.
     */
    public void openItemLimitsGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, ITEM_LIMITS_GUI_SIZE,
                Component.text(ITEM_LIMITS_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, ITEM_LIMITS_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Misc",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        List<Material> entries = limitedMaterials();
        itemLimitEntries.put(player.getUniqueId(), entries);

        int[] slots = itemLimitSlots(entries.size());
        for (int i = 0; i < entries.size(); i++) {
            gui.setItem(slots[i], itemLimitIcon(entries.get(i)));
        }

        // The "Add New Limit" button always sits right after the last configured item.
        gui.setItem(slots[entries.size()], createItem(
                Material.LIME_DYE,
                "Add New Limit",
                List.of(
                        Component.text("Place an item to cap how many", NamedTextColor.GRAY),
                        Component.text("players can hold of it", NamedTextColor.GRAY),
                        Component.text("Click to add", NamedTextColor.YELLOW)
                )
        ));

        showGui(player, GuiType.ITEM_LIMITS, gui);
    }

    /** Configured limits, sorted by material name for a stable ordering. */
    private List<Material> limitedMaterials() {
        List<Material> list = new ArrayList<>(configManager.getItemLimits().keySet());
        list.sort(Comparator.comparing(Enum::name));
        // Cap to the interior capacity (last interior slot is reserved for the Add button).
        int max = interiorSlotCount(ITEM_LIMITS_GUI_SIZE) - 1;
        if (list.size() > max) {
            return new ArrayList<>(list.subList(0, max));
        }
        return list;
    }

    /**
     * Returns {@code count + 1} interior slots (skipping the border), one per listed item plus a
     * trailing slot for the Add button. Used identically by the open method and the click handler.
     */
    private int[] itemLimitSlots(int count) {
        int[] slots = new int[count + 1];
        int slot = 10;
        for (int i = 0; i <= count; i++) {
            while (isBorderSlotFor(slot, ITEM_LIMITS_GUI_SIZE)) slot++;
            slots[i] = slot;
            slot++;
        }
        return slots;
    }

    private int interiorSlotCount(int size) {
        int rows = size / 9;
        return (rows - 2) * 7; // interior is everything except the outer ring
    }

    private ItemStack itemLimitIcon(Material material) {
        Integer limit = configManager.getItemLimit(material);
        int value = limit == null ? 0 : limit;
        List<Component> lore = new ArrayList<>();
        if (value == 0) {
            lore.add(Component.text("Status: ", NamedTextColor.GRAY)
                    .append(Component.text("BANNED", NamedTextColor.RED)));
        } else {
            lore.add(Component.text("Max amount: ", NamedTextColor.GRAY)
                    .append(Component.text(String.valueOf(value), NamedTextColor.GOLD)));
        }
        lore.add(Component.text("Applies: ", NamedTextColor.GRAY)
                .append(configManager.isItemLimitCombatOnly(material)
                        ? Component.text("in combat only", NamedTextColor.AQUA)
                        : Component.text("always", NamedTextColor.WHITE)));
        lore.add(Component.text("Click to configure", NamedTextColor.YELLOW));
        lore.add(Component.text("Drop (Q): remove limit", NamedTextColor.YELLOW));
        return createItem(material, formatMaterialName(material), lore);
    }

    private void handleItemLimitsGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();
        if (slot == SLOT_BACK) {
            openMiscGui(player);
            return;
        }

        List<Material> entries = itemLimitEntries.get(player.getUniqueId());
        if (entries == null) return;

        int[] slots = itemLimitSlots(entries.size());
        // The trailing slot is the Add button.
        if (slot == slots[entries.size()]) {
            openItemLimitAddGui(player);
            return;
        }
        for (int i = 0; i < entries.size(); i++) {
            if (slots[i] != slot) continue;
            Material material = entries.get(i);
            if (event.getClick() == org.bukkit.event.inventory.ClickType.DROP
                    || event.getClick() == org.bukkit.event.inventory.ClickType.CONTROL_DROP) {
                configManager.removeItemLimit(material);
                configManager.save();
                playClickSound(player);
                player.sendMessage(Component.text("Removed the limit on ", NamedTextColor.GRAY)
                        .append(Component.text(formatMaterialName(material), NamedTextColor.GOLD)));
                openItemLimitsGui(player);
            } else {
                openItemLimitEditGui(player, material);
            }
            return;
        }
    }

    // ── Add menu: drop an item in to start limiting it ──

    public void openItemLimitAddGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, ITEM_LIMIT_ADD_GUI_SIZE,
                Component.text(ITEM_LIMIT_ADD_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));

        // Fill everything with panes except the central input slot so the player has exactly one
        // place to drop the item they want to limit.
        ItemStack filler = createItem(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < ITEM_LIMIT_ADD_GUI_SIZE; i++) {
            if (i != SLOT_ITEM_LIMIT_INPUT) gui.setItem(i, filler);
        }
        gui.setItem(SLOT_ITEM_LIMIT_INPUT, null);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Item Limits",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        showGui(player, GuiType.ITEM_LIMIT_ADD, gui);

        player.sendMessage(Component.text("Place the item you want to limit in the center slot.", NamedTextColor.AQUA));
    }

    private void handleItemLimitAddClick(InventoryClickEvent event, Player player) {
        Inventory top = event.getView().getTopInventory();
        if (event.getClickedInventory() == top) {
            int raw = event.getRawSlot();
            if (raw == SLOT_ITEM_LIMIT_INPUT) {
                // Allow the player to drop/take in this slot, then detect the item next tick.
                scheduleItemLimitDetection(player, top);
                return;
            }
            event.setCancelled(true);
            if (raw == SLOT_BACK) {
                returnItemLimitInput(player, top);
                openItemLimitsGui(player);
            }
            return;
        }

        // Clicks in the player's own inventory: block shift / move-to-top so items can't be shoved
        // into the filler panes, but allow normal picking-up to the cursor.
        if (event.isShiftClick()
                || event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY
                || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
        }
    }

    /**
     * One tick after the player interacts with the input slot, reads whatever item is sitting there,
     * hands it back, registers a starting limit of 0 and opens the edit menu for it.
     */
    private void scheduleItemLimitDetection(Player player, Inventory top) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            if (openGuis.get(player.getUniqueId()) != GuiType.ITEM_LIMIT_ADD) return;
            ItemStack placed = top.getItem(SLOT_ITEM_LIMIT_INPUT);
            if (placed == null || placed.getType() == Material.AIR) return;

            Material material = placed.getType();
            top.setItem(SLOT_ITEM_LIMIT_INPUT, null);
            giveOrDrop(player, placed);

            if (!configManager.isItemLimited(material)) {
                configManager.setItemLimit(material, 0); // start at 0 (banned); build up with the + buttons
                configManager.save();
            }
            playClickSound(player);
            openItemLimitEditGui(player, material);
        });
    }

    /** Returns whatever is in the add-menu input slot to the player (or drops the overflow). */
    private void returnItemLimitInput(Player player, Inventory top) {
        ItemStack placed = top.getItem(SLOT_ITEM_LIMIT_INPUT);
        if (placed == null || placed.getType() == Material.AIR) return;
        top.setItem(SLOT_ITEM_LIMIT_INPUT, null);
        giveOrDrop(player, placed);
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(stack);
        for (ItemStack leftover : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }

    // ── Edit menu: adjust the max amount (modelled on the item cooldown menu) ──

    public void openItemLimitEditGui(Player player, Material material) {
        Inventory gui = Bukkit.createInventory(null, ITEM_LIMIT_EDIT_GUI_SIZE,
                Component.text(ITEM_LIMIT_EDIT_GUI_PREFIX + formatMaterialName(material),
                        NamedTextColor.DARK_AQUA, TextDecoration.BOLD));

        ItemStack background = createItem(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < ITEM_LIMIT_EDIT_GUI_SIZE; i++) gui.setItem(i, background);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Item Limits",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        Integer limit = configManager.getItemLimit(material);
        int value = limit == null ? 0 : limit;
        List<Component> lore = new ArrayList<>();
        if (value == 0) {
            lore.add(Component.text("Status: ", NamedTextColor.GRAY)
                    .append(Component.text("BANNED", NamedTextColor.RED)));
        } else {
            lore.add(Component.text("Max amount: ", NamedTextColor.GRAY)
                    .append(Component.text(String.valueOf(value), NamedTextColor.GOLD)));
        }
        lore.add(Component.text("0 = item is banned", NamedTextColor.DARK_GRAY));
        lore.add(Component.text("Use the buttons below to adjust", NamedTextColor.DARK_GRAY));
        gui.setItem(SLOT_INFO, createItem(material, formatMaterialName(material), lore));

        boolean combatOnly = configManager.isItemLimitCombatOnly(material);
        gui.setItem(SLOT_ITEM_LIMIT_COMBAT, createItem(
                combatOnly ? Material.IRON_SWORD : Material.CLOCK,
                "Applies",
                List.of(
                        statusLine("Limit applies: ", combatOnly, "IN COMBAT ONLY", "ALWAYS"),
                        Component.text("In-combat only lets players stockpile", NamedTextColor.GRAY),
                        Component.text("this item, but not fight with it", NamedTextColor.GRAY),
                        clickToToggle()
                )));

        gui.setItem(SLOT_MINUS_10, createItem(Material.RED_CONCRETE, "-10", List.of()));
        gui.setItem(SLOT_MINUS_5, createItem(Material.RED_CONCRETE, "-5", List.of()));
        gui.setItem(SLOT_MINUS_1, createItem(Material.RED_CONCRETE, "-1", List.of()));
        gui.setItem(SLOT_PLUS_1, createItem(Material.GREEN_CONCRETE, "+1", List.of()));
        gui.setItem(SLOT_PLUS_5, createItem(Material.GREEN_CONCRETE, "+5", List.of()));
        gui.setItem(SLOT_PLUS_10, createItem(Material.GREEN_CONCRETE, "+10", List.of()));

        gui.setItem(SLOT_ITEM_LIMIT_REMOVE, createItem(Material.BARRIER, "Remove Limit",
                List.of(
                        Component.text("Deletes this limit entirely", NamedTextColor.GRAY),
                        Component.text("Click to remove", NamedTextColor.YELLOW)
                )));

        itemLimitEditing.put(player.getUniqueId(), material);

        showGui(player, GuiType.ITEM_LIMIT_EDIT, gui);
    }

    private void handleItemLimitEditClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();

        Material material = itemLimitEditing.get(player.getUniqueId());
        if (material == null) {
            openItemLimitsGui(player);
            return;
        }

        if (slot == SLOT_BACK) {
            itemLimitEditing.remove(player.getUniqueId());
            openItemLimitsGui(player);
            return;
        }

        if (slot == SLOT_ITEM_LIMIT_COMBAT) {
            boolean next = !configManager.isItemLimitCombatOnly(material);
            configManager.setItemLimitCombatOnly(material, next);
            configManager.save();
            playToggleSound(player, next);
            player.sendMessage(Component.text("The limit on ", NamedTextColor.GRAY)
                    .append(Component.text(formatMaterialName(material), NamedTextColor.GOLD))
                    .append(Component.text(" now applies ", NamedTextColor.GRAY))
                    .append(enabledText(next, "IN COMBAT ONLY", "ALWAYS")));
            openItemLimitEditGui(player, material);
            return;
        }

        if (slot == SLOT_ITEM_LIMIT_REMOVE) {
            configManager.removeItemLimit(material);
            configManager.save();
            itemLimitEditing.remove(player.getUniqueId());
            playClickSound(player);
            player.sendMessage(Component.text("Removed the limit on ", NamedTextColor.GRAY)
                    .append(Component.text(formatMaterialName(material), NamedTextColor.GOLD)));
            openItemLimitsGui(player);
            return;
        }

        int delta = switch (slot) {
            case SLOT_MINUS_10 -> -10;
            case SLOT_MINUS_5 -> -5;
            case SLOT_MINUS_1 -> -1;
            case SLOT_PLUS_1 -> 1;
            case SLOT_PLUS_5 -> 5;
            case SLOT_PLUS_10 -> 10;
            default -> 0;
        };
        if (delta == 0) return;

        Integer current = configManager.getItemLimit(material);
        configManager.setItemLimit(material, (current == null ? 0 : current) + delta);
        configManager.save();
        playClickSound(player);
        openItemLimitEditGui(player, material); // refresh
    }

    // ═══════════════════════════════════════════════════════
    //  Item Rituals (list / add / edit) - gate crafting behind a ritual
    // ═══════════════════════════════════════════════════════

    /** Interior slots for a list-style GUI: {@code count} item slots plus a trailing Add slot. */
    private int[] listGridSlots(int count, int size) {
        int[] slots = new int[count + 1];
        int slot = 10;
        for (int i = 0; i <= count; i++) {
            while (isBorderSlotFor(slot, size)) slot++;
            slots[i] = slot;
            slot++;
        }
        return slots;
    }

    public void openRitualsGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, RITUALS_GUI_SIZE,
                Component.text(RITUALS_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, RITUALS_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Misc",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        int max = interiorSlotCount(RITUALS_GUI_SIZE) - 1;
        List<Material> entries = new ArrayList<>(configManager.getRituals().keySet());
        entries.sort(Comparator.comparing(Enum::name));
        if (entries.size() > max) entries = new ArrayList<>(entries.subList(0, max));
        ritualEntries.put(player.getUniqueId(), entries);

        int[] slots = listGridSlots(entries.size(), RITUALS_GUI_SIZE);
        for (int i = 0; i < entries.size(); i++) {
            gui.setItem(slots[i], ritualListIcon(entries.get(i)));
        }

        gui.setItem(slots[entries.size()], createItem(
                Material.LIME_DYE,
                "Add Ritual",
                List.of(
                        Component.text("Place an item to gate its crafting", NamedTextColor.GRAY),
                        Component.text("behind a ritual", NamedTextColor.GRAY),
                        Component.text("Click to add", NamedTextColor.YELLOW)
                )
        ));

        showGui(player, GuiType.RITUALS, gui);
    }

    private ItemStack ritualListIcon(Material material) {
        ConfigManager.RitualSettings r = configManager.getRitual(material);
        List<Component> lore = new ArrayList<>();
        if (r != null) {
            lore.add(statusLine("Status: ", r.enabled, "ENABLED", "DISABLED"));
            lore.add(Component.text("Duration: ", NamedTextColor.GRAY)
                    .append(Component.text(formatRitualDuration(r.duration), NamedTextColor.GOLD)));
            lore.add(Component.text("Crafts remaining: ", NamedTextColor.GRAY)
                    .append(Component.text(String.valueOf(r.remaining), NamedTextColor.GOLD)));
        }
        lore.add(Component.text("Click to configure", NamedTextColor.YELLOW));
        lore.add(Component.text("Drop (Q): remove ritual", NamedTextColor.YELLOW));
        return createItem(material, formatMaterialName(material), lore);
    }

    private void handleRitualsGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();
        if (slot == SLOT_BACK) {
            openMiscGui(player);
            return;
        }
        List<Material> entries = ritualEntries.get(player.getUniqueId());
        if (entries == null) return;

        int[] slots = listGridSlots(entries.size(), RITUALS_GUI_SIZE);
        if (slot == slots[entries.size()]) {
            openRitualAddGui(player);
            return;
        }
        for (int i = 0; i < entries.size(); i++) {
            if (slots[i] != slot) continue;
            Material material = entries.get(i);
            if (event.getClick() == org.bukkit.event.inventory.ClickType.DROP
                    || event.getClick() == org.bukkit.event.inventory.ClickType.CONTROL_DROP) {
                configManager.removeRitual(material);
                configManager.save();
                playClickSound(player);
                player.sendMessage(Component.text("Removed the ritual for ", NamedTextColor.GRAY)
                        .append(Component.text(formatMaterialName(material), NamedTextColor.GOLD)));
                openRitualsGui(player);
            } else {
                openRitualEditGui(player, material);
            }
            return;
        }
    }

    public void openRitualAddGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, RITUAL_ADD_GUI_SIZE,
                Component.text(RITUAL_ADD_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        ItemStack filler = createItem(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < RITUAL_ADD_GUI_SIZE; i++) {
            if (i != SLOT_ITEM_LIMIT_INPUT) gui.setItem(i, filler);
        }
        gui.setItem(SLOT_ITEM_LIMIT_INPUT, null);
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Rituals",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        showGui(player, GuiType.RITUAL_ADD, gui);
        player.sendMessage(Component.text("Place the item you want to gate behind a ritual in the center slot.", NamedTextColor.AQUA));
    }

    private void handleRitualAddClick(InventoryClickEvent event, Player player) {
        Inventory top = event.getView().getTopInventory();
        if (event.getClickedInventory() == top) {
            int raw = event.getRawSlot();
            if (raw == SLOT_ITEM_LIMIT_INPUT) {
                scheduleRitualDetection(player, top);
                return;
            }
            event.setCancelled(true);
            if (raw == SLOT_BACK) {
                returnItemLimitInput(player, top);
                openRitualsGui(player);
            }
            return;
        }
        if (event.isShiftClick()
                || event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY
                || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
        }
    }

    private void scheduleRitualDetection(Player player, Inventory top) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            if (openGuis.get(player.getUniqueId()) != GuiType.RITUAL_ADD) return;
            ItemStack placed = top.getItem(SLOT_ITEM_LIMIT_INPUT);
            if (placed == null || placed.getType() == Material.AIR) return;

            Material material = placed.getType();
            top.setItem(SLOT_ITEM_LIMIT_INPUT, null);
            giveOrDrop(player, placed);

            if (!configManager.hasRitual(material)) {
                configManager.addRitual(material);
                configManager.save();
            }
            playClickSound(player);
            openRitualEditGui(player, material);
        });
    }

    public void openRitualEditGui(Player player, Material material) {
        ConfigManager.RitualSettings r = configManager.getRitual(material);
        if (r == null) {
            openRitualsGui(player);
            return;
        }
        Inventory gui = Bukkit.createInventory(null, RITUAL_EDIT_GUI_SIZE,
                Component.text(RITUAL_EDIT_GUI_PREFIX + formatMaterialName(material),
                        NamedTextColor.DARK_AQUA, TextDecoration.BOLD));
        ItemStack background = createItem(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < RITUAL_EDIT_GUI_SIZE; i++) gui.setItem(i, background);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Rituals",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        gui.setItem(SLOT_RITUAL_ENABLED, createItem(
                r.enabled ? Material.HEAVY_CORE : Material.BARRIER,
                "Ritual",
                List.of(
                        statusLine("Status: ", r.enabled, "ENABLED", "DISABLED"),
                        clickToToggle()
                )));

        gui.setItem(SLOT_RITUAL_DURATION, createItem(
                Material.CLOCK,
                "Ritual Duration",
                List.of(
                        Component.text("Length: ", NamedTextColor.GRAY)
                                .append(Component.text(formatRitualDuration(r.duration), NamedTextColor.GOLD)),
                        Component.text("Left: +30s  Right: -30s", NamedTextColor.YELLOW)
                )));

        gui.setItem(SLOT_RITUAL_INFO, createItem(material, formatMaterialName(material),
                List.of(
                        statusLine("Status: ", r.enabled, "ENABLED", "DISABLED"),
                        Component.text("Duration: ", NamedTextColor.GRAY)
                                .append(Component.text(formatRitualDuration(r.duration), NamedTextColor.GOLD)),
                        Component.text("Crafts remaining: ", NamedTextColor.GRAY)
                                .append(Component.text(String.valueOf(r.remaining), NamedTextColor.GOLD)),
                        Component.text("At 0, crafting starts the ritual", NamedTextColor.DARK_GRAY)
                )));

        gui.setItem(SLOT_RITUAL_REMAINING, createItem(
                Material.PAPER,
                "Crafts Remaining",
                List.of(
                        Component.text("Value: ", NamedTextColor.GRAY)
                                .append(Component.text(String.valueOf(r.remaining), NamedTextColor.GOLD)),
                        Component.text("How many more can be crafted", NamedTextColor.DARK_GRAY),
                        Component.text("before a ritual is required", NamedTextColor.DARK_GRAY),
                        Component.text("Left: +1  Right: -1  (Shift x10)", NamedTextColor.YELLOW)
                )));

        gui.setItem(SLOT_RITUAL_REMOVE, createItem(Material.BARRIER, "Remove Ritual",
                List.of(
                        Component.text("Deletes this ritual entirely", NamedTextColor.GRAY),
                        Component.text("Click to remove", NamedTextColor.YELLOW)
                )));

        ritualEditing.put(player.getUniqueId(), material);
        showGui(player, GuiType.RITUAL_EDIT, gui);
    }

    private void handleRitualEditClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();

        Material material = ritualEditing.get(player.getUniqueId());
        if (material == null || !configManager.hasRitual(material)) {
            openRitualsGui(player);
            return;
        }
        ConfigManager.RitualSettings r = configManager.getRitual(material);

        if (slot == SLOT_BACK) {
            ritualEditing.remove(player.getUniqueId());
            openRitualsGui(player);
            return;
        }

        boolean right = event.getClick().isRightClick();
        boolean shift = event.isShiftClick();

        if (slot == SLOT_RITUAL_ENABLED) {
            boolean nowEnabled = !r.enabled;
            configManager.setRitualEnabled(material, nowEnabled);
            configManager.save();
            playToggleSound(player, nowEnabled);
            openRitualEditGui(player, material);
        } else if (slot == SLOT_RITUAL_DURATION) {
            configManager.setRitualDuration(material, r.duration + (right ? -30 : 30));
            configManager.save();
            playClickSound(player);
            openRitualEditGui(player, material);
        } else if (slot == SLOT_RITUAL_REMAINING) {
            int step = shift ? 10 : 1;
            configManager.setRitualRemaining(material, r.remaining + (right ? -step : step));
            configManager.save();
            playClickSound(player);
            openRitualEditGui(player, material);
        } else if (slot == SLOT_RITUAL_REMOVE) {
            configManager.removeRitual(material);
            configManager.save();
            ritualEditing.remove(player.getUniqueId());
            playClickSound(player);
            player.sendMessage(Component.text("Removed the ritual for ", NamedTextColor.GRAY)
                    .append(Component.text(formatMaterialName(material), NamedTextColor.GOLD)));
            openRitualsGui(player);
        }
    }

    // ═══════════════════════════════════════════════════════
    //  Storage Bans (list / add) - items that can't go in storage blocks
    // ═══════════════════════════════════════════════════════

    public void openStorageBansGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, STORAGE_BANS_GUI_SIZE,
                Component.text(STORAGE_BANS_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        drawOuterBorder(gui, STORAGE_BANS_GUI_SIZE);

        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Misc",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        int max = interiorSlotCount(STORAGE_BANS_GUI_SIZE) - 1;
        List<Material> entries = new ArrayList<>(configManager.getStorageBannedItems());
        entries.sort(Comparator.comparing(Enum::name));
        if (entries.size() > max) entries = new ArrayList<>(entries.subList(0, max));
        storageBanEntries.put(player.getUniqueId(), entries);

        int[] slots = listGridSlots(entries.size(), STORAGE_BANS_GUI_SIZE);
        for (int i = 0; i < entries.size(); i++) {
            gui.setItem(slots[i], createItem(entries.get(i), formatMaterialName(entries.get(i)),
                    List.of(
                            Component.text("Banned from storage blocks", NamedTextColor.GRAY),
                            Component.text("Drop (Q): unban", NamedTextColor.YELLOW)
                    )));
        }

        gui.setItem(slots[entries.size()], createItem(
                Material.LIME_DYE,
                "Add Storage Ban",
                List.of(
                        Component.text("Place an item to block it from", NamedTextColor.GRAY),
                        Component.text("chests, barrels, shulkers, frames…", NamedTextColor.GRAY),
                        Component.text("Click to add", NamedTextColor.YELLOW)
                )
        ));

        showGui(player, GuiType.STORAGE_BANS, gui);
    }

    private void handleStorageBansGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();
        if (slot == SLOT_BACK) {
            openMiscGui(player);
            return;
        }
        List<Material> entries = storageBanEntries.get(player.getUniqueId());
        if (entries == null) return;

        int[] slots = listGridSlots(entries.size(), STORAGE_BANS_GUI_SIZE);
        if (slot == slots[entries.size()]) {
            openStorageBanAddGui(player);
            return;
        }
        for (int i = 0; i < entries.size(); i++) {
            if (slots[i] != slot) continue;
            Material material = entries.get(i);
            if (event.getClick() == org.bukkit.event.inventory.ClickType.DROP
                    || event.getClick() == org.bukkit.event.inventory.ClickType.CONTROL_DROP) {
                configManager.removeStorageBannedItem(material);
                configManager.save();
                playClickSound(player);
                player.sendMessage(Component.text("Unbanned ", NamedTextColor.GRAY)
                        .append(Component.text(formatMaterialName(material), NamedTextColor.GOLD))
                        .append(Component.text(" from storage", NamedTextColor.GRAY)));
                openStorageBansGui(player);
            }
            return;
        }
    }

    public void openStorageBanAddGui(Player player) {
        Inventory gui = Bukkit.createInventory(null, STORAGE_BAN_ADD_GUI_SIZE,
                Component.text(STORAGE_BAN_ADD_GUI_TITLE, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        ItemStack filler = createItem(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < STORAGE_BAN_ADD_GUI_SIZE; i++) {
            if (i != SLOT_ITEM_LIMIT_INPUT) gui.setItem(i, filler);
        }
        gui.setItem(SLOT_ITEM_LIMIT_INPUT, null);
        gui.setItem(SLOT_BACK, createItem(Material.ARROW, "Back to Storage Bans",
                List.of(Component.text("Click to return", NamedTextColor.YELLOW))));

        showGui(player, GuiType.STORAGE_BAN_ADD, gui);
        player.sendMessage(Component.text("Place the item you want to ban from storage in the center slot.", NamedTextColor.AQUA));
    }

    private void handleStorageBanAddClick(InventoryClickEvent event, Player player) {
        Inventory top = event.getView().getTopInventory();
        if (event.getClickedInventory() == top) {
            int raw = event.getRawSlot();
            if (raw == SLOT_ITEM_LIMIT_INPUT) {
                scheduleStorageBanDetection(player, top);
                return;
            }
            event.setCancelled(true);
            if (raw == SLOT_BACK) {
                returnItemLimitInput(player, top);
                openStorageBansGui(player);
            }
            return;
        }
        if (event.isShiftClick()
                || event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY
                || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
        }
    }

    private void scheduleStorageBanDetection(Player player, Inventory top) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            if (openGuis.get(player.getUniqueId()) != GuiType.STORAGE_BAN_ADD) return;
            ItemStack placed = top.getItem(SLOT_ITEM_LIMIT_INPUT);
            if (placed == null || placed.getType() == Material.AIR) return;

            Material material = placed.getType();
            top.setItem(SLOT_ITEM_LIMIT_INPUT, null);
            giveOrDrop(player, placed);

            configManager.addStorageBannedItem(material);
            configManager.save();
            playClickSound(player);
            player.sendMessage(Component.text("Banned ", NamedTextColor.GRAY)
                    .append(Component.text(formatMaterialName(material), NamedTextColor.GOLD))
                    .append(Component.text(" from storage", NamedTextColor.GRAY)));
            openStorageBansGui(player);
        });
    }

    /** Converts a material like DIAMOND_SWORD into "Diamond Sword". */
    private String formatMaterialName(Material material) {
        return formatEnchantName(material.name());
    }

    // ═══════════════════════════════════════════════════════
    //  Chat input (type a value after clicking a GUI option)
    // ═══════════════════════════════════════════════════════

    private void promptChatInput(Player player, ChatInput type, String prompt) {
        pendingChatInput.put(player.getUniqueId(), type);
        player.closeInventory();
        player.sendMessage(Component.text(prompt, NamedTextColor.AQUA));
        player.sendMessage(Component.text("(type ", NamedTextColor.DARK_GRAY)
                .append(Component.text("cancel", NamedTextColor.GRAY))
                .append(Component.text(" to abort)", NamedTextColor.DARK_GRAY)));
        playClickSound(player);
    }

    @EventHandler
    public void onPlayerChat(io.papermc.paper.event.player.AsyncChatEvent event) {
        Player player = event.getPlayer();
        ChatInput type = pendingChatInput.get(player.getUniqueId());
        if (type == null) return;

        event.setCancelled(true); // don't broadcast the typed value
        String message = getPlainTitle(event.message());

        if (message.equalsIgnoreCase("cancel")) {
            pendingChatInput.remove(player.getUniqueId());
            Bukkit.getScheduler().runTask(plugin, () -> {
                player.sendMessage(Component.text("Cancelled.", NamedTextColor.GRAY));
                reopenAfterChatInput(player, type);
            });
            return;
        }

        // Free-text (string) inputs bypass the numeric parse.
        if (type == ChatInput.INVIS_FORMAT || type == ChatInput.BYPASS_ADD) {
            String format = message.trim();
            if (format.isEmpty()) {
                Bukkit.getScheduler().runTask(plugin, () -> player.sendMessage(
                        Component.text("Please type a format, or 'cancel'.", NamedTextColor.RED)));
                return;
            }
            pendingChatInput.remove(player.getUniqueId());
            Bukkit.getScheduler().runTask(plugin, () -> applyStringChatInput(player, type, format));
            return;
        }

        int value;
        try {
            value = Integer.parseInt(message.trim());
        } catch (NumberFormatException ex) {
            // Keep the prompt active so the player can try again.
            Bukkit.getScheduler().runTask(plugin, () -> player.sendMessage(
                    Component.text("Please type a whole number, or 'cancel'.", NamedTextColor.RED)));
            return;
        }

        pendingChatInput.remove(player.getUniqueId());
        Bukkit.getScheduler().runTask(plugin, () -> applyChatInput(player, type, value));
    }

    /** Reopens the GUI a chat-input prompt was launched from, once it resolves or is cancelled. */
    private void reopenAfterChatInput(Player player, ChatInput type) {
        switch (type) {
            case INVIS_FORMAT -> openMiscGui(player);
            case MACE_RITUAL_DURATION -> openMaceGui(player);
            case AFK_THRESHOLD -> openAfkGui(player);
            case NEW_PLAYER_GRACE -> openNewPlayerGui(player);
            case COBWEB_DECAY -> openMiscGui(player);
            case VILLAGER_DISCOUNT -> openMiscGui(player);
            case SPLASH_STRENGTH -> openMiscGui(player);
            case BYPASS_ADD -> openBypassGui(player);
            case TEAM_NUMBER -> openTeamsGui(player);
            case ALTAR_SECONDS -> {
                AltarManager.AltarKey key = altarEditing.get(player.getUniqueId());
                if (key != null) openAltarEditGui(player, key);
            }
            default -> openStartGui(player);
        }
    }

    /** Applies a free-text chat input value and returns to the originating menu. */
    private void applyStringChatInput(Player player, ChatInput type, String value) {
        if (type == ChatInput.INVIS_FORMAT) {
            configManager.setObfuscateInvisibleNamesFormat(value);
            configManager.save();
            player.sendMessage(Component.text("Obfuscation format set to ", NamedTextColor.GRAY)
                    .append(Component.text(configManager.getObfuscateInvisibleNamesFormat(), NamedTextColor.WHITE)));
        } else if (type == ChatInput.BYPASS_ADD) {
            addBypassByName(player, value.trim());
        }
        reopenAfterChatInput(player, type);
    }

    /** Resolves a typed name to a player (online, else the offline cache) and lists them. */
    private void addBypassByName(Player sender, String name) {
        org.bukkit.OfflinePlayer target = Bukkit.getPlayerExact(name);
        if (target == null) {
            for (org.bukkit.OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
                if (name.equalsIgnoreCase(offline.getName())) {
                    target = offline;
                    break;
                }
            }
        }
        if (target == null) {
            sender.sendMessage(Component.text("No player called '" + name
                    + "' has been seen on this server.", NamedTextColor.RED));
            return;
        }
        String resolved = target.getName() != null ? target.getName() : name;
        if (!bypassManager.add(target.getUniqueId(), resolved)) {
            sender.sendMessage(Component.text(resolved + " is already on the bypass list.",
                    NamedTextColor.YELLOW));
            return;
        }
        sender.sendMessage(Component.text(resolved, NamedTextColor.YELLOW)
                .append(Component.text(" now bypasses every restriction.", NamedTextColor.GREEN)));
    }

    private void applyChatInput(Player player, ChatInput type, int value) {
        switch (type) {
            case START_BORDER -> {
                configManager.setStartBorderRadius(value);
                player.sendMessage(Component.text("Starting border set to ", NamedTextColor.GRAY)
                        .append(Component.text(borderText(configManager.getStartBorderRadius()), NamedTextColor.GOLD)));
            }
            case END_BORDER -> {
                configManager.setStartBorderEndRadius(value);
                player.sendMessage(Component.text("Post-start border set to ", NamedTextColor.GRAY)
                        .append(Component.text(borderText(configManager.getStartBorderEndRadius()), NamedTextColor.GOLD)));
            }
            case COUNTDOWN_SECONDS -> {
                configManager.setStartCountdownSeconds(value);
                player.sendMessage(Component.text("Countdown set to ", NamedTextColor.GRAY)
                        .append(Component.text(configManager.getStartCountdownSeconds() + "s", NamedTextColor.GOLD)));
            }
            case GRACE_SECONDS -> {
                configManager.setGraceSeconds(value);
                player.sendMessage(Component.text("Grace period set to ", NamedTextColor.GRAY)
                        .append(Component.text(configManager.getGraceSeconds() + "s", NamedTextColor.GOLD)));
            }
            case EXPAND_SECONDS -> {
                configManager.setStartBorderExpandSeconds(value);
                player.sendMessage(Component.text("Border expand speed set to ", NamedTextColor.GRAY)
                        .append(Component.text(expandSpeedText(configManager.getStartBorderExpandSeconds()), NamedTextColor.GOLD)));
            }
            case MACE_RITUAL_DURATION -> {
                configManager.setMaceRitualDuration(value);
                player.sendMessage(Component.text("Mace ritual duration set to ", NamedTextColor.GRAY)
                        .append(Component.text(formatRitualDuration(configManager.getMaceRitualDuration()), NamedTextColor.GOLD)));
            }
            case AFK_THRESHOLD -> {
                configManager.setAfkProtectionSeconds(value);
                player.sendMessage(Component.text("AFK protection threshold set to ", NamedTextColor.GRAY)
                        .append(Component.text(configManager.getAfkProtectionSeconds() + "s", NamedTextColor.GOLD)));
            }
            case NEW_PLAYER_GRACE -> {
                configManager.setNewPlayerGraceSeconds(value);
                int grace = configManager.getNewPlayerGraceSeconds();
                player.sendMessage(Component.text("New-player grace period set to ", NamedTextColor.GRAY)
                        .append(grace > 0
                                ? Component.text(formatGrace(grace), NamedTextColor.GOLD)
                                : Component.text("off", NamedTextColor.RED)));
            }
            case COBWEB_DECAY -> {
                configManager.setCobwebDecaySeconds(value);
                player.sendMessage(Component.text("Cobwebs now decay after ", NamedTextColor.GRAY)
                        .append(Component.text(formatGrace(configManager.getCobwebDecaySeconds()), NamedTextColor.GOLD)));
            }
            case SPLASH_STRENGTH -> {
                configManager.setSplashStrengthDurationSeconds(value);
                player.sendMessage(Component.text("Splash Strength II now lasts ", NamedTextColor.GRAY)
                        .append(Component.text(formatGrace(configManager.getSplashStrengthDurationSeconds()),
                                NamedTextColor.GOLD))
                        .append(Component.text(" at the centre of the splash.", NamedTextColor.GRAY)));
            }
            case VILLAGER_DISCOUNT -> {
                configManager.setVillagerTradeDiscountPerTrade(value);
                player.sendMessage(Component.text("Villagers now lose ", NamedTextColor.GRAY)
                        .append(Component.text(configManager.getVillagerTradeDiscountPerTrade() + " off their price",
                                NamedTextColor.GOLD))
                        .append(Component.text(" per trade.", NamedTextColor.GRAY)));
            }
            case ALTAR_SECONDS -> {
                AltarManager.AltarKey key = altarEditing.get(player.getUniqueId());
                if (key == null || altarManager.getLocation(key) == null) return;
                altarManager.setSeconds(key, value);
                player.sendMessage(Component.text("Ritual time set to ", NamedTextColor.GRAY)
                        .append(Component.text(AltarManager.formatTime(altarManager.getSeconds(key)), NamedTextColor.GOLD)));
            }
            case TEAM_NUMBER -> {
                Integer slot = teamNumberEditing.remove(player.getUniqueId());
                for (TeamNumber n : teamNumbers()) {
                    if (slot == null || n.slot() != slot) continue;
                    n.set().accept(value);
                    player.sendMessage(Component.text(n.name() + " set to ", NamedTextColor.GRAY)
                            .append(Component.text(teamNumberText(n), NamedTextColor.GOLD)));
                }
            }
            default -> { return; } // string-valued inputs are handled in applyStringChatInput
        }
        configManager.save();
        reopenAfterChatInput(player, type);
    }

    private void handleSubGuiClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);
        int slot = event.getSlot();

        // Shield/gapple share the "Manage: " title prefix but use the single-value sub-menu.
        SimpleCooldown simple = simpleEditors.get(player.getUniqueId());
        if (simple != null) {
            handleSimpleCooldownClick(event, player, simple);
            return;
        }

        TrackedItem item = subEditors.get(player.getUniqueId());
        if (item == null) return;

        // Back button
        if (slot == SLOT_BACK) {
            subEditors.remove(player.getUniqueId());
            selectedCombatCooldown.remove(player.getUniqueId());
            openCooldownsGui(player);
            return;
        }

        // ── Disable toggles ── (mirror the row offset used in openSubGui)
        int toggleOffset = item.hasCooldowns ? 0 : 9;
        int fullToggleSlot = (item.hasCombatToggle ? SLOT_TOGGLE_LEFT : SLOT_TOGGLE_CENTER) + toggleOffset;
        int combatToggleSlot = (item.hasFullToggle ? SLOT_TOGGLE_RIGHT : SLOT_TOGGLE_CENTER) + toggleOffset;
        boolean fullSlot = item.hasFullToggle && slot == fullToggleSlot;
        boolean combatSlot = item.hasCombatToggle && slot == combatToggleSlot;

        if (fullSlot) {
            toggleFullEnabled(item, player);
            playToggleSound(player, isFullEnabled(item));
            openSubGui(player, item);
            return;
        }
        if (combatSlot) {
            toggleDisabledInCombat(item, player);
            playToggleSound(player, isDisabledInCombat(item));
            openSubGui(player, item);
            return;
        }

        // ── Cooldown editing ──
        if (item.hasCooldowns) {
            boolean isCombat = selectedCombatCooldown.getOrDefault(player.getUniqueId(), false);
            switch (slot) {
                case SLOT_NORMAL_CD -> {
                    selectedCombatCooldown.put(player.getUniqueId(), false);
                    playClickSound(player);
                    openSubGui(player, item);
                    return;
                }
                case SLOT_COMBAT_CD -> {
                    selectedCombatCooldown.put(player.getUniqueId(), true);
                    playClickSound(player);
                    openSubGui(player, item);
                    return;
                }
                case SLOT_MINUS_10 -> adjustCooldown(item, isCombat, -10);
                case SLOT_MINUS_5 -> adjustCooldown(item, isCombat, -5);
                case SLOT_MINUS_1 -> adjustCooldown(item, isCombat, -1);
                case SLOT_PLUS_1 -> adjustCooldown(item, isCombat, 1);
                case SLOT_PLUS_5 -> adjustCooldown(item, isCombat, 5);
                case SLOT_PLUS_10 -> adjustCooldown(item, isCombat, 10);
                default -> { return; }
            }
            playClickSound(player);
            openSubGui(player, item); // refresh after adjustment
        }
    }

    /** Handles clicks inside a shield/gapple cooldown sub-menu (normal/combat split, no toggles). */
    private void handleSimpleCooldownClick(InventoryClickEvent event, Player player, SimpleCooldown cd) {
        int slot = event.getSlot();

        // Back button
        if (slot == SLOT_BACK) {
            simpleEditors.remove(player.getUniqueId());
            selectedCombatCooldown.remove(player.getUniqueId());
            openCooldownsGui(player);
            return;
        }

        boolean isCombat = selectedCombatCooldown.getOrDefault(player.getUniqueId(), false);
        switch (slot) {
            case SLOT_NORMAL_CD -> {
                selectedCombatCooldown.put(player.getUniqueId(), false);
                playClickSound(player);
                openSimpleCooldownGui(player, cd);
                return;
            }
            case SLOT_COMBAT_CD -> {
                selectedCombatCooldown.put(player.getUniqueId(), true);
                playClickSound(player);
                openSimpleCooldownGui(player, cd);
                return;
            }
            case SLOT_MINUS_10 -> adjustSimpleCooldown(cd, isCombat, -10);
            case SLOT_MINUS_5 -> adjustSimpleCooldown(cd, isCombat, -5);
            case SLOT_MINUS_1 -> adjustSimpleCooldown(cd, isCombat, -1);
            case SLOT_PLUS_1 -> adjustSimpleCooldown(cd, isCombat, 1);
            case SLOT_PLUS_5 -> adjustSimpleCooldown(cd, isCombat, 5);
            case SLOT_PLUS_10 -> adjustSimpleCooldown(cd, isCombat, 10);
            default -> { return; }
        }
        playClickSound(player);
        openSimpleCooldownGui(player, cd); // refresh after adjustment
    }

    // ═══════════════════════════════════════════════════════
    //  Toggle helpers
    // ═══════════════════════════════════════════════════════

    private boolean isFullEnabled(TrackedItem item) {
        return switch (item) {
            case ELYTRA -> configManager.isElytraEnabled();
            default -> true;
        };
    }

    private void toggleFullEnabled(TrackedItem item, Player player) {
        switch (item) {
            case ELYTRA -> {
                configManager.setElytraEnabled(!configManager.isElytraEnabled());
                sendEnabledMessage(player, item.displayName, configManager.isElytraEnabled());
            }
            default -> { return; }
        }
        configManager.save();
    }

    private boolean isDisabledInCombat(TrackedItem item) {
        return switch (item) {
            case ENDER_PEARL -> configManager.isEnderPearlDisabledInCombat();
            case WIND_CHARGE -> configManager.isWindChargeDisabledInCombat();
            case SPEAR -> configManager.isSpearDisabledInCombat();
            case RIPTIDE_TRIDENT -> configManager.isRiptideTridentDisabledInCombat();
            case ELYTRA -> configManager.isElytraDisabledInCombat();
            default -> false;
        };
    }

    private void toggleDisabledInCombat(TrackedItem item, Player player) {
        boolean newValue = !isDisabledInCombat(item);
        switch (item) {
            case ENDER_PEARL -> configManager.setEnderPearlDisabledInCombat(newValue);
            case WIND_CHARGE -> configManager.setWindChargeDisabledInCombat(newValue);
            case SPEAR -> configManager.setSpearDisabledInCombat(newValue);
            case RIPTIDE_TRIDENT -> configManager.setRiptideTridentDisabledInCombat(newValue);
            case ELYTRA -> configManager.setElytraDisabledInCombat(newValue);
            default -> { return; }
        }
        configManager.save();
        player.sendMessage(Component.text(item.displayName + " in combat: ", NamedTextColor.GRAY)
                .append(Component.text(newValue ? "DISABLED" : "ALLOWED",
                        newValue ? NamedTextColor.RED : NamedTextColor.GREEN)));
    }

    // ═══════════════════════════════════════════════════════
    //  Cooldown helpers
    // ═══════════════════════════════════════════════════════

    private void adjustCooldown(TrackedItem item, boolean isCombat, int delta) {
        switch (item) {
            case ENDER_PEARL -> {
                if (isCombat) configManager.setEnderPearlCooldownCombat(configManager.getEnderPearlCooldownCombat() + delta);
                else configManager.setEnderPearlCooldownNormal(configManager.getEnderPearlCooldownNormal() + delta);
            }
            case WIND_CHARGE -> {
                if (isCombat) configManager.setWindChargeCooldownCombat(configManager.getWindChargeCooldownCombat() + delta);
                else configManager.setWindChargeCooldownNormal(configManager.getWindChargeCooldownNormal() + delta);
            }
            case SPEAR -> {
                if (isCombat) configManager.setSpearCooldownCombat(configManager.getSpearCooldownCombat() + delta);
                else configManager.setSpearCooldownNormal(configManager.getSpearCooldownNormal() + delta);
            }
            case MACE -> {
                if (isCombat) configManager.setMaceCooldownCombat(configManager.getMaceCooldownCombat() + delta);
                else configManager.setMaceCooldownNormal(configManager.getMaceCooldownNormal() + delta);
            }
            case RIPTIDE_TRIDENT -> {
                if (isCombat) configManager.setRiptideTridentCooldownCombat(configManager.getRiptideTridentCooldownCombat() + delta);
                else configManager.setRiptideTridentCooldownNormal(configManager.getRiptideTridentCooldownNormal() + delta);
            }
            default -> { return; }
        }
        configManager.save();
    }

    private int getNormalCooldown(TrackedItem item) {
        return switch (item) {
            case ENDER_PEARL -> configManager.getEnderPearlCooldownNormal();
            case WIND_CHARGE -> configManager.getWindChargeCooldownNormal();
            case SPEAR -> configManager.getSpearCooldownNormal();
            case RIPTIDE_TRIDENT -> configManager.getRiptideTridentCooldownNormal();
            case MACE -> configManager.getMaceCooldownNormal();
            default -> 0;
        };
    }

    private int getCombatCooldown(TrackedItem item) {
        return switch (item) {
            case ENDER_PEARL -> configManager.getEnderPearlCooldownCombat();
            case WIND_CHARGE -> configManager.getWindChargeCooldownCombat();
            case SPEAR -> configManager.getSpearCooldownCombat();
            case RIPTIDE_TRIDENT -> configManager.getRiptideTridentCooldownCombat();
            case MACE -> configManager.getMaceCooldownCombat();
            default -> 0;
        };
    }

    /** Formats a cooldown value with the item's unit (ticks for the shield, seconds for the gapple). */
    private String simpleValueText(SimpleCooldown cd, int value) {
        return value + (cd == SimpleCooldown.SHIELD ? " ticks" : "s");
    }

    private int getSimpleNormal(SimpleCooldown cd) {
        return switch (cd) {
            case SHIELD -> configManager.getShieldBlockingDelayNormal();
            case GAPPLE -> configManager.getEnchantedGappleCooldownNormal();
        };
    }

    private int getSimpleCombat(SimpleCooldown cd) {
        return switch (cd) {
            case SHIELD -> configManager.getShieldBlockingDelayCombat();
            case GAPPLE -> configManager.getEnchantedGappleCooldownCombat();
        };
    }

    /**
     * Applies a delta (clamped by the config setters) to a shield/gapple cooldown - its in-combat
     * or out-of-combat value - and persists it. Shield changes are re-applied to online players
     * immediately, respecting each player's current combat state.
     */
    private void adjustSimpleCooldown(SimpleCooldown cd, boolean isCombat, int delta) {
        switch (cd) {
            case SHIELD -> {
                if (isCombat) configManager.setShieldBlockingDelayCombat(configManager.getShieldBlockingDelayCombat() + delta);
                else configManager.setShieldBlockingDelayNormal(configManager.getShieldBlockingDelayNormal() + delta);
                combatManager.refreshShieldDelays();
            }
            case GAPPLE -> {
                if (isCombat) configManager.setEnchantedGappleCooldownCombat(configManager.getEnchantedGappleCooldownCombat() + delta);
                else configManager.setEnchantedGappleCooldownNormal(configManager.getEnchantedGappleCooldownNormal() + delta);
            }
        }
        configManager.save();
    }

    // ═══════════════════════════════════════════════════════
    //  Item builders
    // ═══════════════════════════════════════════════════════

    /**
     * Builds the main-menu icon for a combat item, summarizing its current settings.
     */
    private ItemStack createMainItemIcon(TrackedItem item) {
        List<Component> lore = new ArrayList<>();
        if (item.hasFullToggle) {
            lore.add(statusLine("Status: ", isFullEnabled(item), "ENABLED", "DISABLED"));
        }
        if (item.hasCombatToggle) {
            boolean disabled = isDisabledInCombat(item);
            lore.add(Component.text("In Combat: ", NamedTextColor.GRAY)
                    .append(Component.text(disabled ? "DISABLED" : "ALLOWED",
                            disabled ? NamedTextColor.RED : NamedTextColor.GREEN)));
        }
        if (item.hasCooldowns) {
            lore.add(Component.text("Cooldown: ", NamedTextColor.GRAY)
                    .append(Component.text(getNormalCooldown(item) + "s", NamedTextColor.GREEN))
                    .append(Component.text(" / ", NamedTextColor.DARK_GRAY))
                    .append(Component.text(getCombatCooldown(item) + "s combat", NamedTextColor.RED)));
        }
        lore.add(Component.text("Click to manage", NamedTextColor.YELLOW));
        return createItem(item.material, item.displayName, lore);
    }

    /** Builds the Cooldowns-menu icon for a shield/gapple cooldown, summarizing its normal/combat values. */
    private ItemStack createSimpleCooldownIcon(SimpleCooldown cd) {
        return createItem(cd.material, cd.displayName,
                List.of(
                        Component.text("Cooldown: ", NamedTextColor.GRAY)
                                .append(Component.text(simpleValueText(cd, getSimpleNormal(cd)), NamedTextColor.GREEN))
                                .append(Component.text(" / ", NamedTextColor.DARK_GRAY))
                                .append(Component.text(simpleValueText(cd, getSimpleCombat(cd)) + " combat", NamedTextColor.RED)),
                        Component.text("Click to manage", NamedTextColor.YELLOW)
                ));
    }

    private ItemStack createFullToggleItem(TrackedItem item) {
        boolean enabled = isFullEnabled(item);
        return createItem(enabled ? item.material : Material.BARRIER,
                "Enable " + item.displayName,
                List.of(
                        statusLine("Status: ", enabled, "ENABLED", "DISABLED"),
                        clickToToggle()
                ));
    }

    private ItemStack createCombatToggleItem(TrackedItem item) {
        boolean disabled = isDisabledInCombat(item);
        return createItem(disabled ? Material.IRON_SWORD : Material.SHIELD,
                "Disable in Combat",
                List.of(
                        Component.text("Disabled in Combat: ", NamedTextColor.GRAY)
                                .append(Component.text(disabled ? "YES" : "NO",
                                        disabled ? NamedTextColor.RED : NamedTextColor.GREEN)),
                        clickToToggle()
                ));
    }

    private ItemStack createItem(Material material, String name, List<Component> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.WHITE, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        if (!lore.isEmpty()) {
            List<Component> styledLore = new ArrayList<>();
            for (Component line : lore) {
                styledLore.add(line.decoration(TextDecoration.ITALIC, false));
            }
            meta.lore(styledLore);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        stack.setItemMeta(meta);
        return stack;
    }

    private ItemStack createItem(Material material, String name) {
        return createItem(material, name, List.of());
    }

    /**
     * Same as {@link #createItem(Material, String, List)} but adds an enchantment glint when
     * {@code glint} is true - used to highlight the currently selected option.
     */
    private ItemStack createItem(Material material, String name, List<Component> lore, boolean glint) {
        ItemStack stack = createItem(material, name, lore);
        if (glint) {
            ItemMeta meta = stack.getItemMeta();
            meta.setEnchantmentGlintOverride(true);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    // ═══════════════════════════════════════════════════════
    //  Small helpers
    // ═══════════════════════════════════════════════════════

    private Component statusLine(String prefix, boolean on, String onText, String offText) {
        return Component.text(on ? "◉ " : "○ ", on ? NamedTextColor.GREEN : NamedTextColor.RED)
                .append(Component.text(prefix, NamedTextColor.GRAY))
                .append(enabledText(on, onText, offText));
    }

    private Component enabledText(boolean on, String onText, String offText) {
        return Component.text(on ? onText : offText, on ? NamedTextColor.GREEN : NamedTextColor.RED);
    }

    private Component clickToToggle() {
        return Component.text("Click to toggle", NamedTextColor.YELLOW);
    }

    // ═══════════════════════════════════════════════════════
    //  GUI sound effects
    // ═══════════════════════════════════════════════════════

    /**
     * Plays a lever-flip click whenever a boolean toggle is changed, pitched up when the
     * setting was turned on and down when turned off so the direction is audible.
     */
    private void playToggleSound(Player player, boolean on) {
        player.playSound(player.getLocation(), Sound.BLOCK_LEVER_CLICK, 0.8f, on ? 1.2f : 0.7f);
    }

    /** A button-press click for value changes (+/- increase/decrease, cycling, selection). */
    private void playClickSound(Player player) {
        player.playSound(player.getLocation(), Sound.BLOCK_WOODEN_BUTTON_CLICK_ON, 0.6f, 1.0f);
    }

    /** The dispenser "dispense" sound played when a click navigates into a different menu. */
    private void playOpenSound(Player player) {
        player.playSound(player.getLocation(), Sound.BLOCK_DISPENSER_DISPENSE, 0.5f, 1.0f);
    }

    private void sendEnabledMessage(Player player, String itemName, boolean enabled) {
        player.sendMessage(Component.text(itemName + " is now ", NamedTextColor.GRAY)
                .append(enabledText(enabled, "ENABLED", "DISABLED")));
    }

    private String formatCombatTimers() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < COMBAT_TIMERS.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(COMBAT_TIMERS[i]).append("s");
        }
        return sb.toString();
    }

    /**
     * Extract plain text from a Component title for comparison.
     */
    private String getPlainTitle(Component title) {
        if (title == null) return null;
        StringBuilder sb = new StringBuilder();
        extractText(title, sb);
        return sb.toString().trim();
    }

    private void extractText(Component component, StringBuilder sb) {
        if (component instanceof net.kyori.adventure.text.TextComponent text) {
            sb.append(text.content());
        }
        for (Component child : component.children()) {
            extractText(child, sb);
        }
    }
}
