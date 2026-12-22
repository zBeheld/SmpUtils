package me.Beheld.smpUtils.altar;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Opens the altar menu on right-click and stops altar blocks being broken, blown up or moved. */
public final class AltarListener implements Listener {
    private final AltarManager altar;
    private final AltarMenu menu;

    public AltarListener(AltarManager altar, AltarMenu menu) {
        this.altar = altar;
        this.menu = menu;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onRightClick(PlayerInteractEvent e) {
        if (e.getHand() == EquipmentSlot.HAND && e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null) {
            Location clicked = e.getClickedBlock().getLocation();
            if (this.altar.isAltarBlock(clicked)) {
                e.setCancelled(true);
                this.menu.open(e.getPlayer(), AltarManager.AltarKey.of(clicked));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Location loc = e.getBlock().getLocation();
        if (this.altar.isAltarBlock(loc)) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(Component.text("This altar cannot be broken.", NamedTextColor.RED));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        e.blockList().removeIf((b) -> this.altar.isAltarBlock(b.getLocation()));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf((b) -> this.altar.isAltarBlock(b.getLocation()));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        this.altar.showBossBars(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        if (this.containsAltar(e.getBlocks())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        if (this.containsAltar(e.getBlocks())) e.setCancelled(true);
    }

    /** Endermen, withers and falling altar blocks. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) {
        if (this.altar.isAltarBlock(e.getBlock().getLocation())) e.setCancelled(true);
    }

    private boolean containsAltar(List<Block> blocks) {
        return blocks.stream().anyMatch((b) -> this.altar.isAltarBlock(b.getLocation()));
    }
}
