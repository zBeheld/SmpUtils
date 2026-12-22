\# smp-utils — Claude Code Context



\## Project Overview

A Paper SMP server management plugin with a GUI-based op control panel.

Handles combat rules, item restrictions, world rules, and SMP-specific features.



\## Build Target

\- \*\*Platform:\*\* Paper 1.21.11

\- \*\*Java:\*\* 21

\- \*\*API version:\*\* 1.21 (plugin.yml)

\- \*\*Build tool:\*\* Maven (pom.xml)

\- \*\*Vault:\*\* `net.milkbowl.vault:VaultAPI` (provided scope) for the economy service interface only — SmpUtils registers its own `Economy` implementation; never shade Vault



\## Package Structure

```

me.Beheld.smpUtils/

├── SmpUtils.java              — main plugin class, onEnable registration

├── ConfigManager.java         — all config keys, getters, setters, load/save

├── GuiManager.java            — all GUI logic, submenus, click handling

├── CombatManager.java         — combat tag, shield delay tracking
├── CombatCommand.java         — /combat, tags yourself for testing

├── MaceManager.java           — mace damage tracking

├── MaceManager.java           — mace damage tracking

├── StartManager.java          — world border / grace period start system

├── WorldRules.java            — gamerule application (locator bar, sleep)

├── RecipeManager.java         — custom recipe registration

├── GoldenHead.java            — golden head item definition

├── crown/                     — The Crown: Crown, CrownListener, CrownKitStore (crown.yml), CrownCommand
├── bypass/                    — restriction bypass: BypassManager (bypass.yml), BypassType, BypassCommand
├── api/                       — public API: PvpService (PvP exemptions)
├── altar/                     — altar crafting system (AltarManager, AltarDisplayController, AltarMenu, etc.) and RecipeBookCommand (/recipes)

├── economy/                    — money system: EconomyManager (economy.yml), VaultEconomyProvider, TabListManager, KillRewardListener, EconomyCommand

├── team/                       — teams: Team, TeamStore (teams.yml), TeamService (all rules), TeamChests, TeamMenus (/team GUI), TabNames (the only place that sets tab-list names, Crown included; also drives Nametags), Nametags (team tag above heads via main-scoreboard teams named smputils_t<id>; never touches other plugins' scoreboard teams), TeamListener, TeamCommand

├── auction/                    — auction house: AuctionService, AuctionStore (auctions.yml), models, gui/ menus, AuctionCommand

└── listeners/

&#x20;   ├── AfkListener.java

&#x20;   ├── BanNetheriteListener.java

&#x20;   ├── CombatListener.java

&#x20;   ├── CombatLogListener.java

&#x20;   ├── CrystalPvpListener.java

&#x20;   ├── DamageLimiterListener.java

&#x20;   ├── DeathBanListener.java

&#x20;   ├── DimensionControlListener.java

&#x20;   ├── EnchantCapListener.java

&#x20;   ├── GoldenHeadListener.java

&#x20;   ├── ItemLimitListener.java

&#x20;   ├── ItemRestrictionListener.java

&#x20;   ├── MaceListener.java

&#x20;   ├── MiscRulesListener.java

&#x20;   ├── NakedProtectionListener.java

&#x20;   └── TntMinecartListener.java

```



\## Core Architecture Rules



\### Config

\- All config state lives in `ConfigManager` — never read config keys directly elsewhere

\- Every feature has a boolean toggle + any associated values as typed fields

\- Load in `loadConfig()`, save in `saveConfig()`, getter+setter for every field

\- Config keys use kebab-case: `"feature-name-enabled"`



\### GUI

\- All GUI logic lives in `GuiManager`

\- Main GUI slot constants are `private static final int SLOT\_\*`

\- Every button uses `createItem()` + `statusLine()` + `clickToToggle()` helper methods

\- Submenus are identified by inventory title string in the click handler

\- Slot clicks toggle config → save → send feedback message → refresh GUI item

\- Features that require restart to take/leave effect get a grey italic lore note



\### Listener Registration

\- All listeners registered in `SmpUtils.onEnable()`

\- Listeners that manage multiple independent toggles (e.g. TntMinecartListener)

&#x20; are registered unconditionally — each handler checks its own config value internally

\- Listeners for single-toggle features are registered conditionally if the feature

&#x20; is off by default and expensive to run always



