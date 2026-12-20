package me.Beheld.smpUtils.listeners;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.data.type.Tripwire;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.inventory.ItemStack;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Re-enables the classic "string duper": when water flows into an attached tripwire from a
 * waterlogged trapdoor, the flow is cancelled and a little string is dropped instead, so the
 * contraption produces string indefinitely. Modelled on the StringDupersReturn plugin.
 *
 * This listener is only registered at startup when the feature is enabled, so toggling it in the
 * GUI takes effect only after a server restart.
 */
public class StringDuperListener implements Listener {

    private static final int MIN_STRING = 1;
    private static final int MAX_STRING = 3;

    @EventHandler
    public void onLiquidFlow(BlockFromToEvent event) {
        Block to = event.getToBlock();
        if (to.getType() != Material.TRIPWIRE) return;

        BlockData toData = to.getBlockData();
        if (!(toData instanceof Tripwire tripwire) || !tripwire.isAttached()) return;

        Block from = event.getBlock();
        if (!from.getType().toString().toUpperCase().contains("TRAPDOOR")) return;

        BlockData fromData = from.getBlockData();
        if (!(fromData instanceof Waterlogged waterlogged) || !waterlogged.isWaterlogged()) return;

        event.setCancelled(true);
        int amount = ThreadLocalRandom.current().nextInt(MIN_STRING, MAX_STRING + 1);
        to.getWorld().dropItem(to.getLocation(), new ItemStack(Material.STRING, amount));
        tripwire.setPowered(true);
    }
}
