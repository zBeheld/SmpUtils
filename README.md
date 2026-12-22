# smp-utils

A Paper 1.21.11 SMP management plugin. Most features are toggled in-game via `/smputils`.

## Custom "Leviathan" armour set

A four-piece custom netherite armour set with per-piece abilities, handed out with
`/customgear [player]` (op or `smputils.customgear`). Each piece works independently — there is no
set bonus, and mixing pieces with normal armour is fully supported.

| Piece | Ability (player-facing) |
|---|---|
| **Leviathan Crown** (helmet) | **Second Wind** — cheats death like a Totem of Undying up to 3 times; each save drops the helmet to 50 durability, and a real totem held in hand always takes priority. Also **Deep Sight** — every player within 30 blocks is made to glow. |
| **Leviathan Heart** (chestplate) | **Scarred** — the more broken the chestplate is, the more incoming damage it absorbs (0% at full durability, up to 20% at 1). |
| **Leviathan Greaves** (leggings) | **Outnumbered** — your melee hits deal more damage the more players stand near you (up to +20% when surrounded by 4 or more), and **Double Jump** — press jump again in mid-air for a second boost. |
| **Leviathan Treads** (boots) | **Grace of the Deep** — permanent Dolphin's Grace that is temporarily suspended whenever you are combat-tagged, and returns when combat ends, plus **no fall damage**. |

### Design notes

- **Anticheat:** every ability is damage-math or a vanilla potion effect — *except the leggings'
  Double Jump*, which applies an upward velocity and is therefore the one mechanic in this set that
  touches the Y axis. Themis' `vertical_movement` check (HighJump/Glide/Step) ships with
  `block: true`, so it may score or rubber-band double-jumping players. It is implemented the
  standard server-side way (arm the flight flag, intercept `PlayerToggleFlightEvent`, convert to
  velocity) and never teleports, but **test it with Themis notifications on** before rolling it out.
  If it flags, tune that one check's threshold — do not hand out `themis.bypass`/`themis.silent`,
  which disable every check (reach, killaura, timer) and would turn the armour into a cheat vector.
