package me.Beheld.smpUtils.auction;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/** Outcome of an auction operation: a success flag plus a player-facing Adventure message. */
public record ActionResult(boolean success, Component message) {

    public static ActionResult success(String text) {
        return new ActionResult(true, Component.text(text, NamedTextColor.GREEN));
    }

    public static ActionResult failure(String text) {
        return new ActionResult(false, Component.text(text, NamedTextColor.RED));
    }
}
