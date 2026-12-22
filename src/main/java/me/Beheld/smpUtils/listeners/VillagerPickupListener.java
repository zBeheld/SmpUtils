package me.Beheld.smpUtils.listeners;

import me.Beheld.smpUtils.ConfigManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.ZombieVillager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.profile.PlayerProfile;

import java.net.URI;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * When enabled, lets players pick up villagers (and zombie villagers) by sneak-right-clicking them:
 * the villager is serialised - trades, profession, everything - into a player-head item, and the
 * entity is removed. Right-clicking a block while holding that head re-spawns the villager there.
 * Modelled on the ClickVillagers plugin, using Paper's entity-snapshot API to round-trip the NBT.
 */
public class VillagerPickupListener implements Listener {

    private final ConfigManager configManager;
    private final NamespacedKey villagerKey;
    private final NamespacedKey typeKey;
    private final NamespacedKey nbtKey;

    // ClickVillagers fixes a snapshot quirk where "levels:{...}" must be unwrapped on read.
    private static final Pattern LEVEL_FIX = Pattern.compile("levels:\\{(.*?)}");

    // Head skin textures (from ClickVillagers) so the pickup item looks like a villager head.
    private static final String VILLAGER_TEXTURE = "http://textures.minecraft.net/texture/d14bff1a38c9154e5ec84ce5cf00c58768e068eb42b2d89a6bbd29787590106b";
    private static final String BABY_TEXTURE = "http://textures.minecraft.net/texture/3d7788826b9ac4deaf383b387947085211447ed50fdc21bf71c230048dd5986f";
    private static final String ZOMBIE_TEXTURE = "http://textures.minecraft.net/texture/e5e08a8776c1764c3fe6a6ddd412dfcb87f41331dad479ac96c21df4bf3ac89c";

    public VillagerPickupListener(JavaPlugin plugin, ConfigManager configManager) {
        this.configManager = configManager;
        this.villagerKey = new NamespacedKey(plugin, "villager");
        this.typeKey = new NamespacedKey(plugin, "villager_type");
        this.nbtKey = new NamespacedKey(plugin, "villager_nbt");
    }

    @EventHandler(ignoreCancelled = true)
    public void onVillagerInteract(PlayerInteractEntityEvent event) {
        if (!configManager.isVillagerPickup()) return;
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!(event.getRightClicked() instanceof LivingEntity entity)) return;
        if (!(entity instanceof Villager) && !(entity instanceof ZombieVillager)) return;

        Player player = event.getPlayer();
        if (player.getGameMode() == GameMode.SPECTATOR) return;
        if (!player.isSneaking()) return; // a normal right-click still opens trades

        event.setCancelled(true);
        ItemStack item = toItemStack(entity);
        if (item == null) {
            player.sendMessage(Component.text("Couldn't pick up that villager.", NamedTextColor.RED));
            return;
        }
        giveOrDrop(player, item);

