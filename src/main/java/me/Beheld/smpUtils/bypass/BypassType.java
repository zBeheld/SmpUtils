package me.Beheld.smpUtils.bypass;

/**
 * The restriction groups a player can be excused from.
 *
 * <p>Players on the bypass list get <b>all</b> of these. The individual nodes exist so a permissions
 * plugin can hand out a narrower bypass (just cooldowns for a content creator, say) without putting
 * anyone on the full list.</p>
 *
 * <p>Deliberately absent: damage limiters, crystal PvP, TNT minecarts, AFK and naked protection. Those
 * are arena-wide combat rules rather than personal restrictions, and excusing one player from them
 * would change how everyone else's hits land - or, in the damage limiter's case, make the "bypass"
 * mean <em>taking more</em> damage than everybody else.</p>
 */
public enum BypassType {

    COOLDOWNS("cooldowns", "Cooldowns",
            "Ender pearl, wind charge, spear, trident, gapple & mace cooldowns, and the shield delay"),

    ITEM_LIMITS("itemlimits", "Item Limits",
            "Per-item carry caps, including the combat-only ones"),

    NETHERITE("netherite", "Netherite Bans",
            "Crafting, equipping, picking up and holding banned netherite"),

    RESTRICTIONS("restrictions", "Item Restrictions",
            "Banned potions, arrows, elytra, maces and items disabled in combat"),

    ENCHANT_CAP("enchantcap", "Enchant Caps",
            "Enchantment level caps and banned enchantments"),

    STORAGE("storage", "Storage Bans",
            "Putting banned items into containers, item frames and shelves"),

    RESTOCK("restock", "Combat Restocking",
            "Opening containers while combat-tagged"),

    DIMENSIONS("dimensions", "Dimension Locks",
            "Travelling to a disabled Nether or End"),

    MISC_RULES("miscrules", "Misc Rules",
            "Bed bombing and killing villagers"),

    DEATH_BAN("deathban", "Death Ban",
            "Being banned from the server on death");

    private final String node;
    private final String label;
    private final String description;

    BypassType(String node, String label, String description) {
        this.node = node;
        this.label = label;
        this.description = description;
    }

    /** The config / permission suffix, e.g. {@code "cooldowns"}. */
    public String node() {
        return node;
    }

    /** Human-readable name for GUI and command output. */
    public String label() {
        return label;
    }

    public String description() {
        return description;
    }

    /** The granular permission node, e.g. {@code smputils.bypass.cooldowns}. */
    public String permission() {
        return "smputils.bypass." + node;
    }
}
