package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.MaceManager;
import me.Beheld.smpUtils.RitualManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

/**
 * Makes the crafting table a ritual is anchored on indestructible while the ritual runs, so a
 * player can't grief the in-progress mace (or custom item) ritual by breaking, blowing up, pushing
 * or burning the table out from under it. Both the mace ritual and custom item rituals are covered.
 */
public class RitualTableProtectionListener implements Listener {

    private final MaceManager maceManager;
    private final RitualManager ritualManager;

    public RitualTableProtectionListener(MaceManager maceManager, RitualManager ritualManager) {
        this.maceManager = maceManager;
        this.ritualManager = ritualManager;
    }

    /** True while a ritual is anchored on the given block. */
    private boolean isProtected(Location loc) {
        return maceManager.isRitualTableBlock(loc) || ritualManager.isRitualTableBlock(loc);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (isProtected(event.getBlock().getLocation())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(
                    Component.text("This ritual table cannot be broken while a ritual is active.", NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(b -> isProtected(b.getLocation()));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(b -> isProtected(b.getLocation()));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (isProtected(event.getBlock().getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        for (Block block : event.getBlocks()) {
            if (isProtected(block.getLocation())) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        for (Block block : event.getBlocks()) {
            if (isProtected(block.getLocation())) {
                event.setCancelled(true);
                return;
            }
        }
    }
}