        World world = entity.getWorld();
        Location loc = entity.getLocation().add(0, 0.25, 0);
        world.spawnParticle(Particle.SWEEP_ATTACK, loc, 1);
        world.playSound(loc, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.5f);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!configManager.isVillagerPickup()) return;
        Player player = event.getPlayer();
        PlayerInventory inv = player.getInventory();

        EquipmentSlot slot;
        if (isVillagerItem(inv.getItemInMainHand())) slot = EquipmentSlot.HAND;
        else if (isVillagerItem(inv.getItemInOffHand())) slot = EquipmentSlot.OFF_HAND;
        else return;

        event.setCancelled(true); // don't place the head block - spawn the villager instead
        ItemStack item = inv.getItem(slot);
        Block block = event.getBlockPlaced();
        Location location = block.getLocation().add(0.5, 0.0, 0.5);
        location.setYaw((player.getLocation().getYaw() + 360f) % 360f - 180f);

        try {
            spawnFromItem(item, location);
        } catch (IllegalArgumentException ex) {
            player.sendMessage(Component.text("Couldn't place that villager.", NamedTextColor.RED));
            return;
        }
        item.setAmount(item.getAmount() - 1);
        inv.setItem(slot, item);
        player.getWorld().playSound(location, Sound.ENTITY_PLAYER_ATTACK_WEAK, 1f, 0.5f);
    }

    /** Serialises the villager into a tagged player-head item and removes the entity. */
    private ItemStack toItemStack(LivingEntity villager) {
        EntitySnapshot snapshot = villager.createSnapshot();
        if (snapshot == null) return null;
        String nbt = snapshot.getAsString();

        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        meta.displayName(Component.text(villagerName(villager), NamedTextColor.YELLOW)
                .decoration(TextDecoration.ITALIC, false));
        applyVillagerSkin(meta, villager);
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(villagerKey, PersistentDataType.BOOLEAN, true);
        pdc.set(typeKey, PersistentDataType.STRING, villager instanceof ZombieVillager ? "ZOMBIE" : "VILLAGER");
        pdc.set(nbtKey, PersistentDataType.STRING, nbt);
        head.setItemMeta(meta);

        villager.remove();
        return head;
    }

    /** Gives the player-head a villager skin (baby / zombie / adult variants). */
    private void applyVillagerSkin(SkullMeta meta, LivingEntity villager) {
        String textureUrl;
        if (villager instanceof ZombieVillager) {
            textureUrl = ZOMBIE_TEXTURE;
        } else if (villager instanceof Ageable ageable && !ageable.isAdult()) {
            textureUrl = BABY_TEXTURE;
        } else {
            textureUrl = VILLAGER_TEXTURE;
        }
        try {
            PlayerProfile profile = Bukkit.createPlayerProfile(UUID.randomUUID());
            profile.getTextures().setSkin(URI.create(textureUrl).toURL());
            meta.setOwnerProfile(profile);
        } catch (Exception ignored) {
            // If the texture can't be applied, fall back to a plain head - the data is unaffected.
        }
    }

    /** Re-spawns the villager stored in the item at the given location. */
    private void spawnFromItem(ItemStack item, Location location) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) throw new IllegalArgumentException("no item meta");
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String nbt = pdc.get(nbtKey, PersistentDataType.STRING);
        String type = pdc.get(typeKey, PersistentDataType.STRING);
        if (nbt == null || type == null) throw new IllegalArgumentException("missing villager data");

        EntityType entityType = "ZOMBIE".equals(type) ? EntityType.ZOMBIE_VILLAGER : EntityType.VILLAGER;
        String fixed = appendEntityTypeIfAbsent(fixLevels(nbt), entityType);
        EntitySnapshot snapshot = Bukkit.getEntityFactory().createEntitySnapshot(fixed);
        snapshot.createEntity(location);
    }

    private boolean isVillagerItem(ItemStack item) {
        if (item == null || item.getType() != Material.PLAYER_HEAD || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(villagerKey, PersistentDataType.BOOLEAN);
    }

    private String villagerName(LivingEntity villager) {
        if (villager instanceof ZombieVillager) return "Zombie Villager";
        return "Villager";
    }

    /** Unwraps any "levels:{...}" wrapper that breaks snapshot re-parsing (matches ClickVillagers). */
    private String fixLevels(String nbt) {
        Matcher matcher = LEVEL_FIX.matcher(nbt);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(result, Matcher.quoteReplacement(matcher.group(1)));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    /** Ensures the SNBT carries the entity id, which the factory needs to rebuild it. */
    private String appendEntityTypeIfAbsent(String nbt, EntityType type) {
        String idData = "id:\"" + type.getKey() + "\"";
        if (nbt.contains(idData) || nbt.isEmpty() || nbt.charAt(nbt.length() - 1) != '}') return nbt;
        StringBuilder builder = new StringBuilder(nbt);
        builder.setCharAt(builder.length() - 1, ',');
        builder.append(idData).append("}");
        return builder.toString();
    }

    private void giveOrDrop(Player player, ItemStack item) {
        Map<Integer, ItemStack> overflow = player.getInventory().addItem(item);
        for (ItemStack leftover : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
    }
}
