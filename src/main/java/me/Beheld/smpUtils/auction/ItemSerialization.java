package me.Beheld.smpUtils.auction;

import org.bukkit.inventory.ItemStack;

import java.util.Base64;

/**
 * Serializes an {@link ItemStack} to a Base64 string for storage in auctions.yml and back.
 *
 * <p>Uses Paper's native {@code serializeAsBytes}/{@code deserializeBytes}, which round-trip the
 * full item component data (enchants, custom names, NBT) and are version-stable on Paper 1.21.</p>
 */
public final class ItemSerialization {

    private ItemSerialization() {
    }

    public static String serialize(ItemStack item) {
        return Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    public static ItemStack deserialize(String encoded) {
        return ItemStack.deserializeBytes(Base64.getDecoder().decode(encoded));
    }
}