- **Deep Sight is a real Glowing effect**, so revealed players glow for *everyone*, not only the
  helmet wearer — it lights them up for their enemies too. It is applied with a short duration and
  refreshed while in range, and is never explicitly removed, so it can't strip a Glowing somebody
  got from another source (and won't shorten a longer one, e.g. the ender-pearl glow).
- **Fall damage:** the boots cancel fall damage outright. The leggings also grant a one-landing fall
  immunity after each Double Jump, so the jump can never kill you when the boots aren't worn.
- **Scarred vs durability:** the chestplate ships **without** Unbreaking/Mending on purpose — Scarred
  scales with durability lost, so the piece is meant to wear down. Repairing it weakens the ability.
- **Grace of the Deep** is delivered as a normal vanilla `DOLPHINS_GRACE` potion effect (short
  duration, refreshed every 20 ticks), which both anticheats simulate as a legitimate speed source.
  We only ever remove a Dolphin's Grace that *we* applied (tracked per-player), so an effect earned
  from a real dolphin is never stripped.
- **Combat state** comes from this plugin's own `CombatManager` (`isInCombat`). If it is ever
  unavailable the boots **fail soft** — everyone is treated as out of combat, so Grace stays on.

### Feedback

Every passive has a tell (all actionbar messages are rate-limited): Scarred shows its current
reduction as the chestplate crosses durability quarters; Outnumbered shows `Outnumbered ×N` when the
stack changes; Grace of the Deep sends a chat message when it is suspended by combat and when it
returns; Second Wind announces the save and remaining charges.

### Configuration (`config.yml → custom-gear`, reloadable)

```yaml
custom-gear:
  scarred-max-reduction: 0.20   # max chestplate damage reduction (at 1 durability)
  outnumbered-radius: 10.0      # blocks; non-spectator players in the same world count
  outnumbered-cap: 4            # most players counted
  outnumbered-per-player: 0.05  # +5% melee damage each
  grace-refresh-ticks: 200      # Dolphin's Grace duration, refreshed each reconcile tick
  double-jump-velocity: 0.9     # upward velocity of the leggings' mid-air jump (vanilla ~0.42)
  deep-sight-radius: 30.0       # helmet: radius in which nearby players are made to glow (0 = off)
```

### Landmine: base materials vs the ban/limit systems

The set uses vanilla netherite armour materials, which **do** appear in this plugin's own
`banned-items` list (under the `armor` netherite category) and could be targeted by the
`item-limits` system (a limit of `0` cancels pickup and auto-drops excess). **The custom set is
exempt from all of them** via its PDC marker — `BanNetheriteListener`, `EnchantCapListener`, and
`ItemLimitListener` each skip items marked as custom gear, so a netherite ban, an enchant cap, or a
`0` item-limit on netherite armour will never block, strip, or drop a Leviathan piece. If you add a
*new* enforcement path for these materials, exempt `CustomGear.isProtected(...)` there too — that
covers both the Leviathan set and The Crown, which is also a netherite helmet.

## Developer API — temporary PvP exemptions

Other plugins can temporarily exempt players from PvP through `me.Beheld.smpUtils.api.PvpService`.
This is additive: it does not touch the global `pvp-enabled` toggle or the new-player grace system.

### Getting the service

Register nothing and depend on no classes — pull it off Bukkit's services manager, guarded so your
plugin still loads when SmpUtils is absent:

```java
PvpService pvp = null;
RegisteredServiceProvider<PvpService> rsp =
        Bukkit.getServicesManager().getRegistration(PvpService.class);
if (rsp != null) {
    pvp = rsp.getProvider();
}
```

Add SmpUtils to your `plugin.yml` as `softdepend: [SmpUtils]` so it enables first. If you would rather
have a hard dependency, `((SmpUtils) plugin).getPvpService()` returns the same instance.

### Methods

| Method | Effect |
|---|---|
| `exempt(UUID player, String reason)` | Adds one reason. Repeating the same reason is a no-op. |
| `unexempt(UUID player, String reason)` | Removes one reason. |
| `clearReason(String reason)` | Removes that reason from **every** player — use when your feature shuts down. |
| `isExempt(UUID player)` | True while at least one reason is in force. |
| `reasonsFor(UUID player)` | Immutable snapshot of the player's current reasons. |
| `exemptPlayers()` | Snapshot of every currently exempt player. |

### Reasons stack

A player stays exempt until **every** reason is removed, so two plugins exempting the same player can
never clobber one another. Namespace your reason (`"yourplugin:what"`) so it is distinguishable:

```java
// Duel plugin: protect both players during the countdown.
pvp.exempt(a.getUniqueId(), "duels:countdown");
pvp.exempt(b.getUniqueId(), "duels:countdown");

Bukkit.getScheduler().runTaskLater(this, () -> {
    pvp.unexempt(a.getUniqueId(), "duels:countdown");
    pvp.unexempt(b.getUniqueId(), "duels:countdown");
}, 100L); // 5 seconds

// On your own onDisable, drop every exemption you own in one call:
pvp.clearReason("duels:countdown");
```

Exemptions are **in-memory only**. They are dropped when the player disconnects and when SmpUtils
disables — re-apply them on join if your feature needs to survive a reconnect.

### What gets blocked

A listener at `EventPriority.LOW` cancels `EntityDamageByEntityEvent` whenever the attacker or the
victim is exempt. The real attacker is resolved through **projectiles** (arrows, tridents, snowballs),
**TNT**, **end crystals** and **area-effect clouds** (lingering potions), so an exemption cannot be
bypassed with a bow or a crystal. Combat tagging is suppressed on both sides too, so hitting an exempt
player never puts anyone in combat.

Only player-versus-player damage is cancelled. An exemption is not invulnerability — exempt players
still take mob, environmental, fall and self-inflicted damage.

> End crystals are attributed to whoever placed them, tracked from `EntityPlaceEvent`. A crystal that
> already existed when the plugin loaded — including the natural ones on the End pillars — has no known
> placer and counts as environmental damage.

### Admin command

`/smputils pvpexempt <add|remove|list> <player> [reason]` — permission `smputils.pvpexempt`
(default op), usable from the console. Reasons set this way are prefixed `admin:`, so
`remove` with no reason clears **all** of a player's reasons (including plugin-owned ones) while
`remove <reason>` lifts only that one.

## Restriction bypass

Certain players can be excused from the plugin's restrictions — cooldowns, item limits, netherite
bans and the rest. There are two ways in, so this works with or without a permissions plugin.

**The bypass list** (no permissions plugin needed). Players on it bypass *everything*:

```
/bypass add <player>       put a player on the list
/bypass remove <player>    take them off
/bypass list               who is listed
/bypass check [player]     what a player bypasses, and whether it came from the list or a permission
/bypass groups             the groups and their permission nodes
```

Or click **Bypass Players** in `/smputils` — one head per listed player, click a head to remove, plus
an Add button. Managing the list needs `smputils.bypass.manage` (default op). The roster persists in
`bypass.yml` and is written on every change.

**Permissions**, for a narrower bypass. `smputils.bypass` grants everything; the individual nodes
grant one group each:

| Group | Permission | Covers |
|---|---|---|
| Cooldowns | `smputils.bypass.cooldowns` | Ender pearl, wind charge, spear, trident, gapple & mace cooldowns, and the shield blocking delay |
| Item Limits | `smputils.bypass.itemlimits` | Per-item carry caps, including combat-only ones |
| Netherite Bans | `smputils.bypass.netherite` | Crafting, equipping, picking up and holding banned netherite |
| Item Restrictions | `smputils.bypass.restrictions` | Banned potions, arrows, elytra, maces, and items disabled in combat |
| Enchant Caps | `smputils.bypass.enchantcap` | Enchantment level caps and banned enchantments |
| Storage Bans | `smputils.bypass.storage` | Putting banned items into containers, item frames and shelves |
| Combat Restocking | `smputils.bypass.restock` | Opening containers while combat-tagged |
| Dimension Locks | `smputils.bypass.dimensions` | Travelling to a disabled Nether or End |
| Misc Rules | `smputils.bypass.miscrules` | Bed bombing and killing villagers |
| Death Ban | `smputils.bypass.deathban` | Being banned from the server on death |

**Nothing is tied to OP.** Every bypass permission defaults to `false`, so an op still plays by the
server's rules until they are listed or granted a node deliberately. `bypass-enabled: true` in
`config.yml` (or the toggle in the Bypass Players menu) is the master switch — turning it off excuses
nobody while keeping the roster intact.

### What is deliberately *not* bypassable

- **Damage limiters** — the only "limit" whose removal would hurt the player, since bypassing a cap
  on damage taken means taking more of it. Folding that into a blanket bypass would surprise.
- **Crystal PvP and TNT minecarts** — arena-wide combat rules. Excusing one player would change how
  everyone else's hits land.
- **The mace cap and the mace ritual** — both guard a server-wide count of how many maces exist. A
  listed player bypasses the mace *ban*, but cannot inflate that count.
- **Hopper transfers into containers with storage bans** — a hopper has no owner to check, so banned
  items still cannot be piped in automatically.
- **AFK and naked protection** — protections for the player, not restrictions on them.

### Notes

- A listed player's banned netherite survives the once-a-second confiscation sweep, and their
  over-cap enchantments survive the enchant-cap sweep — the bypass is checked inside both.
- Cooldown bypassing works by never applying the cooldown in the first place, and by ignoring one
  that is already ticking. The shield blocking delay falls back to the vanilla 5 ticks rather than
  zero, so the bypass lifts the plugin's rule without granting faster-than-vanilla blocking.
- The GUI lists only the explicit roster. Permission-based bypasses are granted in your permissions
  plugin and cannot be clicked away here, so they are left out of the menu — `/bypass check <player>`
  reports both sources.

## The Crown

A single unique netherite helmet — same armour value and slot as any other, with the holder's
abilities layered on top. Spawn it with `/crown give [player]` (op or `smputils.crown.give`).

It is called **The Crown**, not anything longer, because the Leviathan set's helmet is already named
"Leviathan Crown". It carries its own PDC marker (`crown`), *not* the set's `custom_gear` byte, so no
Leviathan handler mistakes it for the set helmet and fires Second Wind or Deep Sight from it.

### While worn

| Ability | Effect |
|---|---|
| Glowing | A real glow, visible to everyone. The Crown is meant to mark you. |
| Yellow tab name | Your name shows gold/yellow in the tab list. |
| +5 hearts | A `MAX_HEALTH` attribute modifier of +10.0. |
| Outnumbered | +7% melee damage per nearby player, capped at 6 (+42% max). |
| Nether sight | `/crown coords` — every player in the Nether, with coordinates and distance. |
| Tribute | `/crown kit` — a configurable kit, once every 24 hours. |
| Unbreakable | It never wears out. |
| Rule Veto | Lore only. The holder may veto or decree one server rule; contact the owner. No code. |

`/crown coords` and `/crown kit` both check that the Crown is worn **at the moment the command
runs**, read live from the helmet slot rather than from cached state.

### Transfer to the killer

On death the Crown is pulled from the drops and placed in the killer's inventory, or dropped at the
**killer's** feet if it is full — not back at the corpse, which would leave it in the middle of a
fight the killer just won. The change of hands is broadcast server-wide.

A death with **no killer** — fall damage, void, lava, fire tick, starvation, `/kill` — leaves the
Crown in the drops untouched, so it falls normally at the death location. Suicide, where the killer
is the victim, is treated the same way. The one thing this never does is make the Crown vanish.

Under `keepInventory` the drop list is empty, so the Crown is taken from the victim's inventory
instead; otherwise the whole mechanic would silently stop working on servers with that gamerule on.

### Unbreakable, and only one

The Crown is **unbreakable** — it never wears out, so it changes hands by being taken rather than by
breaking mid-reign.

**Only one may exist**, enforced at the point of creation: `/crown give` refuses while a Crown is
already recorded as existing (a `crown-exists` flag in `crown.yml`). Uniqueness is deliberately *not*
enforced by hunting down and deleting duplicates — that could destroy the real Crown on a false
positive, and a scan can only see online players so it could never tell "no Crown exists" from "the
holder is offline".

If the Crown is genuinely destroyed (lava, void, a creative-mode mishap), override with:

```
/crown give <player> force
```

That logs a WARNING, since if the old Crown does still exist there are now two. `/crown give` also
still reports when more than one Crown is visible among online players, because a duplicate can
arrive by routes the guard cannot see — a creative-mode copy, an inventory editor. That report
deletes nothing.

### Notes

- The health modifier is **transient** (`addTransientModifier`), so it cannot survive a relog even if
  every removal path failed — a leaked `MAX_HEALTH` modifier is persistent player data and is very
  hard to trace. It is re-applied on join, and an enable-time sweep strips the key from everyone
  online to clear anything a previous build left behind.
- The glow is re-asserted every second rather than set once, because the Leviathan helmet's Deep
  Sight drives the same entity flag via a Glowing potion effect and the server clears that flag when
  the effect expires.
- The Crown is exempt from the netherite bans, enchant caps and item limits via
  `CustomGear.isProtected`. Without it, the once-a-second netherite confiscation sweep would strip it
  out of the holder's inventory wherever netherite armour is banned.
- `crown.yml` holds both the `crown-exists` uniqueness flag and the kit cooldowns, keyed by **player UUID** — so a restart does not reset them
  and passing the Crown around does not hand each holder a fresh claim.

## Altars and recipes

`/alter create` turns the block you are looking at into an altar that forges the item in your hand.
Players right-click it to see what they have and what is missing, then start the ritual. Ops manage
each altar in **`/smputils` -> Misc -> Altars**: ingredients, ritual time, whether it can be reused,
**Stay Nearby** (off unless you set a radius), and removal. With Stay Nearby on, the player who
started the ritual has to stay within that many blocks: if they leave, log out or die for more than
5 seconds, the ritual is cancelled and they get the ingredients back.

- A ritual in progress survives a restart: it pauses while the server is down.
- Cancelling a ritual (`/alter clearall`) gives the ingredients back.
- The forged item can only be picked up by whoever started the ritual, and never despawns.

**`/recipes`** lists the special items below, everything made in the custom recipe builder, and every
altar recipe. Click one to see its layout.

| Item | Recipe | Effect |
|---|---|---|
| Netherite Ghast Harness | Any harness with 4 netherite ingots around it | Happy ghast flies about 2.25x as fast and has 60 health instead of 20 |
| Amethyst Pickaxe | Amethyst block, diamond block, amethyst block over 2 blaze rods | Mines 3x3; sneak for a single block |

Turn either recipe off in **Misc -> Recipes**. `/customgear <player> harness` or `pickaxe` gives one.

## Testing combat

`/combat` (`smputils.combat`, op by default) puts you in combat as if you had been hit, for the normal
timer. `/combat 60` sets the seconds and `/combat off` ends it. Logging out while tagged is punished
as usual.

## Teams

Players open everything from **`/team`**: create a team, invite, manage members, home, warps, shared
chest, bank, allies and enemies, colour and prefix. Every action also has a subcommand (`/team help`).
`/tc` and `/ac` send one message to team or ally chat, or toggle it when used without a message.

Ops configure it in **`/smputils` -> Teams**. For numbers, left-click raises, right-click lowers, shift
multiplies by 5, and the drop key (Q) lets you type an exact value. **Manage Teams** gives a single
team its own size limit or disbands it. `/teamadmin` does the same from the console.

| Permission | Default | Allows |
|---|---|---|
| `smputils.teams` | everyone | `/team`, `/tc`, `/ac` |
| `smputils.teams.admin` | op | `/teamadmin` |
| `smputils.teams.nocooldown` | nobody | No cooldown on team homes and warps |

- The tab list shows each player's team tag (the team's prefix, or its name if it has none) in the team's colour, and updates within a second of a rename, prefix or colour change (**Team Name in Tab List** turns it off).
- The same tag shows above players' heads, and their name there takes the team colour (**Team Tag on Nametags** turns it off). A player another plugin has put in its own scoreboard team keeps that plugin's nametag.
- An alliance only takes effect once **both** teams have added each other.
- Lowering the maximum size never removes members; the team just can't grow until it is below it.
- Disbanding gives the chest's items to whoever disbanded the team and the bank to its owner.
- `/team` replaces the vanilla scoreboard command, which stays available as `/minecraft:team`.
- Data lives in `teams.yml`. Do not run another plugin that also registers `/team` alongside this.
