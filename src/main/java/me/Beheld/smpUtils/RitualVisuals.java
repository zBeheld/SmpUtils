package me.Beheld.smpUtils;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

/**
 * Shared visual + placement helpers for rituals (the mace ritual and custom item rituals), so both
 * look and behave the same: the ritual is anchored on a nearby crafting table, marked with a solid
 * "beacon" beam (a block-display column) plus a shrinking ground ring, and the reward drops on top
 * of the table. When the ritual completes, rings of particles close inward onto the table.
 */
public final class RitualVisuals {

    private RitualVisuals() {}

    /** How far to search around the player for the crafting table that anchors the ritual. */
    private static final int TABLE_SEARCH_RADIUS = 5;
    /** Height of the beacon beam, in blocks. */
    private static final int BEAM_HEIGHT = 60;

    /**
     * Finds the crafting table nearest the player (within {@link #TABLE_SEARCH_RADIUS}) to anchor the
     * ritual on, falling back to the player's own position if none is close. The returned location is
     * centred on the block in X/Z.
     */
    public static Location findCraftingAnchor(Player player) {
        Location base = player.getLocation();
        World world = base.getWorld();
        if (world == null) return base;

        Block best = null;
        double bestDist = Double.MAX_VALUE;
        int bx = base.getBlockX();
        int by = base.getBlockY();
        int bz = base.getBlockZ();
        for (int x = -TABLE_SEARCH_RADIUS; x <= TABLE_SEARCH_RADIUS; x++) {
            for (int y = -TABLE_SEARCH_RADIUS; y <= TABLE_SEARCH_RADIUS; y++) {
                for (int z = -TABLE_SEARCH_RADIUS; z <= TABLE_SEARCH_RADIUS; z++) {
                    Block block = world.getBlockAt(bx + x, by + y, bz + z);
                    if (block.getType() != Material.CRAFTING_TABLE) continue;
                    double dist = block.getLocation().add(0.5, 0.5, 0.5).distanceSquared(base);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = block;
                    }
                }
            }
        }
        if (best == null) {
            return base;
        }
        return best.getLocation().add(0.5, 0.0, 0.5);
    }

    /** Plays the start cue at the anchor (portal-spawn boom). */
    public static void playStart(Location anchor) {
        World world = anchor.getWorld();
        if (world != null) {
            world.playSound(anchor, org.bukkit.Sound.BLOCK_END_PORTAL_SPAWN, 1f, 0f);
        }
    }

    /**
     * Spawns the beacon beam as an end crystal whose beam is aimed straight up through the crafting
     * table - the classic glowing end-crystal beam (technique borrowed from InfuseSMP). The crystal
     * itself is hidden below the world floor (the invisible/invulnerable flags alone don't reliably
     * hide an end crystal or stop it being clicked to detonate), so only the beam shows and players
     * can't reach it. Returns the crystal so the caller can remove it when the ritual ends, or null
     * if the world is unavailable. The crystal is non-persistent so a crash can't orphan it.
     */
    public static EnderCrystal spawnBeam(Location anchor) {
        World world = anchor.getWorld();
        if (world == null) return null;

        // Below the build floor (unreachable) but above the void-death line (minHeight - 64).
        double hiddenY = world.getMinHeight() - 30;
        Location crystalLoc = new Location(world, anchor.getX(), hiddenY, anchor.getZ());
        int targetY = Math.min(anchor.getBlockY() + BEAM_HEIGHT, world.getMaxHeight());
        Location target = new Location(world, anchor.getX(), targetY, anchor.getZ());

        EnderCrystal crystal = (EnderCrystal) world.spawnEntity(crystalLoc, EntityType.END_CRYSTAL);
        crystal.setShowingBottom(false);
        crystal.setInvulnerable(true);
        crystal.setInvisible(true);
        crystal.setPersistent(false);
        crystal.setBeamTarget(target);
        return crystal;
    }

    /**
     * Draws one frame of the ongoing ritual VFX: a shrinking orange ground ring (radius scales with
     * remaining progress), a double-helix of energy spiralling up the beam, and a little ambient
     * sparkle. The beacon beam itself is a separate persistent entity (see {@link #spawnBeam}).
     *
     * @param progress     0.0 at the start of the ritual → 1.0 at completion.
     * @param elapsedTicks ticks since the ritual began, used to animate the rising helix.
     */
    public static void tick(Location anchor, double progress, int elapsedTicks) {
        World world = anchor.getWorld();
        if (world == null) return;

        double clamped = Math.max(0.0, Math.min(1.0, progress));

        double radius = 10.0 * (1.0 - clamped);
        Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(255, 165, 0), 2f);
        for (int i = 0; i < 108; i++) {
            double angle = (2 * Math.PI * i) / 108.0;
            double x = anchor.getX() + radius * Math.cos(angle);
            double z = anchor.getZ() + radius * Math.sin(angle);
            world.spawnParticle(Particle.DUST, new Location(world, x, anchor.getY() + 0.2, z), 1, dust);
        }

        // Double helix of cyan energy climbing the beam, rotating over time so it looks alive.
        double helixRadius = 0.8;
        double baseY = anchor.getBlockY() + 1;
        int helixHeight = 16;
        Particle.DustOptions energy = new Particle.DustOptions(Color.fromRGB(120, 200, 255), 1.2f);
        for (int strand = 0; strand < 2; strand++) {
            for (int h = 0; h < helixHeight; h++) {
                double angle = (h * 0.6) + (elapsedTicks * 0.25) + (strand * Math.PI);
                double x = anchor.getX() + helixRadius * Math.cos(angle);
                double z = anchor.getZ() + helixRadius * Math.sin(angle);
                world.spawnParticle(Particle.DUST, new Location(world, x, baseY + h, z), 1, energy);
            }
        }

        world.spawnParticle(Particle.WITCH,
                new Location(world, anchor.getX(), anchor.getY() + 1.0, anchor.getZ()), 6, 0.4, 1.0, 0.4, 0.0);
        world.spawnParticle(Particle.ENCHANT,
                new Location(world, anchor.getX(), anchor.getY() + 1.0, anchor.getZ()), 6, 0.5, 1.2, 0.5, 0.4);
    }

    /** Plays the completion cue (high wither boom + a burst of glow) at the anchor. */
    public static void playComplete(Location anchor) {
        World world = anchor.getWorld();
        if (world == null) return;
        world.playSound(anchor, org.bukkit.Sound.ENTITY_WITHER_DEATH, 1f, 2f);
        world.spawnParticle(Particle.TOTEM_OF_UNDYING,
                new Location(world, anchor.getX(), anchor.getY() + 1.0, anchor.getZ()), 60, 0.6, 0.8, 0.6, 0.4);
    }

    /**
     * Animates several concentric rings collapsing inward onto the crafting table over ~1 second,
     * as a finishing flourish when the ritual completes.
     */
    public static void playClosingRings(JavaPlugin plugin, Location anchor) {
        World world = anchor.getWorld();
        if (world == null) return;
        new BukkitRunnable() {
            int step = 0;
            final int steps = 20;

            @Override
            public void run() {
                if (step >= steps) {
                    cancel();
                    return;
                }
                double base = 1.0 - (double) step / steps; // 1.0 → 0.0 as the rings close in
                Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(255, 140, 0), 2f);
                for (int k = 0; k < 3; k++) {
                    double radius = 8.0 * base * (1.0 - k * 0.25);
                    if (radius <= 0.05) continue;
                    int points = 60;
                    for (int i = 0; i < points; i++) {
                        double angle = (2 * Math.PI * i) / points;
                        double x = anchor.getX() + radius * Math.cos(angle);
                        double z = anchor.getZ() + radius * Math.sin(angle);
                        world.spawnParticle(Particle.DUST,
                                new Location(world, x, anchor.getY() + 0.3, z), 1, dust);
                    }
                }
                step++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    /**
     * Drops the reward on top of the crafting table the ritual was anchored on, with no velocity so
     * it settles on the block rather than scattering.
     */
    public static void dropOnTable(Location anchor, ItemStack reward) {
        World world = anchor.getWorld();
        if (world == null) return;
        Location top = new Location(world, anchor.getX(), anchor.getY() + 1.1, anchor.getZ());
        Item dropped = world.dropItem(top, reward);
        dropped.setVelocity(new Vector(0, 0, 0));
    }
}
