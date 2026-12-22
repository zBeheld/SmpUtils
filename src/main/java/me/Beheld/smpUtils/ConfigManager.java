package me.Beheld.smpUtils;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ConfigManager {

    private final SmpUtils plugin;

    // PVP
    private boolean pvpEnabled;
    private boolean crystalPvpEnabled;

    // Combat
    private int combatDurationSeconds;
    // Whether the combat/PvP timer system is active at all (tags, boss bar, combat-log punishment).
    private boolean combatTimersEnabled;
    // When false, combat-tagged players can't open storage containers (restocking blocked).
    private boolean restockingEnabled;
    // What happens to a player who logs out while combat-tagged. One of COMBAT_LOG_PUNISHMENTS.
    private String combatLogPunishment;
    // How long a combat-log villager stands before vanishing and voiding the punishment.
    private int combatLogVillagerSeconds;

    /** Available combat-log punishments, cycled through in the PvP timer submenu. */
    public static final List<String> COMBAT_LOG_PUNISHMENTS = List.of("KILL", "DROP_ITEMS", "VILLAGER", "NOTHING");

    // Item settings (ender-pearl, wind-charge, spear can be disabled in combat + have cooldowns)
    private boolean enderPearlDisabledInCombat;
    private int enderPearlCooldownNormal;
    private int enderPearlCooldownCombat;

    private boolean windChargeDisabledInCombat;
    private int windChargeCooldownNormal;
    private int windChargeCooldownCombat;

    private boolean spearDisabledInCombat;
    private int spearCooldownNormal;
    private int spearCooldownCombat;

    private boolean riptideTridentDisabledInCombat;
    private int riptideTridentCooldownNormal;
    private int riptideTridentCooldownCombat;

    private boolean elytraEnabled;
    private boolean elytraDisabledInCombat;

    private boolean arrowsEnabled;

    // Banned potions, keyed by base PotionType "family" (e.g. STRENGTH). Tier 1 = the base
    // variant, Tier 2 = the extended (LONG_) / strong (STRONG_) variants.
    private final Set<PotionType> disabledTier1 = new HashSet<>();
    private final Set<PotionType> disabledTier2 = new HashSet<>();

    // Enchant caps
    // Per-enchantment max-level overrides (keyed by enchant key path, e.g. "sharpness").
    // Absent = no cap (vanilla max). Banned enchantments are stripped entirely.
    private final Map<String, Integer> enchantMaxLevels = new LinkedHashMap<>();
    private final Set<String> bannedEnchants = new HashSet<>();
    // Shield blocking delay (ticks before a raised shield blocks); separate in/out of combat values.
    private int shieldBlockingDelayNormal;
    private int shieldBlockingDelayCombat;

    // Enchanted golden apple eat cooldown (seconds; 0 = none); separate in/out of combat values.
    private int enchantedGappleCooldownNormal;
    private int enchantedGappleCooldownCombat;

    // Per-source damage caps (max damage dealt to a player; 100 = effectively no limit)
    public static final List<String> DAMAGE_LIMITERS =
            List.of("spear", "mace", "tnt", "fall", "arrows", "crystals", "anchors");
    private final Map<String, Double> damageLimits = new LinkedHashMap<>();

    // Extra rule toggles
    private boolean locatorBarEnabled;
    // Per-dimension locator bar, only consulted while locatorBarEnabled is true.
    private boolean locatorBarOverworld;
    private boolean locatorBarNether;
    private boolean locatorBarEnd;
    private boolean onePlayerSleepEnabled;
    private boolean deathBanEnabled;
    private boolean afkProtectionEnabled;
    private int afkProtectionSeconds;
    private boolean nakedProtectionEnabled;
    private boolean banBedBombing;
    private boolean banKillingVillagers;
    private boolean obfuscateInvisibleNames;
    private String obfuscateInvisibleNamesFormat;
    private boolean infiniteVillagerRestocks;
    private boolean immortalDeathDrops;
    private boolean stringDupersEnabled;
    private boolean banStasis;
    private boolean villagerPickup;
    // Villager claiming (ownership stored on the entity; see me.Beheld.smpUtils.villagers)
    private boolean villagerClaimingEnabled;
    private boolean protectClaimedVillagers;
    private boolean claimedVillagersImmuneToKill;
    private boolean claimedZombiesPassive;
    private boolean allowTradingOthersVillagers;
    private boolean showOwnerOnInteract;
    private int maxClaimsPerPlayer;

    // Villager prices fall the more you trade with that villager (tracked on the villager).
    private boolean villagerTradeDiscountEnabled;
    private int villagerTradeDiscountPerTrade;
    private int villagerTradeDiscountMax;
    // When true, throwing an ender pearl makes the thrower glow for 10 seconds.
    private boolean enderPearlGlowEnabled;
    // When true, a player drops their own head when they die.
    private boolean playerHeadDropsEnabled;
    // Master switch for the restriction-bypass system (the /bypass list and smputils.bypass.* perms).
    private boolean bypassEnabled;
    // Materials whose limit is only enforced while the holder is combat-tagged (per item).
    private final Set<Material> itemLimitCombatOnly = new LinkedHashSet<>();
    // Splash Strength II duration buff (vanilla splash Strength II is only 1:30).
    private boolean splashStrengthBuffEnabled;
    private int splashStrengthDurationSeconds;
    // Player-placed cobwebs rot away after this many seconds.
    private boolean cobwebDecayEnabled;
    private int cobwebDecaySeconds;

    // Custom "Leviathan" gear ability tuning (see me.Beheld.smpUtils.customgear).
    private double scarredMaxReduction;   // chestplate max damage reduction at/below the threshold
    private int scarredThreshold;         // chestplate durability at/below which the max applies
    private double outnumberedRadius;     // leggings: block radius to count nearby players
    private int outnumberedCap;           // leggings: max players counted
    private double outnumberedPerPlayer;  // leggings: melee bonus per nearby player
    private int graceRefreshTicks;        // boots: Dolphin's Grace effect duration (refreshed)

    // ── The Crown (a single unique netherite helmet; see me.Beheld.smpUtils.crown) ──
    private boolean crownEnabled;
    private boolean crownGlowing;
    private boolean crownYellowTabName;
    private double crownBonusHearts;        // MAX_HEALTH bonus in half-hearts (10.0 = 5 hearts)
    private double crownOutnumberedRadius;
    private int crownOutnumberedCap;
    private double crownOutnumberedPerPlayer;
    private boolean crownNetherCoords;
    private int crownKitCooldownHours;
    private final List<ItemStack> crownKitItems = new ArrayList<>();
    private boolean crownTransferToKiller;
    private boolean crownBroadcastTransfer;
    private double doubleJumpVelocity;    // leggings: upward velocity applied by the double jump
    private double deepSightRadius;       // helmet: radius within which nearby players are made to glow

    // New-player settings (starter kit lives in newplayers.yml via NewPlayerManager)
    // Soft-death charges granted to a brand-new player: while they have charges, dying keeps their
    // inventory and consumes one charge. 0 = feature off (new players get no charges).
    private int newPlayerSoftDeathCharges;
    // Seconds of PvP-off grace a brand-new player gets. When it ends their soft-death charges are
    // also removed. 0 = no grace period.
    private int newPlayerGraceSeconds;

    // Economy (SmpUtils provides its own Vault economy; see me.Beheld.smpUtils.economy)
    private boolean economyEnabled;
    private double startingBalance;
    private String currencySymbol;
    private boolean killRewardEnabled;
    private double mobKillReward;
    private double playerKillReward;
    private boolean tablistBalanceEnabled;

    // Teams (main menu -> Teams; see me.Beheld.smpUtils.team)
    private boolean teamsEnabled;
    private boolean teamFriendlyFireAllowed;
    private boolean teamDefaultFriendlyFire;
    private boolean teamHomesEnabled;
    private boolean teamWarpsEnabled;
    private boolean teamChatEnabled;
    private boolean teamAlliesEnabled;
    private boolean teamEnemiesEnabled;
    private boolean teamChestEnabled;
    private boolean teamBankEnabled;
    private boolean teamChatPrefixEnabled;
    private boolean teamTabListEnabled;
    private boolean teamNametagsEnabled;
    private boolean teamTeleportCombatBlocked;
    private boolean teamAnnounceMembership;
    private int teamMaxSize;
    private int teamMaxAllies;
    private int teamMaxEnemies;
    private int teamMaxWarps;
    private int teamTeleportDelay;
    private int teamTeleportCooldown;
    private int teamChestRows;
    private int teamNameMinLength;
    private int teamNameMaxLength;
    private int teamPrefixMaxLength;
    private int teamInviteExpirySeconds;
    private double teamCreateCost;
    private double teamBankLimit;
    private List<String> teamBannedNames = new ArrayList<>();

    // Auction house (Misc -> Auction House)
    private boolean auctionHouseEnabled;
    private double auctionMinPrice;
    private double auctionMaxPrice;
    private int auctionMaxListingsPerPlayer;
    private int auctionExpiryScanSeconds;
    private int auctionPageSize;

    // Dimension control (true = open / accessible)
    private boolean endOpen;
    private boolean netherOpen;

    // Custom recipes
    private boolean easyGapsEnabled;
    private boolean easyWebsEnabled;
    private boolean goldenHeadEnabled;
    private boolean breezeRodsEnabled;
    private boolean ghastHarnessEnabled;
    private boolean amethystPickaxeEnabled;

    // TNT minecart controls
    private boolean tntCartDamageEnabled;
    private double tntCartMaxDamage;
    private boolean instaCartEnabled;
    private boolean xboxEnabled;

    // Mace settings
    public static final List<String> MACE_ENCHANTMENTS = List.of("DENSITY", "BREACH", "WIND_BURST");
    private boolean maceRitualEnabled;
    private int maceRitualDuration;
    private int maceMaxMaces;
    // Mace attack cooldown in seconds (0 = none), separate in/out of combat.
    private int maceCooldownNormal;
    private int maceCooldownCombat;
    private boolean maceBanned;
    private final Map<String, Boolean> maceEnchantmentEnabled = new LinkedHashMap<>();

    // Netherite bans (granular, GUI-driven)
    public static final List<String> NETHERITE_CATEGORIES = List.of("tools", "armor", "weapons", "ingot", "scrap", "template");
    public static final List<String> NETHERITE_BAN_TYPES = List.of("ban-all", "ban-equipping", "ban-crafting", "ban-pickup");
    private final Map<String, Map<String, Boolean>> netheriteBans = new LinkedHashMap<>();
    private final List<String> bannedItems = new ArrayList<>();

    // Item limits: the most of a material a player may hold at once (0 = banned outright).
    // GUI-driven via Misc -> Item Limits; counting includes bundles and shulker boxes.
    private final Map<Material, Integer> itemLimits = new LinkedHashMap<>();

    // Custom item rituals: gate crafting of an item behind a mace-style ritual. Each has an
    // enabled flag, a duration, and a "crafts remaining" quota; when the quota hits 0 a craft
    // attempt triggers the ritual instead. GUI-driven via Misc -> Item Rituals.
    private final Map<Material, RitualSettings> rituals = new LinkedHashMap<>();

    // Items banned from being placed in storage (chests, barrels, shulkers, item frames, etc.).
    // A shulker box or bundle containing a banned item is itself blocked. GUI-driven via Misc.
    private final Set<Material> storageBannedItems = new LinkedHashSet<>();

    /** Mutable per-item ritual settings. */
    public static final class RitualSettings {
        public boolean enabled;
        public int duration;   // ritual length in seconds
        public int remaining;  // how many more of the item can be crafted before a ritual is required

        public RitualSettings(boolean enabled, int duration, int remaining) {
            this.enabled = enabled;
            this.duration = duration;
            this.remaining = remaining;
        }
    }

    // Start options (managed via Misc -> Start Options; applied by Confirm and /start)
    // Border radii are the distance from (0,0) to the edge; the Bukkit border size is twice this.
    private int startBorderRadius;
    private int startBorderEndRadius;
    private int startBorderExpandSeconds;
    private boolean startCountdownEnabled;
    private int startCountdownSeconds;
    private int startSteakAmount;
    private int graceSeconds;
    // Gamemode applied to everyone when a round is prepared (before /start) and after /start runs.
    private GameMode startGamemodeBefore;
    private GameMode startGamemodeAfter;

    public ConfigManager(SmpUtils plugin) {
        this.plugin = plugin;
        plugin.saveDefaultConfig();
        load();
    }

    public void load() {
        plugin.reloadConfig();
        FileConfiguration config = plugin.getConfig();

        pvpEnabled = config.getBoolean("pvp-enabled", true);
        crystalPvpEnabled = config.getBoolean("crystal-pvp-enabled", true);
        combatDurationSeconds = config.getInt("combat.duration-seconds", 30);
        combatTimersEnabled = config.getBoolean("combat.timers-enabled", true);
        restockingEnabled = config.getBoolean("combat.restocking-enabled", true);
        combatLogPunishment = normalizePunishment(config.getString("combat.log-punishment", "KILL"));
        combatLogVillagerSeconds = Math.max(1, config.getInt("combat.log-villager-seconds", 120));

        enderPearlDisabledInCombat = config.getBoolean("items.ender-pearl.disabled-in-combat", false);
        enderPearlCooldownNormal = config.getInt("items.ender-pearl.cooldown-normal", 1);
        enderPearlCooldownCombat = config.getInt("items.ender-pearl.cooldown-combat", 16);

        windChargeDisabledInCombat = config.getBoolean("items.wind-charge.disabled-in-combat", false);
        windChargeCooldownNormal = config.getInt("items.wind-charge.cooldown-normal", 2);
        windChargeCooldownCombat = config.getInt("items.wind-charge.cooldown-combat", 10);

        spearDisabledInCombat = config.getBoolean("items.spear.disabled-in-combat", false);
        spearCooldownNormal = config.getInt("items.spear.cooldown-normal", 1);
        spearCooldownCombat = config.getInt("items.spear.cooldown-combat", 8);

        riptideTridentDisabledInCombat = config.getBoolean("items.riptide-trident.disabled-in-combat", true);
        riptideTridentCooldownNormal = config.getInt("items.riptide-trident.cooldown-normal", 1);
        riptideTridentCooldownCombat = config.getInt("items.riptide-trident.cooldown-combat", 10);

        elytraEnabled = config.getBoolean("items.elytra.enabled", true);
        elytraDisabledInCombat = config.getBoolean("items.elytra.disabled-in-combat", true);

        arrowsEnabled = config.getBoolean("items.arrows.enabled", false);

        disabledTier1.clear();
        for (String name : config.getStringList("potions.tier1-banned")) {
            PotionType type = parsePotionFamily(name);
            if (type != null) disabledTier1.add(type);
        }
        disabledTier2.clear();
        for (String name : config.getStringList("potions.tier2-banned")) {
            PotionType type = parsePotionFamily(name);
            if (type != null) disabledTier2.add(type);
        }

        enchantMaxLevels.clear();
        ConfigurationSection limitsSection = config.getConfigurationSection("enchant-limits");
        if (limitsSection != null) {
            for (String key : limitsSection.getKeys(false)) {
                enchantMaxLevels.put(key.toLowerCase(Locale.ROOT), limitsSection.getInt(key));
            }
        }
        bannedEnchants.clear();
        for (String name : config.getStringList("enchant-bans")) {
            if (name != null) bannedEnchants.add(name.toLowerCase(Locale.ROOT));
        }
        // Migrate the old single-value keys: fall back to them so existing configs keep their value.
        int legacyShield = config.getInt("shield-blocking-delay", 5);
        shieldBlockingDelayNormal = config.getInt("shield.blocking-delay-normal", legacyShield);
        shieldBlockingDelayCombat = config.getInt("shield.blocking-delay-combat", legacyShield);
        int legacyGapple = config.getInt("enchanted-gapple-cooldown", 0);
        enchantedGappleCooldownNormal = config.getInt("enchanted-gapple.cooldown-normal", legacyGapple);
        enchantedGappleCooldownCombat = config.getInt("enchanted-gapple.cooldown-combat", legacyGapple);
        damageLimits.clear();
        for (String key : DAMAGE_LIMITERS) {
            damageLimits.put(key, config.getDouble("damage-limiters." + key, 100.0));
        }

        locatorBarEnabled = config.getBoolean("locator-bar-enabled", true);
        locatorBarOverworld = config.getBoolean("locator-bar-overworld", true);
        locatorBarNether = config.getBoolean("locator-bar-nether", true);
        locatorBarEnd = config.getBoolean("locator-bar-end", true);
        onePlayerSleepEnabled = config.getBoolean("one-player-sleep", false);
        deathBanEnabled = config.getBoolean("death-ban", false);
        afkProtectionEnabled = config.getBoolean("afk-protection-enabled", false);
        afkProtectionSeconds = Math.max(1, config.getInt("afk-protection-seconds", 60));
        nakedProtectionEnabled = config.getBoolean("naked-protection-enabled", false);
        banBedBombing = config.getBoolean("ban-bed-bombing", false);
        banKillingVillagers = config.getBoolean("ban-killing-villagers", false);
        obfuscateInvisibleNames = config.getBoolean("obfuscate-invisible-names", false);
        obfuscateInvisibleNamesFormat = config.getString("obfuscate-invisible-names-format", "&k????&r");
        infiniteVillagerRestocks = config.getBoolean("infinite-villager-restocks", false);
        immortalDeathDrops = config.getBoolean("immortal-death-drops", false);
        stringDupersEnabled = config.getBoolean("string-dupers-enabled", false);
        banStasis = config.getBoolean("ban-stasis", false);
        villagerPickup = config.getBoolean("villager-pickup", false);
        villagerClaimingEnabled = config.getBoolean("villagers.enabled", true);
        protectClaimedVillagers = config.getBoolean("villagers.protect-from-damage", true);
        claimedVillagersImmuneToKill = config.getBoolean("villagers.immune-to-kill-command", false);
        claimedZombiesPassive = config.getBoolean("villagers.claimed-zombies-passive", true);
        allowTradingOthersVillagers = config.getBoolean("villagers.allow-trading-others-villagers", true);
        showOwnerOnInteract = config.getBoolean("villagers.show-owner-on-interact", true);
        maxClaimsPerPlayer = Math.max(0, config.getInt("villagers.max-claims-per-player", 0));
        villagerTradeDiscountEnabled = config.getBoolean("villager-trade-discount.enabled", false);
        villagerTradeDiscountPerTrade = Math.max(1, config.getInt("villager-trade-discount.per-trade", 1));
        villagerTradeDiscountMax = Math.max(0, config.getInt("villager-trade-discount.max", 0));
        enderPearlGlowEnabled = config.getBoolean("ender-pearl-glow-enabled", false);
        playerHeadDropsEnabled = config.getBoolean("player-head-drops-enabled", false);
        bypassEnabled = config.getBoolean("bypass-enabled", true);
        itemLimitCombatOnly.clear();
        // Tolerates the old boolean form of this key: getStringList returns empty for it.
        for (String name : config.getStringList("item-limits-combat-only")) {
            if (name == null || name.trim().isEmpty()) continue;
            Material material = Material.matchMaterial(name.trim().toUpperCase(Locale.ROOT));
            if (material == null) {
                plugin.getLogger().warning("Unknown material in item-limits-combat-only: " + name);
                continue;
            }
            itemLimitCombatOnly.add(material);
        }
        splashStrengthBuffEnabled = config.getBoolean("splash-strength-buff-enabled", false);
        splashStrengthDurationSeconds = Math.max(1, config.getInt("splash-strength-duration-seconds", 480));
        cobwebDecayEnabled = config.getBoolean("cobweb-decay-enabled", false);
        cobwebDecaySeconds = Math.max(1, config.getInt("cobweb-decay-seconds", 30));

        scarredMaxReduction = Math.max(0.0, Math.min(1.0, config.getDouble("custom-gear.scarred-max-reduction", 0.70)));
        scarredThreshold = Math.max(1, config.getInt("custom-gear.scarred-threshold", 70));
        outnumberedRadius = Math.max(0.0, config.getDouble("custom-gear.outnumbered-radius", 10.0));
        outnumberedCap = Math.max(0, config.getInt("custom-gear.outnumbered-cap", 4));
        outnumberedPerPlayer = Math.max(0.0, config.getDouble("custom-gear.outnumbered-per-player", 0.05));
        graceRefreshTicks = Math.max(20, config.getInt("custom-gear.grace-refresh-ticks", 200));

        crownEnabled = config.getBoolean("crown.enabled", true);
        crownGlowing = config.getBoolean("crown.glowing", true);
        crownYellowTabName = config.getBoolean("crown.yellow-tab-name", true);
        crownBonusHearts = Math.max(0.0, config.getDouble("crown.bonus-hearts", 10.0));
        crownOutnumberedRadius = Math.max(0.0, config.getDouble("crown.outnumbered-radius", 10.0));
        crownOutnumberedCap = Math.max(0, config.getInt("crown.outnumbered-cap", 6));
        crownOutnumberedPerPlayer = Math.max(0.0, config.getDouble("crown.outnumbered-per-player", 0.07));
        crownNetherCoords = config.getBoolean("crown.nether-coords", true);
        crownKitCooldownHours = Math.max(0, config.getInt("crown.kit-cooldown-hours", 24));
        crownTransferToKiller = config.getBoolean("crown.transfer-to-killer", true);
        crownBroadcastTransfer = config.getBoolean("crown.broadcast-transfer", true);
        loadCrownKitItems(config.getStringList("crown.kit-items"));
        doubleJumpVelocity = Math.max(0.0, config.getDouble("custom-gear.double-jump-velocity", 0.9));
        deepSightRadius = Math.max(0.0, config.getDouble("custom-gear.deep-sight-radius", 30.0));
        newPlayerSoftDeathCharges = Math.max(0, config.getInt("new-player.soft-death-charges", 0));
        newPlayerGraceSeconds = Math.max(0, config.getInt("new-player.grace-seconds", 0));

        economyEnabled = config.getBoolean("economy-enabled", true);
        startingBalance = Math.max(0.0, config.getDouble("economy.starting-balance", 0.0));
        currencySymbol = config.getString("economy.currency-symbol", "$");
        killRewardEnabled = config.getBoolean("economy.kill-reward.enabled", true);
        mobKillReward = Math.max(0.0, config.getDouble("economy.kill-reward.mob", 1.0));
        playerKillReward = Math.max(0.0, config.getDouble("economy.kill-reward.player", 10.0));
        tablistBalanceEnabled = config.getBoolean("economy.tablist-enabled", true);

        auctionHouseEnabled = config.getBoolean("auction-house-enabled", false);
        auctionMinPrice = Math.max(0.0, config.getDouble("auction.min-price", 10.0));
        auctionMaxPrice = config.getDouble("auction.max-price", 1.0E9);
        auctionMaxListingsPerPlayer = config.getInt("auction.max-listings-per-player", 5);
        auctionExpiryScanSeconds = Math.max(5, config.getInt("auction.expired-scan-interval-seconds", 60));
        auctionPageSize = Math.max(1, Math.min(45, config.getInt("auction.browse-page-size", 45)));

        teamsEnabled = config.getBoolean("teams-enabled", true);
        teamFriendlyFireAllowed = config.getBoolean("teams.friendly-fire-allowed", true);
        teamDefaultFriendlyFire = config.getBoolean("teams.default-friendly-fire", false);
        teamHomesEnabled = config.getBoolean("teams.homes-enabled", true);
        teamWarpsEnabled = config.getBoolean("teams.warps-enabled", true);
        teamChatEnabled = config.getBoolean("teams.chat-enabled", true);
        teamAlliesEnabled = config.getBoolean("teams.allies-enabled", true);
        teamEnemiesEnabled = config.getBoolean("teams.enemies-enabled", true);
        teamChestEnabled = config.getBoolean("teams.chest-enabled", true);
        teamBankEnabled = config.getBoolean("teams.bank-enabled", true);
        teamChatPrefixEnabled = config.getBoolean("teams.chat-prefix-enabled", true);
        teamTabListEnabled = config.getBoolean("teams.tab-list-enabled", true);
        teamNametagsEnabled = config.getBoolean("teams.nametags-enabled", true);
        teamTeleportCombatBlocked = config.getBoolean("teams.block-teleport-in-combat", true);
        teamAnnounceMembership = config.getBoolean("teams.announce-membership", true);
        setTeamMaxSize(config.getInt("teams.max-size", 8));
        setTeamMaxAllies(config.getInt("teams.max-allies", 4));
        setTeamMaxEnemies(config.getInt("teams.max-enemies", 2));
        setTeamMaxWarps(config.getInt("teams.max-warps", 2));
        setTeamTeleportDelay(config.getInt("teams.teleport-delay-seconds", 3));
        setTeamTeleportCooldown(config.getInt("teams.teleport-cooldown-seconds", 120));
        setTeamChestRows(config.getInt("teams.chest-rows", 3));
        setTeamNameMinLength(config.getInt("teams.name-min-length", 3));
        setTeamNameMaxLength(config.getInt("teams.name-max-length", 16));
        setTeamPrefixMaxLength(config.getInt("teams.prefix-max-length", 8));
        setTeamInviteExpirySeconds(config.getInt("teams.invite-expiry-seconds", 60));
        setTeamCreateCost(config.getDouble("teams.create-cost", 0.0));
        setTeamBankLimit(config.getDouble("teams.bank-limit", 0.0));
        teamBannedNames = new ArrayList<>(config.getStringList("teams.banned-names"));

        endOpen = config.getBoolean("dimensions.end-open", true);
        netherOpen = config.getBoolean("dimensions.nether-open", true);
        easyGapsEnabled = config.getBoolean("recipes.easy-gaps", false);
        easyWebsEnabled = config.getBoolean("recipes.easy-webs", false);
        goldenHeadEnabled = config.getBoolean("recipes.golden-head", false);
        breezeRodsEnabled = config.getBoolean("recipes.breeze-rods", false);
        ghastHarnessEnabled = config.getBoolean("recipes.ghast-harness", true);
        amethystPickaxeEnabled = config.getBoolean("recipes.amethyst-pickaxe", true);
        tntCartDamageEnabled = config.getBoolean("tnt-cart-damage-enabled", true);
        tntCartMaxDamage = config.getDouble("tnt-cart-max-damage", 20.0);
        instaCartEnabled = config.getBoolean("tnt-insta-cart-enabled", false);
        xboxEnabled = config.getBoolean("tnt-xbox-enabled", false);

        startBorderRadius = config.getInt("start.border-start", 500);
        startBorderEndRadius = config.getInt("start.border-end", 5000);
        startBorderExpandSeconds = config.getInt("start.border-expand-seconds", 60);
        startCountdownEnabled = config.getBoolean("start.countdown-enabled", true);
        startCountdownSeconds = config.getInt("start.countdown-seconds", 5);
        startSteakAmount = config.getInt("start.steak-amount", 64);
        graceSeconds = config.getInt("start.grace-seconds", 300);
        startGamemodeBefore = parseGameMode(config.getString("start.gamemode-before"), GameMode.SURVIVAL);
        startGamemodeAfter = parseGameMode(config.getString("start.gamemode-after"), GameMode.SURVIVAL);

        itemLimits.clear();
        ConfigurationSection itemLimitsSection = config.getConfigurationSection("item-limits");
        if (itemLimitsSection != null) {
            for (String key : itemLimitsSection.getKeys(false)) {
                try {
                    Material material = Material.valueOf(key.toUpperCase(Locale.ROOT));
                    itemLimits.put(material, Math.max(0, itemLimitsSection.getInt(key)));
                } catch (IllegalArgumentException ignored) {
                    // Unknown material (e.g. from a different version) - skip it.
                }
            }
        }

        rituals.clear();
        ConfigurationSection ritualsSection = config.getConfigurationSection("rituals");
        if (ritualsSection != null) {
            for (String key : ritualsSection.getKeys(false)) {
                try {
                    Material material = Material.valueOf(key.toUpperCase(Locale.ROOT));
                    boolean en = ritualsSection.getBoolean(key + ".enabled", true);
                    int dur = Math.max(60, Math.min(3600, ritualsSection.getInt(key + ".duration", 900)));
                    int rem = Math.max(0, ritualsSection.getInt(key + ".remaining", 0));
                    rituals.put(material, new RitualSettings(en, dur, rem));
                } catch (IllegalArgumentException ignored) {
                    // Unknown material - skip it.
                }
            }
        }

        storageBannedItems.clear();
        for (String name : config.getStringList("storage-banned-items")) {
            try {
                storageBannedItems.add(Material.valueOf(name.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                // Unknown material - skip it.
            }
        }

        loadMaceSettings(config);
        loadNetheriteBans(config);
    }

    private static PotionType parsePotionFamily(String name) {
        if (name == null) return null;
        try {
            return PotionType.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private void loadNetheriteBans(FileConfiguration config) {
        netheriteBans.clear();
        for (String category : NETHERITE_CATEGORIES) {
            Map<String, Boolean> types = new LinkedHashMap<>();
            for (String banType : NETHERITE_BAN_TYPES) {
                types.put(banType, config.getBoolean("netherite-bans." + category + "." + banType, false));
            }
            netheriteBans.put(category, types);
        }

        bannedItems.clear();
        List<String> defaults = List.of(
                "NETHERITE_INGOT", "NETHERITE_SCRAP", "NETHERITE_SWORD", "NETHERITE_PICKAXE",
                "NETHERITE_AXE", "NETHERITE_SHOVEL", "NETHERITE_HOE", "NETHERITE_HELMET",
                "NETHERITE_CHESTPLATE", "NETHERITE_LEGGINGS", "NETHERITE_BOOTS", "NETHERITE_BLOCK",
                "NETHERITE_UPGRADE_SMITHING_TEMPLATE");
        bannedItems.addAll(config.getStringList("banned-items"));
        if (bannedItems.isEmpty()) {
            bannedItems.addAll(defaults);
        }
    }

    private void loadMaceSettings(FileConfiguration config) {
        maceRitualEnabled = config.getBoolean("mace.ritual-enabled", false);
        maceRitualDuration = config.getInt("mace.ritual-duration", 900);
        maceMaxMaces = config.getInt("mace.max-maces", 1);
        maceCooldownNormal = Math.max(0, config.getInt("mace.cooldown-normal", 0));
        maceCooldownCombat = Math.max(0, config.getInt("mace.cooldown-combat", 0));
        maceBanned = config.getBoolean("mace.banned", false);
        maceEnchantmentEnabled.clear();
        for (String name : MACE_ENCHANTMENTS) {
            maceEnchantmentEnabled.put(name, config.getBoolean("mace.enchantments." + name, true));
        }
    }

    public void save() {
        FileConfiguration config = plugin.getConfig();

        config.set("pvp-enabled", pvpEnabled);
        config.set("crystal-pvp-enabled", crystalPvpEnabled);
        config.set("combat.duration-seconds", combatDurationSeconds);
        config.set("combat.timers-enabled", combatTimersEnabled);
        config.set("combat.restocking-enabled", restockingEnabled);
        config.set("combat.log-punishment", combatLogPunishment);
        config.set("combat.log-villager-seconds", combatLogVillagerSeconds);

        config.set("items.ender-pearl.disabled-in-combat", enderPearlDisabledInCombat);
        config.set("items.ender-pearl.cooldown-normal", enderPearlCooldownNormal);
        config.set("items.ender-pearl.cooldown-combat", enderPearlCooldownCombat);

        config.set("items.wind-charge.disabled-in-combat", windChargeDisabledInCombat);
        config.set("items.wind-charge.cooldown-normal", windChargeCooldownNormal);
        config.set("items.wind-charge.cooldown-combat", windChargeCooldownCombat);

        config.set("items.spear.disabled-in-combat", spearDisabledInCombat);
        config.set("items.spear.cooldown-normal", spearCooldownNormal);
        config.set("items.spear.cooldown-combat", spearCooldownCombat);

        config.set("items.riptide-trident.disabled-in-combat", riptideTridentDisabledInCombat);
        config.set("items.riptide-trident.cooldown-normal", riptideTridentCooldownNormal);
        config.set("items.riptide-trident.cooldown-combat", riptideTridentCooldownCombat);

        config.set("items.elytra.enabled", elytraEnabled);
        config.set("items.elytra.disabled-in-combat", elytraDisabledInCombat);

        config.set("items.arrows.enabled", arrowsEnabled);

        config.set("potions.tier1-banned", familyNames(disabledTier1));
        config.set("potions.tier2-banned", familyNames(disabledTier2));

        config.set("enchant-limits", null);
        for (Map.Entry<String, Integer> entry : enchantMaxLevels.entrySet()) {
            config.set("enchant-limits." + entry.getKey(), entry.getValue());
        }
        config.set("enchant-bans", new ArrayList<>(bannedEnchants));
        config.set("shield.blocking-delay-normal", shieldBlockingDelayNormal);
        config.set("shield.blocking-delay-combat", shieldBlockingDelayCombat);
        config.set("enchanted-gapple.cooldown-normal", enchantedGappleCooldownNormal);
        config.set("enchanted-gapple.cooldown-combat", enchantedGappleCooldownCombat);
        // Drop the migrated legacy keys so they don't linger in the file.
        config.set("shield-blocking-delay", null);
        config.set("enchanted-gapple-cooldown", null);
        for (String key : DAMAGE_LIMITERS) {
            config.set("damage-limiters." + key, damageLimits.get(key));
        }

        config.set("locator-bar-enabled", locatorBarEnabled);
        config.set("locator-bar-overworld", locatorBarOverworld);
        config.set("locator-bar-nether", locatorBarNether);
        config.set("locator-bar-end", locatorBarEnd);
        config.set("one-player-sleep", onePlayerSleepEnabled);
        config.set("death-ban", deathBanEnabled);
        config.set("afk-protection-enabled", afkProtectionEnabled);
        config.set("afk-protection-seconds", afkProtectionSeconds);
        config.set("naked-protection-enabled", nakedProtectionEnabled);
        config.set("ban-bed-bombing", banBedBombing);
        config.set("ban-killing-villagers", banKillingVillagers);
        config.set("obfuscate-invisible-names", obfuscateInvisibleNames);
        config.set("obfuscate-invisible-names-format", obfuscateInvisibleNamesFormat);
        config.set("infinite-villager-restocks", infiniteVillagerRestocks);
        config.set("immortal-death-drops", immortalDeathDrops);
        config.set("string-dupers-enabled", stringDupersEnabled);
        config.set("ban-stasis", banStasis);
        config.set("villager-pickup", villagerPickup);
        config.set("villagers.enabled", villagerClaimingEnabled);
        config.set("villagers.protect-from-damage", protectClaimedVillagers);
        config.set("villagers.immune-to-kill-command", claimedVillagersImmuneToKill);
        config.set("villagers.claimed-zombies-passive", claimedZombiesPassive);
        config.set("villagers.allow-trading-others-villagers", allowTradingOthersVillagers);
        config.set("villagers.show-owner-on-interact", showOwnerOnInteract);
        config.set("villagers.max-claims-per-player", maxClaimsPerPlayer);
        config.set("villager-trade-discount.enabled", villagerTradeDiscountEnabled);
        config.set("villager-trade-discount.per-trade", villagerTradeDiscountPerTrade);
        config.set("villager-trade-discount.max", villagerTradeDiscountMax);
        config.set("ender-pearl-glow-enabled", enderPearlGlowEnabled);
        config.set("player-head-drops-enabled", playerHeadDropsEnabled);
        config.set("bypass-enabled", bypassEnabled);
        List<String> combatOnlyNames = new ArrayList<>();
        for (Material material : itemLimitCombatOnly) combatOnlyNames.add(material.name());
        config.set("item-limits-combat-only", combatOnlyNames);
        config.set("splash-strength-buff-enabled", splashStrengthBuffEnabled);
        config.set("splash-strength-duration-seconds", splashStrengthDurationSeconds);
        config.set("cobweb-decay-enabled", cobwebDecayEnabled);
        config.set("cobweb-decay-seconds", cobwebDecaySeconds);

        config.set("custom-gear.scarred-max-reduction", scarredMaxReduction);
        config.set("custom-gear.scarred-threshold", scarredThreshold);
        config.set("custom-gear.outnumbered-radius", outnumberedRadius);
        config.set("custom-gear.outnumbered-cap", outnumberedCap);
        config.set("custom-gear.outnumbered-per-player", outnumberedPerPlayer);
        config.set("custom-gear.grace-refresh-ticks", graceRefreshTicks);

        config.set("crown.enabled", crownEnabled);
        config.set("crown.glowing", crownGlowing);
        config.set("crown.yellow-tab-name", crownYellowTabName);
        config.set("crown.bonus-hearts", crownBonusHearts);
        config.set("crown.outnumbered-radius", crownOutnumberedRadius);
        config.set("crown.outnumbered-cap", crownOutnumberedCap);
        config.set("crown.outnumbered-per-player", crownOutnumberedPerPlayer);
        config.set("crown.nether-coords", crownNetherCoords);
        config.set("crown.kit-cooldown-hours", crownKitCooldownHours);
        config.set("crown.transfer-to-killer", crownTransferToKiller);
        config.set("crown.broadcast-transfer", crownBroadcastTransfer);
        config.set("crown.kit-items", saveCrownKitItems());
        config.set("custom-gear.double-jump-velocity", doubleJumpVelocity);
        config.set("custom-gear.deep-sight-radius", deepSightRadius);
        config.set("new-player.soft-death-charges", newPlayerSoftDeathCharges);
        config.set("new-player.grace-seconds", newPlayerGraceSeconds);

        config.set("economy-enabled", economyEnabled);
        config.set("economy.starting-balance", startingBalance);
        config.set("economy.currency-symbol", currencySymbol);
        config.set("economy.kill-reward.enabled", killRewardEnabled);
        config.set("economy.kill-reward.mob", mobKillReward);
        config.set("economy.kill-reward.player", playerKillReward);
        config.set("economy.tablist-enabled", tablistBalanceEnabled);

        config.set("auction-house-enabled", auctionHouseEnabled);
        config.set("auction.min-price", auctionMinPrice);
        config.set("auction.max-price", auctionMaxPrice);
        config.set("auction.max-listings-per-player", auctionMaxListingsPerPlayer);
        config.set("auction.expired-scan-interval-seconds", auctionExpiryScanSeconds);
        config.set("auction.browse-page-size", auctionPageSize);

        config.set("teams-enabled", teamsEnabled);
        config.set("teams.friendly-fire-allowed", teamFriendlyFireAllowed);
        config.set("teams.default-friendly-fire", teamDefaultFriendlyFire);
        config.set("teams.homes-enabled", teamHomesEnabled);
        config.set("teams.warps-enabled", teamWarpsEnabled);
        config.set("teams.chat-enabled", teamChatEnabled);
        config.set("teams.allies-enabled", teamAlliesEnabled);
        config.set("teams.enemies-enabled", teamEnemiesEnabled);
        config.set("teams.chest-enabled", teamChestEnabled);
        config.set("teams.bank-enabled", teamBankEnabled);
        config.set("teams.chat-prefix-enabled", teamChatPrefixEnabled);
        config.set("teams.tab-list-enabled", teamTabListEnabled);
        config.set("teams.nametags-enabled", teamNametagsEnabled);
        config.set("teams.block-teleport-in-combat", teamTeleportCombatBlocked);
        config.set("teams.announce-membership", teamAnnounceMembership);
        config.set("teams.max-size", teamMaxSize);
        config.set("teams.max-allies", teamMaxAllies);
        config.set("teams.max-enemies", teamMaxEnemies);
        config.set("teams.max-warps", teamMaxWarps);
        config.set("teams.teleport-delay-seconds", teamTeleportDelay);
        config.set("teams.teleport-cooldown-seconds", teamTeleportCooldown);
        config.set("teams.chest-rows", teamChestRows);
        config.set("teams.name-min-length", teamNameMinLength);
        config.set("teams.name-max-length", teamNameMaxLength);
        config.set("teams.prefix-max-length", teamPrefixMaxLength);
        config.set("teams.invite-expiry-seconds", teamInviteExpirySeconds);
        config.set("teams.create-cost", teamCreateCost);
        config.set("teams.bank-limit", teamBankLimit);
        config.set("teams.banned-names", teamBannedNames);

        config.set("dimensions.end-open", endOpen);
        config.set("dimensions.nether-open", netherOpen);
        config.set("recipes.easy-gaps", easyGapsEnabled);
        config.set("recipes.easy-webs", easyWebsEnabled);
        config.set("recipes.golden-head", goldenHeadEnabled);
        config.set("recipes.breeze-rods", breezeRodsEnabled);
        config.set("recipes.ghast-harness", ghastHarnessEnabled);
        config.set("recipes.amethyst-pickaxe", amethystPickaxeEnabled);
        config.set("tnt-cart-damage-enabled", tntCartDamageEnabled);
        config.set("tnt-cart-max-damage", tntCartMaxDamage);
        config.set("tnt-insta-cart-enabled", instaCartEnabled);
        config.set("tnt-xbox-enabled", xboxEnabled);

        config.set("mace.ritual-enabled", maceRitualEnabled);
        config.set("mace.ritual-duration", maceRitualDuration);
        config.set("mace.max-maces", maceMaxMaces);
        config.set("mace.cooldown-normal", maceCooldownNormal);
        config.set("mace.cooldown-combat", maceCooldownCombat);
        config.set("mace.banned", maceBanned);
        for (String name : MACE_ENCHANTMENTS) {
            config.set("mace.enchantments." + name, maceEnchantmentEnabled.getOrDefault(name, true));
        }

        for (String category : NETHERITE_CATEGORIES) {
            for (String banType : NETHERITE_BAN_TYPES) {
                config.set("netherite-bans." + category + "." + banType, isNetheriteBan(category, banType));
            }
        }
        config.set("banned-items", bannedItems);

        config.set("start.border-start", startBorderRadius);
        config.set("start.border-end", startBorderEndRadius);
        config.set("start.border-expand-seconds", startBorderExpandSeconds);
        config.set("start.countdown-enabled", startCountdownEnabled);
        config.set("start.countdown-seconds", startCountdownSeconds);
        config.set("start.steak-amount", startSteakAmount);
        config.set("start.grace-seconds", graceSeconds);
        config.set("start.gamemode-before", startGamemodeBefore.name());
        config.set("start.gamemode-after", startGamemodeAfter.name());

        config.set("item-limits", null);
        for (Map.Entry<Material, Integer> entry : itemLimits.entrySet()) {
            config.set("item-limits." + entry.getKey().name(), entry.getValue());
        }

        config.set("rituals", null);
        for (Map.Entry<Material, RitualSettings> entry : rituals.entrySet()) {
            String base = "rituals." + entry.getKey().name();
            config.set(base + ".enabled", entry.getValue().enabled);
            config.set(base + ".duration", entry.getValue().duration);
            config.set(base + ".remaining", entry.getValue().remaining);
        }

        List<String> storageBanNames = new ArrayList<>();
        for (Material material : storageBannedItems) storageBanNames.add(material.name());
        config.set("storage-banned-items", storageBanNames);

        plugin.saveConfig();
    }

    private static List<String> familyNames(Set<PotionType> families) {
        List<String> names = new ArrayList<>();
        for (PotionType type : families) names.add(type.name());
        return names;
    }

    // ── PVP ──

    public boolean isPvpEnabled() {
        return pvpEnabled;
    }

    public void setPvpEnabled(boolean pvpEnabled) {
        this.pvpEnabled = pvpEnabled;
    }

    public boolean isCrystalPvpEnabled() {
        return crystalPvpEnabled;
    }

    public void setCrystalPvpEnabled(boolean crystalPvpEnabled) {
        this.crystalPvpEnabled = crystalPvpEnabled;
    }

    // ── Combat ──

    public int getCombatDurationSeconds() {
        return combatDurationSeconds;
    }

    public void setCombatDurationSeconds(int combatDurationSeconds) {
        this.combatDurationSeconds = combatDurationSeconds;
    }

    /** Whether the combat/PvP timer system runs at all (tagging, boss bar, combat-log punishment). */
    public boolean isCombatTimersEnabled() {
        return combatTimersEnabled;
    }

    public void setCombatTimersEnabled(boolean enabled) {
        this.combatTimersEnabled = enabled;
    }

    /** Whether combat-tagged players may open storage containers. When false, restocking is blocked. */
    public boolean isRestockingEnabled() {
        return restockingEnabled;
    }

    public void setRestockingEnabled(boolean enabled) {
        this.restockingEnabled = enabled;
    }

    /** Seconds a combat-log villager stands before vanishing and voiding the punishment. */
    public int getCombatLogVillagerSeconds() {
        return combatLogVillagerSeconds;
    }

    public void setCombatLogVillagerSeconds(int seconds) {
        this.combatLogVillagerSeconds = Math.max(1, Math.min(3600, seconds));
    }

    /** The configured combat-log punishment, one of {@link #COMBAT_LOG_PUNISHMENTS}. */
    public String getCombatLogPunishment() {
        return combatLogPunishment;
    }

    public void setCombatLogPunishment(String punishment) {
        this.combatLogPunishment = normalizePunishment(punishment);
    }

    /** Advances the combat-log punishment to the next option, wrapping around. */
    public void cycleCombatLogPunishment() {
        int idx = COMBAT_LOG_PUNISHMENTS.indexOf(combatLogPunishment);
        combatLogPunishment = COMBAT_LOG_PUNISHMENTS.get((idx + 1) % COMBAT_LOG_PUNISHMENTS.size());
    }

    /** Falls back to KILL for null / unknown punishment names. */
    private static String normalizePunishment(String name) {
        if (name == null) return "KILL";
        String upper = name.trim().toUpperCase(Locale.ROOT);
        return COMBAT_LOG_PUNISHMENTS.contains(upper) ? upper : "KILL";
    }

    // ── Ender Pearl ──

    public boolean isEnderPearlDisabledInCombat() {
        return enderPearlDisabledInCombat;
    }

    public void setEnderPearlDisabledInCombat(boolean disabledInCombat) {
        this.enderPearlDisabledInCombat = disabledInCombat;
    }

    public int getEnderPearlCooldownNormal() {
        return enderPearlCooldownNormal;
    }

    public void setEnderPearlCooldownNormal(int seconds) {
        this.enderPearlCooldownNormal = Math.max(0, seconds);
    }

    public int getEnderPearlCooldownCombat() {
        return enderPearlCooldownCombat;
    }

    public void setEnderPearlCooldownCombat(int seconds) {
        this.enderPearlCooldownCombat = Math.max(0, seconds);
    }

    // ── Wind Charge ──

    public boolean isWindChargeDisabledInCombat() {
        return windChargeDisabledInCombat;
    }

    public void setWindChargeDisabledInCombat(boolean disabledInCombat) {
        this.windChargeDisabledInCombat = disabledInCombat;
    }

    public int getWindChargeCooldownNormal() {
        return windChargeCooldownNormal;
    }

    public void setWindChargeCooldownNormal(int seconds) {
        this.windChargeCooldownNormal = Math.max(0, seconds);
    }

    public int getWindChargeCooldownCombat() {
        return windChargeCooldownCombat;
    }

    public void setWindChargeCooldownCombat(int seconds) {
        this.windChargeCooldownCombat = Math.max(0, seconds);
    }

    // ── Spear ──

    public boolean isSpearDisabledInCombat() {
        return spearDisabledInCombat;
    }

    public void setSpearDisabledInCombat(boolean disabledInCombat) {
        this.spearDisabledInCombat = disabledInCombat;
    }

    public int getSpearCooldownNormal() {
        return spearCooldownNormal;
    }

    public void setSpearCooldownNormal(int seconds) {
        this.spearCooldownNormal = Math.max(0, seconds);
    }

    public int getSpearCooldownCombat() {
        return spearCooldownCombat;
    }

    public void setSpearCooldownCombat(int seconds) {
        this.spearCooldownCombat = Math.max(0, seconds);
    }

    // ── Riptide Trident ──

    public boolean isRiptideTridentDisabledInCombat() {
        return riptideTridentDisabledInCombat;
    }

    public void setRiptideTridentDisabledInCombat(boolean disabledInCombat) {
        this.riptideTridentDisabledInCombat = disabledInCombat;
    }

    public int getRiptideTridentCooldownNormal() {
        return riptideTridentCooldownNormal;
    }

    public void setRiptideTridentCooldownNormal(int seconds) {
        this.riptideTridentCooldownNormal = Math.max(0, seconds);
    }

    public int getRiptideTridentCooldownCombat() {
        return riptideTridentCooldownCombat;
    }

    public void setRiptideTridentCooldownCombat(int seconds) {
        this.riptideTridentCooldownCombat = Math.max(0, seconds);
    }

    // ── Elytra ──

    public boolean isElytraEnabled() {
        return elytraEnabled;
    }

    public void setElytraEnabled(boolean enabled) {
        this.elytraEnabled = enabled;
    }

    public boolean isElytraDisabledInCombat() {
        return elytraDisabledInCombat;
    }

    public void setElytraDisabledInCombat(boolean disabledInCombat) {
        this.elytraDisabledInCombat = disabledInCombat;
    }

    // ── Arrows ──

    public boolean isArrowsEnabled() {
        return arrowsEnabled;
    }

    public void setArrowsEnabled(boolean enabled) {
        this.arrowsEnabled = enabled;
    }

    // ── Potion bans (per-tier, keyed by base potion family) ──

    public boolean isTier1Banned(PotionType family) {
        return family != null && disabledTier1.contains(family);
    }

    public boolean isTier2Banned(PotionType family) {
        return family != null && disabledTier2.contains(family);
    }

    public void toggleTier1(PotionType family) {
        if (family == null) return;
        if (!disabledTier1.add(family)) disabledTier1.remove(family);
    }

    public void toggleTier2(PotionType family) {
        if (family == null) return;
        if (!disabledTier2.add(family)) disabledTier2.remove(family);
    }

    /** Drop action: full ban toggle - if either tier is unbanned, ban both; otherwise unban both. */
    public void toggleFullBan(PotionType family) {
        if (family == null) return;
        boolean fullyBanned = disabledTier1.contains(family) && disabledTier2.contains(family);
        if (fullyBanned) {
            disabledTier1.remove(family);
            disabledTier2.remove(family);
        } else {
            disabledTier1.add(family);
            disabledTier2.add(family);
        }
    }

    /**
     * Returns true if the given concrete potion type is banned, resolving its base family and tier.
     * Tier 1 = base + extended (LONG_) variants; Tier 2 = the strong/amplified (STRONG_) variant
     * only - banning tier 2 deliberately leaves the extended-duration potion alone.
     */
    public boolean isPotionTypeBanned(PotionType type) {
        if (type == null) return false;
        String name = type.name();
        boolean tier2 = name.startsWith("STRONG_"); // extended (LONG_) potions count as tier 1
        PotionType family = familyOf(type);
        if (family == null) return false;
        return tier2 ? isTier2Banned(family) : isTier1Banned(family);
    }

    /** Resolves a concrete potion type to its base family (strips LONG_/STRONG_). */
    public static PotionType familyOf(PotionType type) {
        if (type == null) return null;
        String name = type.name();
        if (name.startsWith("LONG_")) name = name.substring("LONG_".length());
        else if (name.startsWith("STRONG_")) name = name.substring("STRONG_".length());
        return parsePotionFamily(name);
    }

    // ── Enchant limits ──

    /** The effective max level for an enchant: the configured override, or its vanilla max. */
    public int getEnchantMax(Enchantment enchantment) {
        Integer override = enchantMaxLevels.get(enchantment.getKey().getKey().toLowerCase(Locale.ROOT));
        return override != null ? override : enchantment.getMaxLevel();
    }

    /**
     * Sets the per-enchant max level, clamped to the enchantment's vanilla maximum so a limit can
     * never be raised above what the enchant naturally supports (e.g. Fire Aspect caps at 2).
     */
    public void setEnchantMax(Enchantment enchantment, int max) {
        int vanillaMax = enchantment.getMaxLevel();
        enchantMaxLevels.put(enchantment.getKey().getKey().toLowerCase(Locale.ROOT),
                Math.max(1, Math.min(vanillaMax, max)));
    }

    public boolean isEnchantBanned(Enchantment enchantment) {
        return bannedEnchants.contains(enchantment.getKey().getKey().toLowerCase(Locale.ROOT));
    }

    public void toggleEnchantBanned(Enchantment enchantment) {
        String key = enchantment.getKey().getKey().toLowerCase(Locale.ROOT);
        if (!bannedEnchants.add(key)) bannedEnchants.remove(key);
    }

    public int getShieldBlockingDelayNormal() {
        return shieldBlockingDelayNormal;
    }

    public void setShieldBlockingDelayNormal(int ticks) {
        this.shieldBlockingDelayNormal = Math.max(0, Math.min(100, ticks));
    }

    public int getShieldBlockingDelayCombat() {
        return shieldBlockingDelayCombat;
    }

    public void setShieldBlockingDelayCombat(int ticks) {
        this.shieldBlockingDelayCombat = Math.max(0, Math.min(100, ticks));
    }

    public int getEnchantedGappleCooldownNormal() {
        return enchantedGappleCooldownNormal;
    }

    public void setEnchantedGappleCooldownNormal(int seconds) {
        this.enchantedGappleCooldownNormal = Math.max(0, Math.min(300, seconds));
    }

    public int getEnchantedGappleCooldownCombat() {
        return enchantedGappleCooldownCombat;
    }

    public void setEnchantedGappleCooldownCombat(int seconds) {
        this.enchantedGappleCooldownCombat = Math.max(0, Math.min(300, seconds));
    }

    // ── Damage limiters ──

    public double getDamageLimit(String key) {
        return damageLimits.getOrDefault(key, 100.0);
    }

    public void setDamageLimit(String key, double value) {
        if (damageLimits.containsKey(key)) {
            damageLimits.put(key, Math.max(0.0, Math.min(100.0, value)));
        }
    }

    // ── Extra rule toggles ──

    public boolean isLocatorBarEnabled() {
        return locatorBarEnabled;
    }

    /** Whether the locator bar is active in the Overworld (only while the master toggle is on). */
    public boolean isLocatorBarOverworld() {
        return locatorBarOverworld;
    }

    public void setLocatorBarOverworld(boolean enabled) {
        this.locatorBarOverworld = enabled;
    }

    /** Whether the locator bar is active in the Nether (only while the master toggle is on). */
    public boolean isLocatorBarNether() {
        return locatorBarNether;
    }

    public void setLocatorBarNether(boolean enabled) {
        this.locatorBarNether = enabled;
    }

    /** Whether the locator bar is active in the End (only while the master toggle is on). */
    public boolean isLocatorBarEnd() {
        return locatorBarEnd;
    }

    public void setLocatorBarEnd(boolean enabled) {
        this.locatorBarEnd = enabled;
    }

    public void setLocatorBarEnabled(boolean enabled) {
        this.locatorBarEnabled = enabled;
    }

    public boolean isOnePlayerSleepEnabled() {
        return onePlayerSleepEnabled;
    }

    public void setOnePlayerSleepEnabled(boolean enabled) {
        this.onePlayerSleepEnabled = enabled;
    }

    public boolean isDeathBanEnabled() {
        return deathBanEnabled;
    }

    public void setDeathBanEnabled(boolean enabled) {
        this.deathBanEnabled = enabled;
    }

    public boolean isAfkProtectionEnabled() {
        return afkProtectionEnabled;
    }

    public void setAfkProtectionEnabled(boolean enabled) {
        this.afkProtectionEnabled = enabled;
    }

    /** Seconds a player must stay still before AFK protection kicks in. */
    public int getAfkProtectionSeconds() {
        return afkProtectionSeconds;
    }

    public void setAfkProtectionSeconds(int seconds) {
        this.afkProtectionSeconds = Math.max(1, Math.min(3600, seconds));
    }

    public boolean isNakedProtectionEnabled() {
        return nakedProtectionEnabled;
    }

    public void setNakedProtectionEnabled(boolean enabled) {
        this.nakedProtectionEnabled = enabled;
    }

    public boolean isBanBedBombing() {
        return banBedBombing;
    }

    public void setBanBedBombing(boolean enabled) {
        this.banBedBombing = enabled;
    }

    public boolean isBanKillingVillagers() {
        return banKillingVillagers;
    }

    public void setBanKillingVillagers(boolean enabled) {
        this.banKillingVillagers = enabled;
    }

    public boolean isObfuscateInvisibleNames() {
        return obfuscateInvisibleNames;
    }

    public void setObfuscateInvisibleNames(boolean enabled) {
        this.obfuscateInvisibleNames = enabled;
    }

    /** The replacement format for hidden names: %name% placeholder, '&' colour codes (e.g. "&k????&r"). */
    public String getObfuscateInvisibleNamesFormat() {
        return obfuscateInvisibleNamesFormat;
    }

    public void setObfuscateInvisibleNamesFormat(String format) {
        this.obfuscateInvisibleNamesFormat = (format == null || format.isBlank()) ? "&k????&r" : format;
    }

    public boolean isInfiniteVillagerRestocks() {
        return infiniteVillagerRestocks;
    }

    public void setInfiniteVillagerRestocks(boolean enabled) {
        this.infiniteVillagerRestocks = enabled;
    }

    /** Soft-death charges a brand-new player is granted (0 = feature off). */
    public int getNewPlayerSoftDeathCharges() {
        return newPlayerSoftDeathCharges;
    }

    public void setNewPlayerSoftDeathCharges(int charges) {
        this.newPlayerSoftDeathCharges = Math.max(0, charges);
    }

    /** Seconds of PvP-off grace a brand-new player gets (0 = no grace period). */
    public int getNewPlayerGraceSeconds() {
        return newPlayerGraceSeconds;
    }

    public void setNewPlayerGraceSeconds(int seconds) {
        this.newPlayerGraceSeconds = Math.max(0, seconds);
    }

    public boolean isImmortalDeathDrops() {
        return immortalDeathDrops;
    }

    public void setImmortalDeathDrops(boolean enabled) {
        this.immortalDeathDrops = enabled;
    }

    public boolean isStringDupersEnabled() {
        return stringDupersEnabled;
    }

    public void setStringDupersEnabled(boolean enabled) {
        this.stringDupersEnabled = enabled;
    }

    public boolean isBanStasis() {
        return banStasis;
    }

    public void setBanStasis(boolean enabled) {
        this.banStasis = enabled;
    }

    public boolean isVillagerPickup() {
        return villagerPickup;
    }

    public void setVillagerPickup(boolean enabled) {
        this.villagerPickup = enabled;
    }

    // ── Villager claiming ──

    /** Whether villagers can be claimed (and claimed ones protected). */
    public boolean isVillagerClaimingEnabled() {
        return villagerClaimingEnabled;
    }

    public void setVillagerClaimingEnabled(boolean enabled) {
        this.villagerClaimingEnabled = enabled;
    }

    /** Whether a claimed villager is immune to damage. */
    public boolean isProtectClaimedVillagers() {
        return protectClaimedVillagers;
    }

    public void setProtectClaimedVillagers(boolean enabled) {
        this.protectClaimedVillagers = enabled;
    }

    /** Whether protection also blocks {@code /kill} (false keeps a stuck claim removable). */
    public boolean isClaimedVillagersImmuneToKill() {
        return claimedVillagersImmuneToKill;
    }

    public void setClaimedVillagersImmuneToKill(boolean enabled) {
        this.claimedVillagersImmuneToKill = enabled;
    }

    /** Whether a claimed zombie villager is stopped from attacking. */
    public boolean isClaimedZombiesPassive() {
        return claimedZombiesPassive;
    }

    public void setClaimedZombiesPassive(boolean enabled) {
        this.claimedZombiesPassive = enabled;
    }

    /** Whether anyone may trade with a claimed villager. Default true: claims restrict pickup, not
     *  trading. Turn off for owner/trusted-only trading. */
    public boolean isAllowTradingOthersVillagers() {
        return allowTradingOthersVillagers;
    }

    public void setAllowTradingOthersVillagers(boolean enabled) {
        this.allowTradingOthersVillagers = enabled;
    }

    /** Whether an action bar names the owner when someone interacts with a claimed villager. */
    public boolean isShowOwnerOnInteract() {
        return showOwnerOnInteract;
    }

    public void setShowOwnerOnInteract(boolean enabled) {
        this.showOwnerOnInteract = enabled;
    }

    /** Claim cap per player (0 = unlimited). Counting only sees loaded chunks. */
    public int getMaxClaimsPerPlayer() {
        return maxClaimsPerPlayer;
    }

    public void setMaxClaimsPerPlayer(int max) {
        this.maxClaimsPerPlayer = Math.max(0, max);
    }

    /** Whether a villager's prices fall the more that villager is traded with. */
    public boolean isVillagerTradeDiscountEnabled() {
        return villagerTradeDiscountEnabled;
    }

    public void setVillagerTradeDiscountEnabled(boolean enabled) {
        this.villagerTradeDiscountEnabled = enabled;
    }

    /** Items knocked off a villager's prices per completed trade. */
    public int getVillagerTradeDiscountPerTrade() {
        return villagerTradeDiscountPerTrade;
    }

    public void setVillagerTradeDiscountPerTrade(int amount) {
        this.villagerTradeDiscountPerTrade = Math.max(1, Math.min(64, amount));
    }

    /** Largest total discount a single villager can accumulate (0 = uncapped). */
    public int getVillagerTradeDiscountMax() {
        return villagerTradeDiscountMax;
    }

    public void setVillagerTradeDiscountMax(int amount) {
        this.villagerTradeDiscountMax = Math.max(0, Math.min(64, amount));
    }

    /** Whether throwing an ender pearl makes the thrower glow for 10 seconds. */
    public boolean isEnderPearlGlowEnabled() {
        return enderPearlGlowEnabled;
    }

    public void setEnderPearlGlowEnabled(boolean enabled) {
        this.enderPearlGlowEnabled = enabled;
    }

    /** Whether a player drops their own head when they die. */
    public boolean isPlayerHeadDropsEnabled() {
        return playerHeadDropsEnabled;
    }

    public void setPlayerHeadDropsEnabled(boolean enabled) {
        this.playerHeadDropsEnabled = enabled;
    }

    /**
     * Master switch for restriction bypassing. Off means nobody is excused from anything, whether
     * they are on the bypass list or hold a {@code smputils.bypass.*} permission - so a strict night
     * can be run without tearing down the roster. Defaults to on: with an empty list and no
     * permissions granted, it still excuses nobody.
     */
    public boolean isBypassEnabled() {
        return bypassEnabled;
    }

    public void setBypassEnabled(boolean enabled) {
        this.bypassEnabled = enabled;
    }

    /** Whether this item's limit is only enforced while the holder is combat-tagged. */
    public boolean isItemLimitCombatOnly(Material material) {
        return material != null && itemLimitCombatOnly.contains(material);
    }

    public void setItemLimitCombatOnly(Material material, boolean combatOnly) {
        if (material == null) return;
        if (combatOnly) itemLimitCombatOnly.add(material);
        else itemLimitCombatOnly.remove(material);
    }

    /** Whether splash Strength II potions get the configured longer duration. */
    public boolean isSplashStrengthBuffEnabled() {
        return splashStrengthBuffEnabled;
    }

    public void setSplashStrengthBuffEnabled(boolean enabled) {
        this.splashStrengthBuffEnabled = enabled;
    }

    /** Buffed splash Strength II duration in seconds, at the centre of the splash. */
    public int getSplashStrengthDurationSeconds() {
        return splashStrengthDurationSeconds;
    }

    public void setSplashStrengthDurationSeconds(int seconds) {
        this.splashStrengthDurationSeconds = Math.max(1, Math.min(3600, seconds));
    }

    /** Whether player-placed cobwebs rot away on a timer. */
    public boolean isCobwebDecayEnabled() {
        return cobwebDecayEnabled;
    }

    public void setCobwebDecayEnabled(boolean enabled) {
        this.cobwebDecayEnabled = enabled;
    }

    /** Seconds a player-placed cobweb survives before decaying. */
    public int getCobwebDecaySeconds() {
        return cobwebDecaySeconds;
    }

    public void setCobwebDecaySeconds(int seconds) {
        this.cobwebDecaySeconds = Math.max(1, Math.min(3600, seconds));
    }

    // ── Custom "Leviathan" gear tuning ──

    /** Chestplate Scarred: max damage reduction reached as durability approaches 1. */
    public double getScarredMaxReduction() {
        return scarredMaxReduction;
    }

    /**
     * Durability at or below which Scarred gives its full reduction. Above it, the reduction scales
     * linearly down to zero at full durability. Clamped to at least 1 on load; the listener clamps it
     * again against the specific item's max durability, since a threshold above that would otherwise
     * divide by zero.
     */
    public int getScarredThreshold() {
        return scarredThreshold;
    }

    /** Leggings Outnumbered: block radius within which nearby players are counted. */
    public double getOutnumberedRadius() {
        return outnumberedRadius;
    }

    /** Leggings Outnumbered: maximum number of nearby players that count toward the bonus. */
    public int getOutnumberedCap() {
        return outnumberedCap;
    }

    /** Leggings Outnumbered: melee damage bonus fraction per nearby player. */
    public double getOutnumberedPerPlayer() {
        return outnumberedPerPlayer;
    }

    /** Boots Grace of the Deep: Dolphin's Grace effect duration (ticks), refreshed by the task. */
    public int getGraceRefreshTicks() {
        return graceRefreshTicks;
    }

    // ── The Crown ───────────────────────────────────────────────

    public boolean isCrownEnabled() {
        return crownEnabled;
    }

    public boolean isCrownGlowing() {
        return crownGlowing;
    }

    public boolean isCrownYellowTabName() {
        return crownYellowTabName;
    }

    /** MAX_HEALTH bonus in half-hearts: 10.0 is the +5 hearts the Crown advertises. */
    public double getCrownBonusHearts() {
        return crownBonusHearts;
    }

    public double getCrownOutnumberedRadius() {
        return crownOutnumberedRadius;
    }

    public int getCrownOutnumberedCap() {
        return crownOutnumberedCap;
    }

    public double getCrownOutnumberedPerPlayer() {
        return crownOutnumberedPerPlayer;
    }

    public boolean isCrownNetherCoords() {
        return crownNetherCoords;
    }

    public int getCrownKitCooldownHours() {
        return crownKitCooldownHours;
    }

    public boolean isCrownTransferToKiller() {
        return crownTransferToKiller;
    }

    public boolean isCrownBroadcastTransfer() {
        return crownBroadcastTransfer;
    }

    /** The tribute kit as ready-to-clone templates, in config order. Never null. */
    public List<ItemStack> getCrownKitItems() {
        return Collections.unmodifiableList(crownKitItems);
    }

    /**
     * Parses the {@code crown.kit-items} list of {@code "MATERIAL AMOUNT"} entries.
     *
     * <p>A bad entry is skipped with a WARNING naming it rather than aborting the whole list, so one
     * typo cannot silently empty the kit. The amount is optional and defaults to 1.</p>
     */
    private void loadCrownKitItems(List<String> raw) {
        crownKitItems.clear();
        for (String entry : raw) {
            if (entry == null || entry.trim().isEmpty()) continue;
            String[] parts = entry.trim().split("\\s+");
            Material material = Material.matchMaterial(parts[0]);
            if (material == null || material.isAir() || !material.isItem()) {
                plugin.getLogger().warning("Crown kit: '" + parts[0]
                        + "' is not a valid item material - skipping that kit entry.");
                continue;
            }
            int amount = 1;
            if (parts.length > 1) {
                try {
                    amount = Integer.parseInt(parts[1]);
                } catch (NumberFormatException ex) {
                    plugin.getLogger().warning("Crown kit: '" + parts[1] + "' in entry '" + entry
                            + "' is not a number - using 1.");
                }
            }
            if (amount < 1) amount = 1;
            crownKitItems.add(new ItemStack(material, amount));
        }
    }

    /** Round-trips the kit back to its {@code "MATERIAL AMOUNT"} string form for saving. */
    private List<String> saveCrownKitItems() {
        List<String> out = new ArrayList<>();
        for (ItemStack item : crownKitItems) {
            out.add(item.getType().name() + " " + item.getAmount());
        }
        return out;
    }

    /** Leggings Double Jump: upward velocity applied by the mid-air jump. */
    public double getDoubleJumpVelocity() {
        return doubleJumpVelocity;
    }

    /** Helmet Deep Sight: radius within which other players are given Glowing (0 = off). */
    public double getDeepSightRadius() {
        return deepSightRadius;
    }

    // ── Economy ────────────────────────────────────────────────

    public boolean isEconomyEnabled() {
        return economyEnabled;
    }

    public void setEconomyEnabled(boolean enabled) {
        this.economyEnabled = enabled;
    }

    public double getStartingBalance() {
        return startingBalance;
    }

    public void setStartingBalance(double startingBalance) {
        this.startingBalance = Math.max(0.0, startingBalance);
    }

    public String getCurrencySymbol() {
        return currencySymbol;
    }

    public void setCurrencySymbol(String currencySymbol) {
        this.currencySymbol = currencySymbol;
    }

    public boolean isKillRewardEnabled() {
        return killRewardEnabled;
    }

    public void setKillRewardEnabled(boolean enabled) {
        this.killRewardEnabled = enabled;
    }

    public double getMobKillReward() {
        return mobKillReward;
    }

    public void setMobKillReward(double reward) {
        this.mobKillReward = Math.max(0.0, reward);
    }

    public double getPlayerKillReward() {
        return playerKillReward;
    }

    public void setPlayerKillReward(double reward) {
        this.playerKillReward = Math.max(0.0, reward);
    }

    public boolean isTablistBalanceEnabled() {
        return tablistBalanceEnabled;
    }

    public void setTablistBalanceEnabled(boolean enabled) {
        this.tablistBalanceEnabled = enabled;
    }

    // ── Teams ──────────────────────────────────────────────────

    public boolean isTeamsEnabled() {
        return teamsEnabled;
    }

    public void setTeamsEnabled(boolean enabled) {
        this.teamsEnabled = enabled;
    }

    public boolean isTeamFriendlyFireAllowed() {
        return teamFriendlyFireAllowed;
    }

    public void setTeamFriendlyFireAllowed(boolean enabled) {
        this.teamFriendlyFireAllowed = enabled;
    }

    public boolean isTeamDefaultFriendlyFire() {
        return teamDefaultFriendlyFire;
    }

    public void setTeamDefaultFriendlyFire(boolean enabled) {
        this.teamDefaultFriendlyFire = enabled;
    }

    public boolean isTeamHomesEnabled() {
        return teamHomesEnabled;
    }

    public void setTeamHomesEnabled(boolean enabled) {
        this.teamHomesEnabled = enabled;
    }

    public boolean isTeamWarpsEnabled() {
        return teamWarpsEnabled;
    }

    public void setTeamWarpsEnabled(boolean enabled) {
        this.teamWarpsEnabled = enabled;
    }

    public boolean isTeamChatEnabled() {
        return teamChatEnabled;
    }

    public void setTeamChatEnabled(boolean enabled) {
        this.teamChatEnabled = enabled;
    }

    public boolean isTeamAlliesEnabled() {
        return teamAlliesEnabled;
    }

    public void setTeamAlliesEnabled(boolean enabled) {
        this.teamAlliesEnabled = enabled;
    }

    public boolean isTeamEnemiesEnabled() {
        return teamEnemiesEnabled;
    }

    public void setTeamEnemiesEnabled(boolean enabled) {
        this.teamEnemiesEnabled = enabled;
    }

    public boolean isTeamChestEnabled() {
        return teamChestEnabled;
    }

    public void setTeamChestEnabled(boolean enabled) {
        this.teamChestEnabled = enabled;
    }

    public boolean isTeamBankEnabled() {
        return teamBankEnabled;
    }

    public void setTeamBankEnabled(boolean enabled) {
        this.teamBankEnabled = enabled;
    }

    public boolean isTeamTabListEnabled() {
        return teamTabListEnabled;
    }

    public void setTeamTabListEnabled(boolean enabled) {
        this.teamTabListEnabled = enabled;
    }

    /** Whether the team tag is shown above players' heads (and on their name in chat). */
    public boolean isTeamNametagsEnabled() {
        return teamNametagsEnabled;
    }

    public void setTeamNametagsEnabled(boolean enabled) {
        this.teamNametagsEnabled = enabled;
    }

    public boolean isTeamChatPrefixEnabled() {
        return teamChatPrefixEnabled;
    }

    public void setTeamChatPrefixEnabled(boolean enabled) {
        this.teamChatPrefixEnabled = enabled;
    }

    public boolean isTeamTeleportCombatBlocked() {
        return teamTeleportCombatBlocked;
    }

    public void setTeamTeleportCombatBlocked(boolean enabled) {
        this.teamTeleportCombatBlocked = enabled;
    }

    public boolean isTeamAnnounceMembership() {
        return teamAnnounceMembership;
    }

    public void setTeamAnnounceMembership(boolean enabled) {
        this.teamAnnounceMembership = enabled;
    }

    public int getTeamMaxSize() {
        return teamMaxSize;
    }

    /** Clamped to 1-100. */
    public void setTeamMaxSize(int value) {
        this.teamMaxSize = Math.clamp(value, 1, 100);
    }

    public int getTeamMaxAllies() {
        return teamMaxAllies;
    }

    /** Clamped to 0-50. */
    public void setTeamMaxAllies(int value) {
        this.teamMaxAllies = Math.clamp(value, 0, 50);
    }

    public int getTeamMaxEnemies() {
        return teamMaxEnemies;
    }

    /** Clamped to 0-50. */
    public void setTeamMaxEnemies(int value) {
        this.teamMaxEnemies = Math.clamp(value, 0, 50);
    }

    public int getTeamMaxWarps() {
        return teamMaxWarps;
    }

    /** Clamped to 0-21. */
    public void setTeamMaxWarps(int value) {
        this.teamMaxWarps = Math.clamp(value, 0, 21);
    }

    public int getTeamTeleportDelay() {
        return teamTeleportDelay;
    }

    /** Clamped to 0-60. */
    public void setTeamTeleportDelay(int value) {
        this.teamTeleportDelay = Math.clamp(value, 0, 60);
    }

    public int getTeamTeleportCooldown() {
        return teamTeleportCooldown;
    }

    /** Clamped to 0-86400. */
    public void setTeamTeleportCooldown(int value) {
        this.teamTeleportCooldown = Math.clamp(value, 0, 86400);
    }

    public int getTeamChestRows() {
        return teamChestRows;
    }

    /** Clamped to 1-6. */
    public void setTeamChestRows(int value) {
        this.teamChestRows = Math.clamp(value, 1, 6);
    }

    public int getTeamNameMinLength() {
        return teamNameMinLength;
    }

    /** Clamped to 1-24. */
    public void setTeamNameMinLength(int value) {
        this.teamNameMinLength = Math.clamp(value, 1, 24);
    }

    public int getTeamNameMaxLength() {
        return teamNameMaxLength;
    }

    /** Clamped to 1-24. */
    public void setTeamNameMaxLength(int value) {
        this.teamNameMaxLength = Math.clamp(value, 1, 24);
    }

    public int getTeamPrefixMaxLength() {
        return teamPrefixMaxLength;
    }

    /** Clamped to 1-16. */
    public void setTeamPrefixMaxLength(int value) {
        this.teamPrefixMaxLength = Math.clamp(value, 1, 16);
    }

    public int getTeamInviteExpirySeconds() {
        return teamInviteExpirySeconds;
    }

    /** Clamped to 10-3600. */
    public void setTeamInviteExpirySeconds(int value) {
        this.teamInviteExpirySeconds = Math.clamp(value, 10, 3600);
    }

    /** 0 = free. */
    public double getTeamCreateCost() {
        return teamCreateCost;
    }

    /** Clamped to 0.0-1000000000.0. */
    public void setTeamCreateCost(double value) {
        this.teamCreateCost = Math.clamp(value, 0.0, 1000000000.0);
    }

    /** 0 = unlimited. */
    public double getTeamBankLimit() {
        return teamBankLimit;
    }

    /** Clamped to 0.0-1000000000000.0. */
    public void setTeamBankLimit(double value) {
        this.teamBankLimit = Math.clamp(value, 0.0, 1000000000000.0);
    }

    /** Names and prefixes no team may use (compared case-insensitively). Edited in config.yml. */
    public List<String> getTeamBannedNames() {
        return Collections.unmodifiableList(teamBannedNames);
    }

    // ── Auction house ──────────────────────────────────────────

    public boolean isAuctionHouseEnabled() {
        return auctionHouseEnabled;
    }

    public void setAuctionHouseEnabled(boolean enabled) {
        this.auctionHouseEnabled = enabled;
    }

    public double getAuctionMinPrice() {
        return auctionMinPrice;
    }

    public double getAuctionMaxPrice() {
        return auctionMaxPrice;
    }

    public int getAuctionMaxListingsPerPlayer() {
        return auctionMaxListingsPerPlayer;
    }

    public int getAuctionExpiryScanSeconds() {
        return auctionExpiryScanSeconds;
    }

    public int getAuctionPageSize() {
        return auctionPageSize;
    }

    public boolean isEndOpen() {
        return endOpen;
    }

    public void setEndOpen(boolean open) {
        this.endOpen = open;
    }

    public boolean isNetherOpen() {
        return netherOpen;
    }

    public void setNetherOpen(boolean open) {
        this.netherOpen = open;
    }

    public boolean isEasyGapsEnabled() {
        return easyGapsEnabled;
    }

    public void setEasyGapsEnabled(boolean enabled) {
        this.easyGapsEnabled = enabled;
    }

    public boolean isEasyWebsEnabled() {
        return easyWebsEnabled;
    }

    public void setEasyWebsEnabled(boolean enabled) {
        this.easyWebsEnabled = enabled;
    }

    public boolean isGoldenHeadEnabled() {
        return goldenHeadEnabled;
    }

    /** Whether the Netherite Ghast Harness can be crafted. */
    public boolean isGhastHarnessEnabled() {
        return ghastHarnessEnabled;
    }

    public void setGhastHarnessEnabled(boolean enabled) {
        this.ghastHarnessEnabled = enabled;
    }

    /** Whether the Amethyst Pickaxe can be crafted. */
    public boolean isAmethystPickaxeEnabled() {
        return amethystPickaxeEnabled;
    }

    public void setAmethystPickaxeEnabled(boolean enabled) {
        this.amethystPickaxeEnabled = enabled;
    }

    /** Diamonds on the anti-diagonal (top-right, centre, bottom-left) craft 4 breeze rods. */
    public boolean isBreezeRodsEnabled() {
        return breezeRodsEnabled;
    }

    public void setBreezeRodsEnabled(boolean enabled) {
        this.breezeRodsEnabled = enabled;
    }

    public void setGoldenHeadEnabled(boolean enabled) {
        this.goldenHeadEnabled = enabled;
    }

    // ── TNT minecart controls ──

    public boolean isTntCartDamageEnabled() {
        return tntCartDamageEnabled;
    }

    public void setTntCartDamageEnabled(boolean enabled) {
        this.tntCartDamageEnabled = enabled;
    }

    public double getTntCartMaxDamage() {
        return tntCartMaxDamage;
    }

    public void setTntCartMaxDamage(double maxDamage) {
        this.tntCartMaxDamage = Math.max(1.0, Math.min(100.0, maxDamage));
    }

    public boolean isInstaCartEnabled() {
        return instaCartEnabled;
    }

    public void setInstaCartEnabled(boolean enabled) {
        this.instaCartEnabled = enabled;
    }

    public boolean isXboxEnabled() {
        return xboxEnabled;
    }

    public void setXboxEnabled(boolean enabled) {
        this.xboxEnabled = enabled;
    }

    // ── Netherite bans ──

    public List<String> getBannedItems() {
        return bannedItems;
    }

    public boolean isNetheriteBan(String category, String banType) {
        Map<String, Boolean> types = netheriteBans.get(category);
        return types != null && types.getOrDefault(banType, false);
    }

    /**
     * Toggles a netherite ban with mutual exclusion: enabling "ban-all" disables the other three;
     * enabling any individual ban disables "ban-all".
     */
    public void toggleNetheriteBan(String category, String banType) {
        Map<String, Boolean> types = netheriteBans.get(category);
        if (types == null) return;
        boolean newValue = !types.getOrDefault(banType, false);
        types.put(banType, newValue);
        if (newValue) {
            if (banType.equals("ban-all")) {
                types.put("ban-equipping", false);
                types.put("ban-crafting", false);
                types.put("ban-pickup", false);
            } else {
                types.put("ban-all", false);
            }
        }
    }

    // ── Mace Settings ──

    public boolean isMaceRitualEnabled() {
        return maceRitualEnabled;
    }

    public void setMaceRitualEnabled(boolean enabled) {
        this.maceRitualEnabled = enabled;
    }

    public int getMaceRitualDuration() {
        return maceRitualDuration;
    }

    /** Sets the mace ritual countdown length in seconds, clamped to 1 minute … 1 hour. */
    public void setMaceRitualDuration(int seconds) {
        this.maceRitualDuration = Math.max(60, Math.min(3600, seconds));
    }

    public int getMaceMaxMaces() {
        return maceMaxMaces;
    }

    /** Seconds before a mace can attack again out of combat (0 = no cooldown). */
    public int getMaceCooldownNormal() {
        return maceCooldownNormal;
    }

    public void setMaceCooldownNormal(int seconds) {
        this.maceCooldownNormal = Math.max(0, Math.min(3600, seconds));
    }

    /** Seconds before a mace can attack again while combat-tagged (0 = no cooldown). */
    public int getMaceCooldownCombat() {
        return maceCooldownCombat;
    }

    public void setMaceCooldownCombat(int seconds) {
        this.maceCooldownCombat = Math.max(0, Math.min(3600, seconds));
    }

    public void setMaceMaxMaces(int maxMaces) {
        this.maceMaxMaces = maxMaces;
    }

    /** Whether maces are banned outright (can't be crafted, used or picked up). */
    public boolean isMaceBanned() {
        return maceBanned;
    }

    public void setMaceBanned(boolean banned) {
        this.maceBanned = banned;
    }

    public boolean isManagedMaceEnchantment(String name) {
        return name != null && maceEnchantmentEnabled.containsKey(name.toUpperCase(Locale.ROOT));
    }

    public boolean isMaceEnchantmentEnabled(String name) {
        return name != null && maceEnchantmentEnabled.getOrDefault(name.toUpperCase(Locale.ROOT), true);
    }

    public void toggleMaceEnchantment(String name) {
        if (name == null) return;
        String key = name.toUpperCase(Locale.ROOT);
        if (maceEnchantmentEnabled.containsKey(key)) {
            maceEnchantmentEnabled.put(key, !maceEnchantmentEnabled.get(key));
        }
    }

    // ── Item limits ──

    /** A copy of every configured limit, keyed by material (0 = banned). */
    public Map<Material, Integer> getItemLimits() {
        return new LinkedHashMap<>(itemLimits);
    }

    public boolean isItemLimited(Material material) {
        return material != null && itemLimits.containsKey(material);
    }

    /** The configured limit for a material, or {@code null} when it isn't limited. */
    public Integer getItemLimit(Material material) {
        return material == null ? null : itemLimits.get(material);
    }

    /** Adds or updates a limit. A value of 0 bans the item; values are clamped to [0, 2304]. */
    public void setItemLimit(Material material, int max) {
        if (material == null || material == Material.AIR) return;
        itemLimits.put(material, Math.max(0, Math.min(2304, max)));
    }

    public void removeItemLimit(Material material) {
        itemLimits.remove(material);
        itemLimitCombatOnly.remove(material); // the per-item flag goes with the limit
    }

    // ── Custom item rituals ──

    public Map<Material, RitualSettings> getRituals() {
        return new LinkedHashMap<>(rituals);
    }

    public boolean hasRitual(Material material) {
        return material != null && rituals.containsKey(material);
    }

    public RitualSettings getRitual(Material material) {
        return material == null ? null : rituals.get(material);
    }

    public void addRitual(Material material) {
        if (material != null) rituals.putIfAbsent(material, new RitualSettings(true, 900, 0));
    }

    public void removeRitual(Material material) {
        rituals.remove(material);
    }

    public void setRitualEnabled(Material material, boolean enabled) {
        RitualSettings r = rituals.get(material);
        if (r != null) r.enabled = enabled;
    }

    public void setRitualDuration(Material material, int seconds) {
        RitualSettings r = rituals.get(material);
        if (r != null) r.duration = Math.max(60, Math.min(3600, seconds));
    }

    public void setRitualRemaining(Material material, int remaining) {
        RitualSettings r = rituals.get(material);
        if (r != null) r.remaining = Math.max(0, Math.min(9999, remaining));
    }

    /** Consumes one craft from the item's ritual quota, if any remain. */
    public void decrementRitualRemaining(Material material) {
        RitualSettings r = rituals.get(material);
        if (r != null && r.remaining > 0) r.remaining--;
    }

    // ── Storage-banned items ──

    public Set<Material> getStorageBannedItems() {
        return new LinkedHashSet<>(storageBannedItems);
    }

    public boolean isStorageBanned(Material material) {
        return material != null && storageBannedItems.contains(material);
    }

    public boolean hasStorageBans() {
        return !storageBannedItems.isEmpty();
    }

    public void addStorageBannedItem(Material material) {
        if (material != null) storageBannedItems.add(material);
    }

    public void removeStorageBannedItem(Material material) {
        storageBannedItems.remove(material);
    }

    // ── Start options ──

    /** Distance from (0,0) to the starting border edge; the Bukkit border size is twice this. */
    public int getStartBorderRadius() {
        return startBorderRadius;
    }

    public void setStartBorderRadius(int radius) {
        this.startBorderRadius = Math.max(1, radius);
    }

    /** Distance from (0,0) to the post-start border edge; the Bukkit border size is twice this. */
    public int getStartBorderEndRadius() {
        return startBorderEndRadius;
    }

    public void setStartBorderEndRadius(int radius) {
        this.startBorderEndRadius = Math.max(1, radius);
    }

    /** Seconds the border takes to grow to the post-start radius on /start (0 = instant). */
    public int getStartBorderExpandSeconds() {
        return startBorderExpandSeconds;
    }

    public void setStartBorderExpandSeconds(int seconds) {
        this.startBorderExpandSeconds = Math.max(0, Math.min(3600, seconds));
    }

    public boolean isStartCountdownEnabled() {
        return startCountdownEnabled;
    }

    public void setStartCountdownEnabled(boolean enabled) {
        this.startCountdownEnabled = enabled;
    }

    public int getStartCountdownSeconds() {
        return startCountdownSeconds;
    }

    public void setStartCountdownSeconds(int seconds) {
        this.startCountdownSeconds = Math.max(0, Math.min(60, seconds));
    }

    public int getStartSteakAmount() {
        return startSteakAmount;
    }

    public void setStartSteakAmount(int amount) {
        this.startSteakAmount = Math.max(0, Math.min(2304, amount));
    }

    public int getGraceSeconds() {
        return graceSeconds;
    }

    public void setGraceSeconds(int seconds) {
        this.graceSeconds = Math.max(0, Math.min(3600, seconds));
    }

    /** Gamemode applied to everyone when a round is prepared (before /start). */
    public GameMode getStartGamemodeBefore() {
        return startGamemodeBefore;
    }

    public void setStartGamemodeBefore(GameMode mode) {
        this.startGamemodeBefore = mode;
    }

    /** Gamemode applied to everyone when /start runs. */
    public GameMode getStartGamemodeAfter() {
        return startGamemodeAfter;
    }

    public void setStartGamemodeAfter(GameMode mode) {
        this.startGamemodeAfter = mode;
    }

    /** Parses a gamemode name from config, falling back to {@code fallback} on null/unknown values. */
    private GameMode parseGameMode(String name, GameMode fallback) {
        if (name == null) return fallback;
        try {
            return GameMode.valueOf(name.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }
}
