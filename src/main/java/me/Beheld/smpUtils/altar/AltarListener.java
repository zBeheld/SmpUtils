package me.Beheld.smpUtils.altar;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Drives altar rituals on right-click and protects altar blocks from breaking / explosions. */
public final class AltarListener implements Listener {
    private final AltarManager altar;

    public AltarListener(AltarManager altar) {
        this.altar = altar;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onRightClick(PlayerInteractEvent e) {
        if (e.getHand() == EquipmentSlot.HAND && e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null) {
            Location clicked = e.getClickedBlock().getLocation();
            if (this.altar.isAltarBlock(clicked)) {
                e.setCancelled(true);
                this.altar.tryStartRitual(e.getPlayer(), clicked);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Location loc = e.getBlock().getLocation();
        if (this.altar.isAltarBlock(loc)) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(ChatColor.RED + "This altar cannot be broken.");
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
        this.altar.bossBarAddPlayer(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        this.altar.bossBarRemovePlayer(e.getPlayer());
    }
}
