package me.Beheld.smpUtils;

import me.Beheld.smpUtils.altar.AltarManager;
import me.Beheld.smpUtils.altar.AltarListener;
import me.Beheld.smpUtils.altar.AlterCommand;
import me.Beheld.smpUtils.altar.AltarMenu;
import me.Beheld.smpUtils.altar.RecipeBookCommand;
import me.Beheld.smpUtils.altar.RecipeGuiListener;
import me.Beheld.smpUtils.auction.AuctionCommand;
import me.Beheld.smpUtils.auction.AuctionService;
import me.Beheld.smpUtils.auction.AuctionStore;
import me.Beheld.smpUtils.auction.gui.AuctionGuiManager;
import me.Beheld.smpUtils.auction.gui.AuctionListener;
import me.Beheld.smpUtils.economy.EconomyCommand;
import me.Beheld.smpUtils.economy.EconomyManager;
import me.Beheld.smpUtils.economy.KillRewardListener;
import me.Beheld.smpUtils.economy.TabListManager;
import me.Beheld.smpUtils.customgear.AmethystPickaxeListener;
import me.Beheld.smpUtils.customgear.CustomGearCommand;
import me.Beheld.smpUtils.customgear.CustomGearListener;
import me.Beheld.smpUtils.economy.VaultEconomyProvider;
import me.Beheld.smpUtils.listeners.AfkListener;
import me.Beheld.smpUtils.listeners.BanNetheriteListener;
import me.Beheld.smpUtils.api.PvpService;
import me.Beheld.smpUtils.bypass.BypassCommand;
import me.Beheld.smpUtils.bypass.BypassManager;
import me.Beheld.smpUtils.crown.CrownCommand;
import me.Beheld.smpUtils.crown.CrownStore;
import me.Beheld.smpUtils.crown.CrownListener;
import me.Beheld.smpUtils.listeners.CombatListener;
import me.Beheld.smpUtils.listeners.CombatLogListener;
import me.Beheld.smpUtils.listeners.PvpExemptionListener;
import me.Beheld.smpUtils.listeners.CombatLogNpcListener;
import me.Beheld.smpUtils.listeners.CobwebDecayListener;
import me.Beheld.smpUtils.listeners.CombatRestockListener;
import me.Beheld.smpUtils.listeners.CrystalPvpListener;
import me.Beheld.smpUtils.listeners.DamageLimiterListener;
import me.Beheld.smpUtils.listeners.DeathBanListener;
import me.Beheld.smpUtils.listeners.DimensionControlListener;
import me.Beheld.smpUtils.listeners.EnderPearlGlowListener;
import me.Beheld.smpUtils.listeners.EnchantCapListener;
import me.Beheld.smpUtils.listeners.GoldenHeadListener;
import me.Beheld.smpUtils.listeners.ItemLimitListener;
import me.Beheld.smpUtils.listeners.ItemRestrictionListener;
import me.Beheld.smpUtils.listeners.LocatorBarListener;
import me.Beheld.smpUtils.listeners.MaceListener;
import me.Beheld.smpUtils.listeners.MiscRulesListener;
import me.Beheld.smpUtils.listeners.NewPlayerListener;
import me.Beheld.smpUtils.listeners.PlayerHeadDropListener;
import me.Beheld.smpUtils.listeners.SplashStrengthListener;
import me.Beheld.smpUtils.listeners.NakedProtectionListener;
import me.Beheld.smpUtils.listeners.ImmortalDropsListener;
import me.Beheld.smpUtils.listeners.RitualCraftListener;
import me.Beheld.smpUtils.listeners.RitualTableProtectionListener;
import me.Beheld.smpUtils.listeners.StorageBanListener;
import me.Beheld.smpUtils.listeners.StringDuperListener;
import me.Beheld.smpUtils.listeners.TntMinecartListener;
import me.Beheld.smpUtils.listeners.VillagerDiscountListener;
import me.Beheld.smpUtils.villagers.VillagerClaimListener;
import me.Beheld.smpUtils.villagers.VillagerClaimManager;
import me.Beheld.smpUtils.villagers.VillagerCommand;
import me.Beheld.smpUtils.listeners.VillagerPickupListener;
import me.Beheld.smpUtils.listeners.VillagerRestockListener;
import me.Beheld.smpUtils.team.TabNames;
import me.Beheld.smpUtils.team.TeamChests;
import me.Beheld.smpUtils.team.TeamCommand;
import me.Beheld.smpUtils.team.TeamListener;
import me.Beheld.smpUtils.team.TeamMenus;
import me.Beheld.smpUtils.team.TeamService;
import me.Beheld.smpUtils.team.TeamStore;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import java.util.List;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class SmpUtils extends JavaPlugin {

    private ConfigManager configManager;
    private PvpService pvpService;
    private BypassManager bypassManager;
    private CrownListener crownListener;
    private CrownStore crownStore;
    private PvpExemptionListener pvpExemptionListener;
    private CombatManager combatManager;
    private MaceManager maceManager;
    private RitualManager ritualManager;
    private StasisManager stasisManager;
    private GuiManager guiManager;
    private AltarManager altarManager;
    private StartManager startManager;
    private NewPlayerManager newPlayerManager;
    private CustomRecipeManager customRecipeManager;
    private VillagerClaimManager villagerClaimManager;
    private CombatLogNpcManager combatLogNpcManager;
    private CustomGearListener customGearListener;
    private ItemLimitListener itemLimitListener;
    private EconomyManager economyManager;
    private TabListManager tabListManager;
    private AuctionStore auctionStore;
    private AuctionService auctionService;
    private TeamService teamService;
    private TabNames tabNames;

    @Override
    public void onEnable() {
        // Initialize config
        configManager = new ConfigManager(this);

        // Who is excused from the plugin's restrictions (bypass.yml + smputils.bypass.* perms).
        // Built here because almost every restriction listener below needs it.
        bypassManager = new BypassManager(this, configManager);

        // Public PvP-exemption API: other plugins get it from the services manager, and the
        // enforcement listener cancels PvP damage for anyone currently exempt.
        pvpService = new PvpService(this);
        getServer().getServicesManager().register(PvpService.class, pvpService, this,
                org.bukkit.plugin.ServicePriority.Normal);
        pvpExemptionListener = new PvpExemptionListener(pvpService);
        getServer().getPluginManager().registerEvents(pvpExemptionListener, this);

        // Initialize combat manager
        combatManager = new CombatManager(this, configManager, pvpService);
        combatManager.setBypassManager(bypassManager);

        // Initialize mace manager (mace_data.yml + equip tracking)
        maceManager = new MaceManager(this, configManager);

        // Initialize ritual manager (runs custom item rituals)
        ritualManager = new RitualManager(this);

        // Initialize stasis manager (culls long-lived ender pearls when ban-stasis is on)
        stasisManager = new StasisManager(this, configManager);

        // Initialize altar manager (altars.yml + ritual/display logic) and its recipe editor GUI
        altarManager = new AltarManager(this);
        RecipeGuiListener recipeGui = new RecipeGuiListener(altarManager);
        altarManager.enable();

        // Initialize start manager (Start Options: world border, countdown, steak, grace period)
        startManager = new StartManager(this, configManager);

        // Initialize new-player manager (starter kit, soft-death charges, per-player grace period)
        newPlayerManager = new NewPlayerManager(this, configManager);

        // Player-authored shaped recipes (custom_recipes.yml)
        customRecipeManager = new CustomRecipeManager(this);

        // Initialize GUI manager
        guiManager = new GuiManager(this, configManager, combatManager, maceManager, altarManager, recipeGui, startManager, newPlayerManager, customRecipeManager, bypassManager);

        // Register listeners
        getServer().getPluginManager().registerEvents(new CombatListener(combatManager, configManager), this);
        combatLogNpcManager = new CombatLogNpcManager(this, configManager);
        combatLogNpcManager.start();
        getServer().getPluginManager().registerEvents(
                new CombatLogListener(combatManager, configManager, combatLogNpcManager), this);
        getServer().getPluginManager().registerEvents(
                new CombatLogNpcListener(this, combatLogNpcManager), this);
        // Drop any tagged villager our records can no longer explain (e.g. a hard crash).
        getServer().getScheduler().runTask(this, combatLogNpcManager::purgeOrphans);
        getServer().getPluginManager().registerEvents(new CombatRestockListener(configManager, combatManager, bypassManager), this);
        getServer().getPluginManager().registerEvents(new ItemRestrictionListener(configManager, combatManager, bypassManager), this);
        itemLimitListener = new ItemLimitListener(this, configManager, combatManager, bypassManager);
        getServer().getPluginManager().registerEvents(itemLimitListener, this);
        getServer().getPluginManager().registerEvents(new MaceListener(configManager, maceManager, bypassManager), this);
        getServer().getPluginManager().registerEvents(new CrystalPvpListener(configManager), this);
        getServer().getPluginManager().registerEvents(new EnchantCapListener(this, configManager, bypassManager), this);
        getServer().getPluginManager().registerEvents(new BanNetheriteListener(this, configManager, bypassManager), this);
        getServer().getPluginManager().registerEvents(new DeathBanListener(this, configManager, bypassManager), this);
        getServer().getPluginManager().registerEvents(new GoldenHeadListener(this), this);
        getServer().getPluginManager().registerEvents(guiManager, this);
        getServer().getPluginManager().registerEvents(startManager, this);
        getServer().getPluginManager().registerEvents(new NewPlayerListener(newPlayerManager), this);
        customGearListener = new CustomGearListener(this, combatManager, configManager);
        getServer().getPluginManager().registerEvents(customGearListener, this);
        customGearListener.start();

        // Altar listeners + recipe editor + command
        AltarMenu altarMenu = new AltarMenu(altarManager);
        getServer().getPluginManager().registerEvents(altarMenu, this);
        getServer().getPluginManager().registerEvents(new AltarListener(altarManager, altarMenu), this);
        getServer().getPluginManager().registerEvents(recipeGui, this);
        AlterCommand alterCommand = new AlterCommand(altarManager, recipeGui);
        if (getCommand("alter") != null) {
            getCommand("alter").setExecutor(alterCommand);
            getCommand("alter").setTabCompleter(alterCommand);
        }

        // Read-only recipe book, usable by everyone (not op-gated).
        RecipeBookCommand recipeBook = new RecipeBookCommand(this, configManager, altarManager, customRecipeManager);
        getServer().getPluginManager().registerEvents(recipeBook, this);
        getServer().getPluginManager().registerEvents(new AmethystPickaxeListener(this), this);
        if (getCommand("altarrecipes") != null) {
            getCommand("altarrecipes").setExecutor(recipeBook);
        }

        // Registered unconditionally; each checks its config flag live so the GUI toggle
        // takes effect immediately without a restart.
        getServer().getPluginManager().registerEvents(new AfkListener(configManager), this);
        getServer().getPluginManager().registerEvents(new NakedProtectionListener(configManager), this);
        getServer().getPluginManager().registerEvents(new DimensionControlListener(configManager, bypassManager), this);
        getServer().getPluginManager().registerEvents(new TntMinecartListener(configManager), this);
        getServer().getPluginManager().registerEvents(new MiscRulesListener(configManager, bypassManager), this);
        getServer().getPluginManager().registerEvents(new EnderPearlGlowListener(configManager), this);
        getServer().getPluginManager().registerEvents(new PlayerHeadDropListener(configManager), this);
        getServer().getPluginManager().registerEvents(new SplashStrengthListener(this, configManager), this);
        getServer().getPluginManager().registerEvents(new CobwebDecayListener(this, configManager), this);
        getServer().getPluginManager().registerEvents(new DamageLimiterListener(configManager), this);
        getServer().getPluginManager().registerEvents(new VillagerRestockListener(configManager), this);
        // If infinite restocks is already on, clear any demand-based price inflation on villagers
        // that load in - one tick later so worlds/entities are ready.
        if (configManager.isInfiniteVillagerRestocks()) {
            getServer().getScheduler().runTask(this, VillagerRestockListener::normalizeLoadedVillagers);
        }
        getServer().getPluginManager().registerEvents(new VillagerPickupListener(this, configManager), this);
        getServer().getPluginManager().registerEvents(new VillagerDiscountListener(this, configManager), this);

        // Villager claiming. Registered at LOW inside the listener so it resolves the shared
        // shift-right-click gesture before villager pickup (NORMAL) cancels the event.
        villagerClaimManager = new VillagerClaimManager(this);
        getServer().getPluginManager().registerEvents(
                new VillagerClaimListener(this, configManager, villagerClaimManager), this);
        VillagerCommand villagerCommand = new VillagerCommand(configManager, villagerClaimManager);
        for (String name : new String[]{"villager", "villagertrust"}) {
            if (getCommand(name) != null) {
                getCommand(name).setExecutor(villagerCommand);
                getCommand(name).setTabCompleter(villagerCommand);
            }
        }
        getServer().getPluginManager().registerEvents(new ImmortalDropsListener(configManager), this);

        // String dupers are gated at startup so toggling the option requires a restart.
        if (configManager.isStringDupersEnabled()) {
            getServer().getPluginManager().registerEvents(new StringDuperListener(), this);
        }
        getServer().getPluginManager().registerEvents(new RitualCraftListener(configManager, ritualManager), this);
        getServer().getPluginManager().registerEvents(new RitualTableProtectionListener(maceManager, ritualManager), this);
        getServer().getPluginManager().registerEvents(new StorageBanListener(configManager, bypassManager), this);

        // ── Economy (SmpUtils provides its own money, backed by economy.yml) ──
        economyManager = new EconomyManager(this, configManager);

        // Expose our economy to other plugins through Vault, if Vault is installed. The guard avoids
        // a NoClassDefFoundError from loading the adapter when Vault's classes are absent.
        if (getServer().getPluginManager().getPlugin("Vault") != null) {
            try {
                getServer().getServicesManager().register(net.milkbowl.vault.economy.Economy.class,
                        new VaultEconomyProvider(economyManager), this,
                        org.bukkit.plugin.ServicePriority.Normal);
                getLogger().info("Registered SmpUtils economy with Vault.");
            } catch (Throwable t) {
                getLogger().warning("Could not register economy with Vault: " + t.getMessage());
            }
        } else {
            getLogger().info("Vault not found. The economy will work internally but won't be shared with other plugins.");
        }

        tabListManager = new TabListManager(this, configManager, economyManager);
        getServer().getPluginManager().registerEvents(tabListManager, this);
        tabListManager.start();
        getServer().getPluginManager().registerEvents(new KillRewardListener(configManager, economyManager), this);

        EconomyCommand economyCommand = new EconomyCommand(configManager, economyManager);
        for (String name : new String[]{"balance", "pay", "eco"}) {
            if (getCommand(name) != null) {
                getCommand(name).setExecutor(economyCommand);
                getCommand(name).setTabCompleter(economyCommand);
            }
        }

        // Custom gear command (/customgear)
        if (getCommand("customgear") != null) {
            CustomGearCommand customGearCommand = new CustomGearCommand(this);
            getCommand("customgear").setExecutor(customGearCommand);
            getCommand("customgear").setTabCompleter(customGearCommand);
        }

        // ── Auction house ──
        auctionStore = new AuctionStore(this);
        auctionService = new AuctionService(this, configManager, economyManager, auctionStore);
        auctionService.start();
        AuctionGuiManager auctionGuiManager = new AuctionGuiManager(this, configManager, economyManager, auctionService);
        getServer().getPluginManager().registerEvents(new AuctionListener(this, auctionGuiManager), this);
        AuctionCommand auctionCommand = new AuctionCommand(configManager, auctionService, auctionGuiManager);
        if (getCommand("ah") != null) {
            getCommand("ah").setExecutor(auctionCommand);
            getCommand("ah").setTabCompleter(auctionCommand);
        }

        // ── Teams ──
        TeamStore teamStore = new TeamStore(this);
        TeamChests teamChests = new TeamChests(this, configManager, teamStore);
        teamService = new TeamService(this, configManager, teamStore, teamChests, economyManager,
                combatManager, bypassManager);
        // Read-only team lookups for other plugins (Eventador's Control Points), through the
        // services manager like PvpService, so they need no compile-time dependency on us.
        getServer().getServicesManager().register(me.Beheld.smpUtils.api.TeamsApi.class,
                new me.Beheld.smpUtils.api.TeamsApi(configManager, teamService), this,
                org.bukkit.plugin.ServicePriority.Normal);
        guiManager.setTeamService(teamService);
        tabNames = new TabNames(this, configManager, teamService);
        getServer().getPluginManager().registerEvents(tabNames, this);
        tabNames.start();
        TeamMenus teamMenus = new TeamMenus(this, configManager, teamService);
        getServer().getPluginManager().registerEvents(teamMenus, this);
        getServer().getPluginManager().registerEvents(
                new TeamListener(this, configManager, teamService, teamChests), this);
        TeamCommand teamCommand = new TeamCommand(configManager, teamService, teamMenus);
        for (String name : new String[]{"team", "teamchat", "allychat", "teamadmin"}) {
            if (getCommand(name) != null) {
                getCommand(name).setExecutor(teamCommand);
                getCommand(name).setTabCompleter(teamCommand);
            }
        }

        // Register optional custom recipes based on config, then the player-authored ones
        RecipeManager.apply(this, configManager);
        customRecipeManager.apply();

        // The locator bar is dimension-aware, so it is re-applied on join, world change and respawn.
        getServer().getPluginManager().registerEvents(new LocatorBarListener(this, configManager), this);

        getServer().getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onJoin(PlayerJoinEvent event) {
                combatManager.applyShieldDelay(event.getPlayer());
                // Keep the bypass list's stored display name current across name changes.
                bypassManager.refreshName(event.getPlayer());
            }
        }, this);

        // ── The Crown (single unique netherite helmet) ──
        crownStore = new CrownStore(this);
        crownListener = new CrownListener(this, configManager, tabNames);
        getServer().getPluginManager().registerEvents(crownListener, this);
        crownListener.start();
        CrownCommand crownCommand = new CrownCommand(this, configManager, crownListener, crownStore);
        if (getCommand("crown") != null) {
            getCommand("crown").setExecutor(crownCommand);
            getCommand("crown").setTabCompleter(crownCommand);
        }

        BypassCommand bypassCommand = new BypassCommand(configManager, bypassManager);
        if (getCommand("combat") != null) {
            CombatCommand combatCommand = new CombatCommand(combatManager, configManager);
            getCommand("combat").setExecutor(combatCommand);
            getCommand("combat").setTabCompleter(combatCommand);
        }

        if (getCommand("bypass") != null) {
            getCommand("bypass").setExecutor(bypassCommand);
            getCommand("bypass").setTabCompleter(bypassCommand);
        }

        getLogger().info("SMP Utils enabled! Use /smputils to open the management GUI.");
    }

    @Override
    public void onDisable() {
        // Cleanup combat manager (remove boss bars, cancel tasks)
        if (combatManager != null) {
            combatManager.cleanup();
        }

        // Cleanup mace manager (cancel scan task)
        if (maceManager != null) {
            maceManager.cleanup();
        }

        // Cleanup ritual manager (cancel any running custom ritual)
        if (ritualManager != null) {
            ritualManager.cleanup();
        }

        // Cleanup stasis manager (cancel the pearl-cull task)
        if (stasisManager != null) {
            stasisManager.cleanup();
        }

        // Cleanup altars (cancel rituals, stop displays, persist)
        if (altarManager != null) {
            altarManager.disable();
        }

        // Cleanup start manager (cancel countdown / grace timers)
        if (startManager != null) {
            startManager.cleanup();
        }

        // Flush villager trust relationships (also saved on every change)
        if (villagerClaimManager != null) {
            villagerClaimManager.saveTrust();
        }

        // Stop the villager expiry sweep and flush pending state so a restart keeps punishments
        if (combatLogNpcManager != null) {
            combatLogNpcManager.cleanup();
        }

        // Cleanup new-player manager (cancel grace sweep, flush newplayers.yml)
        if (newPlayerManager != null) {
            newPlayerManager.cleanup();
        }

        // Cleanup custom gear (cancel effect task, revert any paved lava)
        if (customGearListener != null) {
            customGearListener.cleanup();
        }

        // Stop the item-limit periodic excess sweep
        if (itemLimitListener != null) {
            itemLimitListener.stopPeriodicCheck();
        }

        // Stop auction expiry task and flush listings to disk
        if (auctionService != null) {
            auctionService.stop();
        }
        if (auctionStore != null) {
            auctionStore.saveNow();
        }

        // Close open team chests and flush teams.yml
        if (teamService != null) {
            teamService.shutdown();
        }

        // Clear the tab-list footer and flush balances to disk
        if (tabListManager != null) {
            tabListManager.stop();
        }
        if (economyManager != null) {
            economyManager.saveNow();
        }

        // Clear the Crown's glow, tab name and health modifier, then flush the kit cooldowns
        // (also written on every claim).
        if (crownListener != null) {
            crownListener.cleanup();
        }
        if (tabNames != null) {
            tabNames.stop();
        }
        if (crownStore != null) {
            crownStore.save();
        }

        // Flush the bypass roster (also written on every change)
        if (bypassManager != null) {
            bypassManager.save();
        }

        // PvP exemptions are deliberately in-memory only - they do not survive a reload.
        if (pvpService != null) {
            pvpService.clearAll();
        }
        if (pvpExemptionListener != null) {
            pvpExemptionListener.cleanup();
        }

        getLogger().info("SMP Utils disabled!");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase();

        if (name.equals("removegrace")) {
            return handleRemoveGrace(sender, args);
        }

        // Handled before the player/OP gate below so it works from the console too.
        if (name.equals("smputils") && args.length > 0 && args[0].equalsIgnoreCase("pvpexempt")) {
            return handlePvpExempt(sender, args);
        }

        if (!name.equals("smputils") && !name.equals("start")) {
            return false;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("This command can only be used by players.", NamedTextColor.RED));
            return true;
        }

        if (!player.isOp()) {
            player.sendMessage(Component.text("You don't have permission to use this command.", NamedTextColor.RED));
            return true;
        }

        if (name.equals("start")) {
            startManager.start(player);
        } else {
            guiManager.openMainGui(player);
        }
        return true;
    }

    /** Handles {@code /removegrace <player>}: strips a player's new-player grace protection (and their
     *  remaining soft-death charges). OP players and the console may run it. */
    private boolean handleRemoveGrace(CommandSender sender, String[] args) {
        // ConsoleCommandSender.isOp() is always true, so this covers both console and OP players.
        if (!sender.isOp()) {
            sender.sendMessage(Component.text("You don't have permission to use this command.", NamedTextColor.RED));
            return true;
        }
        if (args.length != 1) {
            sender.sendMessage(Component.text("Usage: /removegrace <player>", NamedTextColor.RED));
            return true;
        }

        Player target = getServer().getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage(Component.text("Player '" + args[0] + "' is not online.", NamedTextColor.RED));
            return true;
        }

        if (newPlayerManager.removeGrace(target)) {
            sender.sendMessage(Component.text("Removed grace protection from ", NamedTextColor.GREEN)
                    .append(Component.text(target.getName(), NamedTextColor.YELLOW))
                    .append(Component.text(".", NamedTextColor.GREEN)));
        } else {
            sender.sendMessage(Component.text(target.getName() + " has no active grace protection.", NamedTextColor.YELLOW));
        }
        return true;
    }


    /**
     * {@code /smputils pvpexempt <add|remove|list> <player> [reason]} - the admin face of
     * {@link PvpService}. Exemptions stack by reason, so {@code remove} without a reason clears every
     * reason on that player (including ones set by other plugins), while {@code remove} with one takes
     * off just that reason.
     */
    private boolean handlePvpExempt(CommandSender sender, String[] args) {
        if (!sender.hasPermission("smputils.pvpexempt")) {
            sender.sendMessage(Component.text("You don't have permission to use this command.", NamedTextColor.RED));
            return true;
        }
        if (args.length < 3) {
            sender.sendMessage(Component.text("Usage: /smputils pvpexempt <add|remove|list> <player> [reason]",
                    NamedTextColor.RED));
            return true;
        }

        String action = args[1].toLowerCase();
        Player target = getServer().getPlayerExact(args[2]);
        if (target == null) {
            sender.sendMessage(Component.text("Player '" + args[2] + "' is not online.", NamedTextColor.RED));
            return true;
        }
        UUID uuid = target.getUniqueId();
        // Reasons from the command are namespaced so they are obviously distinguishable from a
        // plugin's own, and so an admin can lift an admin exemption without touching plugin ones.
        String reason = args.length > 3 ? "admin:" + String.join(" ", Arrays.copyOfRange(args, 3, args.length))
                : "admin:manual";

        switch (action) {
            case "add" -> {
                pvpService.exempt(uuid, reason);
                sender.sendMessage(Component.text(target.getName() + " is now exempt from PvP (", NamedTextColor.GREEN)
                        .append(Component.text(reason, NamedTextColor.YELLOW))
                        .append(Component.text(").", NamedTextColor.GREEN)));
            }
            case "remove" -> {
                if (args.length > 3) {
                    if (!pvpService.reasonsFor(uuid).contains(reason)) {
                        sender.sendMessage(Component.text(target.getName() + " has no exemption reason '"
                                + reason + "'.", NamedTextColor.YELLOW));
                        return true;
                    }
                    pvpService.unexempt(uuid, reason);
                } else {
                    if (!pvpService.isExempt(uuid)) {
                        sender.sendMessage(Component.text(target.getName() + " is not exempt from PvP.",
                                NamedTextColor.YELLOW));
                        return true;
                    }
                    pvpService.clear(uuid);
                }
                sender.sendMessage(Component.text(pvpService.isExempt(uuid)
                        ? target.getName() + " is still exempt for other reasons: "
                                + String.join(", ", pvpService.reasonsFor(uuid))
                        : target.getName() + " is no longer exempt from PvP.", NamedTextColor.GREEN));
            }
            case "list" -> {
                java.util.Set<String> reasons = pvpService.reasonsFor(uuid);
                if (reasons.isEmpty()) {
                    sender.sendMessage(Component.text(target.getName() + " is not exempt from PvP.",
                            NamedTextColor.YELLOW));
                } else {
                    sender.sendMessage(Component.text(target.getName() + " is exempt from PvP for "
                            + reasons.size() + " reason(s):", NamedTextColor.GREEN));
                    for (String r : reasons) {
                        sender.sendMessage(Component.text("  • " + r, NamedTextColor.GRAY));
                    }
                }
            }
            default -> sender.sendMessage(Component.text("Unknown action '" + args[1]
                    + "'. Use add, remove or list.", NamedTextColor.RED));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("smputils")) {
            return completePvpExempt(sender, args);
        }
        if (!command.getName().equalsIgnoreCase("removegrace") || !sender.isOp() || args.length != 1) {
            return Collections.emptyList();
        }
        // Suggest only players who currently have active grace protection to strip.
        String prefix = args[0].toLowerCase();
        List<String> matches = new ArrayList<>();
        for (Player online : getServer().getOnlinePlayers()) {
            if (newPlayerManager.isInGrace(online) && online.getName().toLowerCase().startsWith(prefix)) {
                matches.add(online.getName());
            }
        }
        return matches;
    }

    private List<String> completePvpExempt(CommandSender sender, String[] args) {
        if (!sender.hasPermission("smputils.pvpexempt")) return Collections.emptyList();
        if (args.length == 1) {
            return "pvpexempt".startsWith(args[0].toLowerCase())
                    ? List.of("pvpexempt") : Collections.emptyList();
        }
        if (!args[0].equalsIgnoreCase("pvpexempt")) return Collections.emptyList();

        List<String> matches = new ArrayList<>();
        if (args.length == 2) {
            for (String action : List.of("add", "remove", "list")) {
                if (action.startsWith(args[1].toLowerCase())) matches.add(action);
            }
        } else if (args.length == 3) {
            String prefix = args[2].toLowerCase();
            for (Player online : getServer().getOnlinePlayers()) {
                if (online.getName().toLowerCase().startsWith(prefix)) matches.add(online.getName());
            }
        } else if (args.length == 4 && args[1].equalsIgnoreCase("remove")) {
            // Only "remove" benefits from suggestions here: offer the reasons actually in force,
            // minus the "admin:" prefix the command adds back on.
            Player target = getServer().getPlayerExact(args[2]);
            if (target != null) {
                for (String reason : pvpService.reasonsFor(target.getUniqueId())) {
                    if (reason.startsWith("admin:")) matches.add(reason.substring("admin:".length()));
                }
            }
        }
        return matches;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public CombatManager getCombatManager() {
        return combatManager;
    }

    /**
     * The public PvP-exemption API. Other plugins should prefer the services manager
     * ({@code Bukkit.getServicesManager().getRegistration(PvpService.class)}) so they do not need a
     * hard dependency on SmpUtils.
     */
    public PvpService getPvpService() {
        return pvpService;
    }

    public BypassManager getBypassManager() {
        return bypassManager;
    }

    public CrownListener getCrownListener() {
        return crownListener;
    }
}
