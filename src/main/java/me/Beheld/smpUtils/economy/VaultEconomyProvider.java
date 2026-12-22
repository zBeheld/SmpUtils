package me.Beheld.smpUtils.economy;

import net.milkbowl.vault.economy.AbstractEconomy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Adapter that exposes {@link EconomyManager} as a Vault {@code Economy} service so other plugins on
 * the server can read and modify SmpUtils balances through the standard Vault API.
 *
 * <p>This is registered with the Bukkit services manager only when Vault is present (see
 * {@code SmpUtils.onEnable}). Internally SmpUtils never goes through Vault - the auction house and
 * tab list call {@link EconomyManager} directly - so the plugin's own money works even if Vault is
 * absent. This class merely publishes it outward.</p>
 *
 * <p>{@link AbstractEconomy} routes the legacy name-based methods to the {@link OfflinePlayer}
 * overloads; we additionally resolve any name-keyed call to a UUID so balances stay UUID-keyed.</p>
 */
public final class VaultEconomyProvider extends AbstractEconomy {

    private final EconomyManager economy;

    public VaultEconomyProvider(EconomyManager economy) {
        this.economy = economy;
    }

    private static UUID resolve(String playerName) {
        return Bukkit.getOfflinePlayer(playerName).getUniqueId();
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public String getName() {
        return "SmpUtils";
    }

    @Override
    public boolean hasBankSupport() {
        return false;
    }

    @Override
    public int fractionalDigits() {
        return 2;
    }

    @Override
    public String format(double amount) {
        return economy.format(amount);
    }

    @Override
    public String currencyNamePlural() {
        return "coins";
    }

    @Override
    public String currencyNameSingular() {
        return "coin";
    }

    // ── Account queries ────────────────────────────────────────

    @Override
    public boolean hasAccount(String playerName) {
        return true;
    }

    @Override
    public boolean hasAccount(String playerName, String worldName) {
        return true;
    }

    @Override
    public boolean hasAccount(OfflinePlayer player) {
        return true;
    }

    @Override
    public boolean hasAccount(OfflinePlayer player, String worldName) {
        return true;
    }

    @Override
    public double getBalance(String playerName) {
        return economy.getBalance(resolve(playerName));
    }

    @Override
    public double getBalance(String playerName, String world) {
        return getBalance(playerName);
    }

    @Override
    public boolean has(String playerName, String worldName, double amount) {
        return has(playerName, amount);
    }

    @Override
    public EconomyResponse withdrawPlayer(String playerName, String worldName, double amount) {
        return withdrawPlayer(playerName, amount);
    }

    @Override
    public EconomyResponse depositPlayer(String playerName, String worldName, double amount) {
        return depositPlayer(playerName, amount);
    }

    @Override
    public double getBalance(OfflinePlayer player) {
        return economy.getBalance(player.getUniqueId());
    }

    @Override
    public boolean has(String playerName, double amount) {
        return economy.has(resolve(playerName), amount);
    }

    @Override
    public boolean has(OfflinePlayer player, double amount) {
        return economy.has(player.getUniqueId(), amount);
    }

    // ── Transactions ───────────────────────────────────────────

    @Override
    public EconomyResponse withdrawPlayer(String playerName, double amount) {
        return withdraw(resolve(playerName), amount);
    }

    @Override
    public EconomyResponse withdrawPlayer(OfflinePlayer player, double amount) {
        return withdraw(player.getUniqueId(), amount);
    }

    @Override
    public EconomyResponse depositPlayer(String playerName, double amount) {
        return deposit(resolve(playerName), amount);
    }

    @Override
    public EconomyResponse depositPlayer(OfflinePlayer player, double amount) {
        return deposit(player.getUniqueId(), amount);
    }

    private EconomyResponse withdraw(UUID playerId, double amount) {
        if (amount < 0) {
            return new EconomyResponse(0, economy.getBalance(playerId),
                    EconomyResponse.ResponseType.FAILURE, "Cannot withdraw a negative amount.");
        }
        if (!economy.withdraw(playerId, amount)) {
            return new EconomyResponse(0, economy.getBalance(playerId),
                    EconomyResponse.ResponseType.FAILURE, "Insufficient funds.");
        }
        return new EconomyResponse(amount, economy.getBalance(playerId),
                EconomyResponse.ResponseType.SUCCESS, null);
    }

    private EconomyResponse deposit(UUID playerId, double amount) {
        if (amount < 0) {
            return new EconomyResponse(0, economy.getBalance(playerId),
                    EconomyResponse.ResponseType.FAILURE, "Cannot deposit a negative amount.");
        }
        double balance = economy.deposit(playerId, amount);
        return new EconomyResponse(amount, balance, EconomyResponse.ResponseType.SUCCESS, null);
    }

    @Override
    public boolean createPlayerAccount(String playerName) {
        economy.ensureAccount(resolve(playerName));
        return true;
    }

    @Override
    public boolean createPlayerAccount(String playerName, String worldName) {
        return createPlayerAccount(playerName);
    }

    @Override
    public boolean createPlayerAccount(OfflinePlayer player) {
        economy.ensureAccount(player.getUniqueId());
        return true;
    }

    @Override
    public boolean createPlayerAccount(OfflinePlayer player, String worldName) {
        return createPlayerAccount(player);
    }

    // ── Banks (unsupported) ────────────────────────────────────

    @Override
    public EconomyResponse createBank(String name, String player) {
        return notImplemented();
    }

    @Override
    public EconomyResponse deleteBank(String name) {
        return notImplemented();
    }

    @Override
    public EconomyResponse bankBalance(String name) {
        return notImplemented();
    }

    @Override
    public EconomyResponse bankHas(String name, double amount) {
        return notImplemented();
    }

    @Override
    public EconomyResponse bankWithdraw(String name, double amount) {
        return notImplemented();
    }

    @Override
    public EconomyResponse bankDeposit(String name, double amount) {
        return notImplemented();
    }

    @Override
    public EconomyResponse isBankOwner(String name, String playerName) {
        return notImplemented();
    }

    @Override
    public EconomyResponse isBankMember(String name, String playerName) {
        return notImplemented();
    }

    @Override
    public List<String> getBanks() {
        return Collections.emptyList();
    }

    private EconomyResponse notImplemented() {
        return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED, "Banks are not supported.");
    }
}