\## Text / Component API

\- \*\*ALWAYS use Adventure API\*\* — never `ChatColor`, never `sendMessage(String)`

\- Use `Component.text("...", NamedTextColor.X)` for simple messages

\- Use `NamedTextColor` constants for colours, not hex unless intentional

\- Death message obfuscation: walk the component tree recursively —

&#x20; DO NOT use `TextReplacementConfig.matchLiteral()` for player names in death

&#x20; messages because they live inside `TranslatableComponent` arguments,

&#x20; not traversable text content



\## Known Paper 1.21.x API Behaviours \& Bugs



\### Locator Bar

\- `GameRule.getByName("locatorBar")` returns null — the constant does not exist

&#x20; in the Bukkit GameRule API yet

\- `dispatchCommand("gamerule locatorBar ...")` also fails on 1.21.11

\- \*\*Correct approach:\*\* set `Attribute.WAYPOINT\_RECEIVE\_RANGE` and

&#x20; `Attribute.WAYPOINT\_TRANSMIT\_RANGE` to `0.0` (disabled) or `60000000.0` (enabled)

&#x20; on each online player, and apply on `PlayerJoinEvent`



\### VehicleDamageEvent + Projectiles

\- `VehicleDamageEvent.getAttacker()` does not reliably return the projectile

&#x20; entity when an arrow hits a minecart on Paper 1.21.3+

\- \*\*Correct approach:\*\* use `ProjectileHitEvent` with `getHitEntity()` to detect

&#x20; projectile-minecart collisions instead



\### TNT Minecart Bow/Crossbow Detection

\- Source tracking flow: `EntityShootBowEvent` → store in `projectileProfiles` map

&#x20; → `ProjectileHitEvent.getHitEntity()` instanceof `ExplosiveMinecart` → read source

&#x20; → apply fuse logic

\- `setFuseTicks(0)` in `ProjectileHitEvent` is the correct insta-cart trigger

\- DO NOT call `explode()` directly — it bypasses the fuse system



\### JOML (Vector3f / Quaternionf)

\- Paper bundles its own copy of JOML internally

\- JOML must be declared as `compileOnly` (Gradle) or `<scope>provided</scope>` (Maven)

\- Never shade JOML into the output jar — causes `SynchedEntityDataValue`

&#x20; classloader cast crash at `ClientboundSetEntityDataPacket`



\## Feature Reference



| Feature | Listener | Config key prefix |

|---|---|---|

| Enchant cap | EnchantCapListener | `enchant-cap-\*` |

| Ban netherite | BanNetheriteListener | `netherite-bans.\*` |

| Item restrictions | ItemRestrictionListener | `\*-banned` / `ban-\*` |

| TNT minecarts | TntMinecartListener | `tnt-\*` |

| Crystal PvP | CrystalPvpListener | `crystal-pvp-\*` |

| Mace | MaceListener | `mace-\*` |

| Combat log | CombatLogListener | `combat-log-\*` |

| AFK protection | AfkListener | `afk-protection-enabled` |

| Naked protection | NakedProtectionListener | `naked-protection-enabled` |

| Locator bar | WorldRules + SmpUtils onJoin | `locator-bar-enabled` |

| Bed bombing | MiscRulesListener | `ban-bed-bombing` |

| Villager protection | MiscRulesListener | `ban-killing-villagers` |

| Name obfuscation | MiscRulesListener | `obfuscate-invisible-names` |

| Death ban | DeathBanListener | `death-ban-\*` |

| Dimension control | DimensionControlListener | `dimension-\*` |

| Damage limiter | DamageLimiterListener | `damage-limit-\*` |

| Item limits | ItemLimitListener | stored in `item\_limits.yml` |

| Altar system | altar/\* | managed by AltarManager |

| Economy / money | economy/\* | `economy-\*`, stored in `economy.yml` |

| Auction house | auction/\* | `auction-house-enabled`, `auction.\*`, stored in `auctions.yml` |
| Teams | team/\* | `teams-enabled`, `teams.\*`, stored in `teams.yml` |
| The Crown | crown/\* | `crown.\*`, cooldowns in `crown.yml` |
| Restriction bypass | bypass/\* | `bypass-enabled`, roster in `bypass.yml`, `smputils.bypass.\*` perms |
| PvP exemption API | api/PvpService | in-memory only, no config |

