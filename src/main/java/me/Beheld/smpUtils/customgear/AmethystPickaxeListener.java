package me.Beheld.smpUtils.customgear;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.TileState;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.RayTraceResult;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The Amethyst Pickaxe's 3x3 mining. The surrounding blocks are broken as the player, so protection
 * plugins, enchantments and durability all apply to each of them.
 */
public final class AmethystPickaxeListener implements Listener {

    /** Hardest block taken along with a softer one, so mining netherrack never eats obsidian. */
    private static final float MAX_EXTRA_HARDNESS = 5.0f;

    private final Plugin plugin;
    /** Players whose extra blocks are being broken right now: those must not spread further. */
    private final Set<UUID> spreading = new HashSet<>();

    public AmethystPickaxeListener(Plugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (player.isSneaking() || spreading.contains(player.getUniqueId())) return;
        Block origin = event.getBlock();
        if (!Tag.MINEABLE_PICKAXE.isTagged(origin.getType()) || !canMine(player)) return;

        RayTraceResult hit = player.rayTraceBlocks(8.0, FluidCollisionMode.NEVER);
        BlockFace face = hit != null && origin.equals(hit.getHitBlock()) ? hit.getHitBlockFace() : null;
        if (face == null) return;

        float limit = Math.max(MAX_EXTRA_HARDNESS, origin.getType().getHardness());
        spreading.add(player.getUniqueId());
        try {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (a == 0 && b == 0) continue;
                    // The two directions across the face that was hit
                    Block block = face.getModX() != 0 ? origin.getRelative(0, a, b)
                            : face.getModY() != 0 ? origin.getRelative(a, 0, b)
                            : origin.getRelative(a, b, 0);
                    if (!canMine(player)) return;
                    if (isExtra(block, limit)) player.breakBlock(block);
                }
            }
        } finally {
            spreading.remove(player.getUniqueId());
        }
    }

    private static boolean isExtra(Block block, float limit) {
        Material type = block.getType();
        float hardness = type.getHardness();
        return Tag.MINEABLE_PICKAXE.isTagged(type) && hardness >= 0 && hardness <= limit
                && !(block.getState(false) instanceof TileState); // furnaces, spawners, hoppers...
    }

    /** Holding the pickaxe with enough durability left that the extra blocks can't break it. */
    private boolean canMine(Player player) {
        ItemStack tool = player.getInventory().getItemInMainHand();
        return SpecialItem.AMETHYST_PICKAXE.matches(plugin, tool)
                && (!(tool.getItemMeta() instanceof Damageable meta) || meta.isUnbreakable()
                || tool.getType().getMaxDurability() - meta.getDamage() > 2);
    }
}
