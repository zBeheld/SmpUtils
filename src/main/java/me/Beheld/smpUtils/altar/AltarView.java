package me.Beheld.smpUtils.altar;

import org.bukkit.Location;

/** Minimal view of an altar used by the display controller. */
public interface AltarView {
    boolean isAltarSet();

    Location getAltarLocation();
}
