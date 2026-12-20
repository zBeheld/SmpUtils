package me.Beheld.smpUtils.altar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Spawns and animates the floating item + shopping-list displays above an altar and drives the
 * ritual / finish particle effects. Ported from the reference Altar plugin.
 */
public final class AltarDisplayController {
    private static final String ALTAR_TAG = "enyo_altar_display";
    private static final String ALTAR_ITEM_TAG = "enyo_altar_item_display";
    private static final String ALTAR_TEXT_TAG = "enyo_altar_text_display";
    private final JavaPlugin plugin;
    private final AltarView altarManager;
    private UUID itemDisplayId;
    private UUID textDisplayId;
    private BukkitTask animTask;
    private BukkitTask ritualVfxTask;
    private BukkitTask finishPhaseTask;
    private static final float ROT_SPEED = 0.06F;
    private static final float BOB_AMPLITUDE = 0.12F;
    private static final float BASE_HEIGHT = 1.5F;
    private static final float SCALE = 0.65F;
    private static final float TEXT_ABOVE_ALTAR = 3.0F;
    private static final float TEXT_SCALE = 0.75F;
    private final ArrayList<Mote> motes = new ArrayList<>();
    private static final int MOTE_LIFETIME_TICKS = 60;
    private static final double MOTE_RADIUS = 5.0F;
    private static final double MOTE_SPAWN_CHANCE_PER_TICK = 0.1;
    private static final int MOTE_MAX_ACTIVE = 25;
    private static final float MOTE_DUST_SIZE = 0.55F;
    private static final Color IDLE_MOTE_COLOR = Color.fromRGB(255, 255, 255);
    private static final Particle.DustOptions DUST_BLACK = new Particle.DustOptions(Color.fromRGB(10, 10, 10), 1.6F);
    private static final Particle.DustOptions DUST_DARK_GRAY = new Particle.DustOptions(Color.fromRGB(55, 55, 55), 1.4F);
    private static final Particle.DustOptions DUST_LIGHT_GRAY = new Particle.DustOptions(Color.fromRGB(130, 130, 130), 1.2F);
    private static final Particle.DustOptions SPARK_YELLOW = new Particle.DustOptions(Color.fromRGB(255, 220, 70), 1.0F);
    private static final Particle.DustOptions SPARK_ORANGE = new Particle.DustOptions(Color.fromRGB(255, 140, 40), 1.0F);
    private static final Particle.DustOptions SPARK_RED = new Particle.DustOptions(Color.fromRGB(255, 55, 55), 1.0F);
    private static final double ORBIT_RADIUS = 1.15;
    private static final double ORBIT_HEIGHT = 1.15;
    private static final double ORBIT_SPEED = 0.12;
    private static final double ORBIT_TILT_DEG = 30.0F;
    private static final Particle.DustOptions ORBIT_RED = new Particle.DustOptions(Color.fromRGB(255, 40, 40), 0.55F);
    private static final double ORBIT2_RADIUS = 1.75F;
    private static final double ORBIT2_HEIGHT = 1.55;
    private static final double ORBIT2_SPEED = 0.1;
    private static final double ORBIT2_TILT_DEG = -25.0F;
    private static final double ORBIT2_MIN_Y = -0.35;
    private static final double ORBIT2_MAX_Y = 0.65;
    private static final Particle.DustOptions ORBIT2_BLUE = new Particle.DustOptions(Color.fromRGB(20, 30, 140), 0.55F);
    private static final double ORBIT3_RADIUS = 0.55;
    private static final double ORBIT3_HEIGHT = 1.75F;
    private static final double ORBIT3_SPEED = 0.25F;
    private static final double ORBIT3_TILT_DEG = 18.0F;
    private static final double ORBIT3_MIN_Y = -0.25F;
    private static final double ORBIT3_MAX_Y = 0.55;
    private static final Particle.DustOptions ORBIT3_WHITE = new Particle.DustOptions(Color.fromRGB(245, 245, 245), 0.5F);
    private static final double ORBIT4_RADIUS = 0.75F;
    private static final double ORBIT4_HEIGHT = 1.05;
    private static final double ORBIT4_SPEED = 0.14;
    private static final double ORBIT4_TILT_DEG = 35.0F;
    private static final double ORBIT4_MIN_Y = -0.45;
    private static final double ORBIT4_MAX_Y = 0.75F;
    private static final Particle.DustOptions ORBIT4_ORANGE = new Particle.DustOptions(Color.fromRGB(255, 135, 40), 0.55F);
    private static final double ORBIT5_RADIUS = 1.15;
    private static final double ORBIT5_HEIGHT = 1.35;
    private static final double ORBIT5_SPEED = 0.11;
    private static final double ORBIT5_TILT_DEG = -22.0F;
    private static final double ORBIT5_MIN_Y = -0.3;
    private static final double ORBIT5_MAX_Y = 0.65;
    private static final Particle.DustOptions ORBIT5_LIME = new Particle.DustOptions(Color.fromRGB(120, 255, 80), 0.55F);
    private static final int FINISH_WARN_TICKS = 100;
    private static final Particle.DustOptions FINISH_SPARK_Y = new Particle.DustOptions(Color.fromRGB(255, 230, 110), 1.0F);
    private static final Particle.DustOptions FINISH_SPARK_O = new Particle.DustOptions(Color.fromRGB(255, 150, 60), 1.0F);
    private static final Particle.DustOptions FINISH_SPARK_R = new Particle.DustOptions(Color.fromRGB(255, 70, 70), 1.0F);

    public AltarDisplayController(JavaPlugin plugin, AltarView altarManager) {
        this.plugin = plugin;
        this.altarManager = altarManager;
    }

    public void startOrRefresh(ItemStack shownItem, List<AltarManager.RequiredIngredient> requirements) {
        this.stop();
        this.purgeNearbyDisplays();
        if (this.altarManager.isAltarSet()) {
            if (shownItem != null && !shownItem.getType().isAir()) {
                Location altar = this.altarManager.getAltarLocation();
                if (altar != null && altar.getWorld() != null) {
                    final World w = altar.getWorld();
                    final Location base = altar.clone().add(0.5F, 0.0F, 0.5F);
                    ItemDisplay itemDisplay = w.spawn(base, ItemDisplay.class, (d) -> {
                        d.setItemStack(shownItem.clone());
                        d.setPersistent(true);
                        d.setBillboard(Billboard.FIXED);
                        d.setInterpolationDuration(2);
                        d.setInterpolationDelay(0);
                        d.setInvulnerable(true);
                        d.setGravity(false);
                        d.setBrightness(new Display.Brightness(15, 0));
                        d.addScoreboardTag(ALTAR_TAG);
                        d.addScoreboardTag(ALTAR_ITEM_TAG);
                    });
                    this.itemDisplayId = itemDisplay.getUniqueId();
                    Location textLoc = base.clone().add(0.0F, 3.0F, 0.0F);
                    TextDisplay textDisplay = w.spawn(textLoc, TextDisplay.class, (t) -> {
                        t.setPersistent(true);
                        t.setBillboard(Billboard.CENTER);
                        t.setInterpolationDuration(2);
                        t.setInterpolationDelay(0);
                        t.setInvulnerable(true);
                        t.setGravity(false);
                        t.setViewRange(64.0F);
                        t.setShadowed(true);
                        t.setSeeThrough(true);
                        t.setDefaultBackground(true);
                        t.setTextOpacity((byte) -1);
                        t.setLineWidth(220);
                        t.text(buildShoppingList(shownItem, requirements));
                        t.addScoreboardTag(ALTAR_TAG);
                        t.addScoreboardTag(ALTAR_TEXT_TAG);
                        Vector3f textScale = new Vector3f(0.75F, 0.75F, 0.75F);
                        t.setTransformation(new Transformation(new Vector3f(0.0F, 0.0F, 0.0F), new Quaternionf(), textScale, new Quaternionf()));
                    });
                    this.textDisplayId = textDisplay.getUniqueId();
                    this.animTask = this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, new Runnable() {
                        float rot = 0.0F;
                        long ticks = 0L;

                        public void run() {
                            if (!AltarDisplayController.this.altarManager.isAltarSet()) {
                                AltarDisplayController.this.stop();
                            } else {
                                ItemDisplay i = AltarDisplayController.this.getItemDisplay();
                                TextDisplay t = AltarDisplayController.this.getTextDisplay();
                                if (i != null && t != null) {
                                    this.rot += 0.06F;
                                    ++this.ticks;
                                    float bob = (float) Math.sin((float) this.ticks * 0.12F) * 0.12F;
                                    Vector3f itemTranslation = new Vector3f(0.0F, 1.5F + bob, 0.0F);
                                    Location itemLoc = base.clone().add(0.0F, 1.5F + bob, 0.0F);
                                    Player nearest = null;
                                    double bestDistSq = Double.MAX_VALUE;

                                    for (Player p : w.getNearbyPlayers(base, 16.0F)) {
                                        double distSq = p.getLocation().distanceSquared(base);
                                        if (distSq < bestDistSq) {
                                            bestDistSq = distSq;
                                            nearest = p;
                                        }
                                    }

                                    float yawRad = this.rot;
                                    if (nearest != null) {
                                        Location target = nearest.getEyeLocation();
                                        double dx = target.getX() - itemLoc.getX();
                                        double dz = target.getZ() - itemLoc.getZ();
                                        yawRad = (float) Math.atan2(-dx, dz);
                                        yawRad += (float) Math.PI;
                                    }

                                    Quaternionf itemRot = new Quaternionf().rotateY(yawRad);
                                    Vector3f itemScale = new Vector3f(0.65F, 0.65F, 0.65F);
                                    i.setTransformation(new Transformation(itemTranslation, itemRot, itemScale, new Quaternionf()));
                                    Location expected = base.clone().add(0.0F, 3.0F, 0.0F);
                                    if (!t.getLocation().getWorld().equals(expected.getWorld()) || t.getLocation().distanceSquared(expected) > 0.01) {
                                        t.teleport(expected);
                                    }

                                    AltarDisplayController.this.spawnReverseRainAura(w, base);
                                }
                            }
                        }
                    }, 1L, 1L);
                }
            }
        }
    }

    public void onRitualStartedVfx() {
        Location altar = this.altarManager.getAltarLocation();
        if (altar != null && altar.getWorld() != null) {
            World w = altar.getWorld();
            Location base = altar.clone().add(0.5F, 0.0F, 0.5F);
            this.stopIdleVisualsOnly();
            this.playStartBurst(w, base);
            this.startRitualOrbit(w, base);
        }
    }

    private void spawnReverseRainAura(World w, Location baseCenter) {
        if (!w.getNearbyPlayers(baseCenter, 5.0F).isEmpty()) {
            if (this.motes.size() < 25 && Math.random() < 0.1) {
                double angle = Math.random() * (Math.PI * 2D);
                double radius = Math.sqrt(Math.random()) * 5.0F;
                double x = baseCenter.getX() + Math.cos(angle) * radius;
                double z = baseCenter.getZ() + Math.sin(angle) * radius;
                double y = baseCenter.getY() + 0.1 + Math.random() * 0.25F;
                double vx = (Math.random() - 0.5F) * 0.01;
                double vz = (Math.random() - 0.5F) * 0.01;
                double vy = 0.015 + Math.random() * 0.02;
                this.motes.add(new Mote(x, y, z, vx, vy, vz));
            }

            this.tickMotes(w);
        }
    }

    private void tickMotes(World w) {
        for (int i = this.motes.size() - 1; i >= 0; --i) {
            Mote m = this.motes.get(i);
            ++m.age;
            m.x += m.vx;
            m.y += m.vy;
            m.z += m.vz;
            m.vx *= 0.985;
            m.vz *= 0.985;
            float alpha = 1.0F - (float) m.age / 60.0F;
            if (alpha < 0.0F) {
                alpha = 0.0F;
            }

            w.spawnParticle(Particle.DUST, m.x, m.y, m.z, 1, 0.005, 0.005, 0.005, 0.0F, new Particle.DustOptions(IDLE_MOTE_COLOR, Math.max(0.25F, 0.55F * alpha)));
            if (m.age >= 60) {
                this.motes.remove(i);
            }
        }
    }

    private void playStartBurst(World w, Location base) {
        Location center = base.clone().add(0.0F, 1.0F, 0.0F);
        w.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 2.5F, 0.7F);
        w.playSound(center, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 2.0F, 0.9F);
        w.spawnParticle(Particle.DUST, center, 420, 1.4, 1.0F, 1.4, 0.02, DUST_BLACK);
        w.spawnParticle(Particle.DUST, center, 320, 1.8, 1.2, 1.8, 0.02, DUST_DARK_GRAY);
        w.spawnParticle(Particle.DUST, center, 220, 2.2, 1.4, 2.2, 0.02, DUST_LIGHT_GRAY);

        for (int p = 0; p < 6; ++p) {
            double ang = Math.random() * Math.PI * 2.0F;
            double r = 0.8 + Math.random() * 1.8;
            Location pocket = center.clone().add(Math.cos(ang) * r, 0.15 + Math.random() * 0.6, Math.sin(ang) * r);
            w.spawnParticle(Particle.DUST, pocket, 60, 0.25F, 0.25F, 0.25F, 0.0F, SPARK_YELLOW);
            w.spawnParticle(Particle.DUST, pocket, 55, 0.25F, 0.25F, 0.25F, 0.0F, SPARK_ORANGE);
            w.spawnParticle(Particle.DUST, pocket, 45, 0.22, 0.22, 0.22, 0.0F, SPARK_RED);
            w.spawnParticle(Particle.FLAME, pocket, 18, 0.18, 0.18, 0.18, 0.02);
        }

        for (Player p : w.getNearbyPlayers(center, 5.0F)) {
            Vector away = p.getLocation().toVector().subtract(center.toVector());
            double dist = Math.max(0.35, away.length());
            away.normalize();
            double strength = 2.2 + 3.2 / dist;
            Vector vel = away.multiply(strength).setY(0.65 + 0.35 / dist);
            p.setVelocity(vel);
        }
    }

    private void startRitualOrbit(final World w, final Location base) {
        this.stopRitualVfx();
        final double tilt1 = Math.toRadians(30.0F);
        final double tilt2 = Math.toRadians(-25.0F);
        final double tilt3 = Math.toRadians(18.0F);
        final double tilt4 = Math.toRadians(35.0F);
        final double tilt5 = Math.toRadians(-22.0F);
        this.ritualVfxTask = this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, new Runnable() {
            double a1 = 0.0F;
            double a2 = 0.0F;
            double a3 = 0.0F;
            double a4 = 0.0F;
            double a5 = 0.0F;

            public void run() {
                if (AltarDisplayController.this.altarManager.isAltarSet() && AltarDisplayController.this.altarManager.getAltarLocation() != null) {
                    this.a1 += 0.12;
                    this.a2 += 0.1;
                    this.a3 += 0.25F;
                    this.a4 += 0.14;
                    this.a5 += 0.11;
                    AltarDisplayController.this.spawnOrbit(w, base, this.a1, 1.15, 1.15, tilt1, -1.15, 1.15, ORBIT_RED);
                    AltarDisplayController.this.spawnOrbit(w, base, this.a2, 1.75F, 1.55, tilt2, -0.35, 0.65, ORBIT2_BLUE);
                    AltarDisplayController.this.spawnOrbit(w, base, this.a3, 0.55, 1.75F, tilt3, -0.25F, 0.55, ORBIT3_WHITE);
                    AltarDisplayController.this.spawnOrbit(w, base, this.a4, 0.75F, 1.05, tilt4, -0.45, 0.75F, ORBIT4_ORANGE);
                    AltarDisplayController.this.spawnOrbit(w, base, this.a5, 1.15, 1.35, tilt5, -0.3, 0.65, ORBIT5_LIME);
                } else {
                    AltarDisplayController.this.stopRitualVfx();
                }
            }
        }, 1L, 1L);
    }

    private void spawnOrbit(World w, Location base, double angle, double radius, double height, double tilt, double minY, double maxY, Particle.DustOptions dust) {
        double x = Math.cos(angle) * radius;
        double z = Math.sin(angle) * radius;
        double yRaw = Math.sin(angle) * radius * Math.sin(tilt);
        double y = Math.max(minY, Math.min(maxY, yRaw));
        Location p = base.clone().add(x, height + y, z);
        w.spawnParticle(Particle.DUST, p.getX(), p.getY(), p.getZ(), 1, 0.004, 0.004, 0.004, 0.0F, dust);
    }

    private void stopRitualVfx() {
        if (this.ritualVfxTask != null) {
            this.ritualVfxTask.cancel();
            this.ritualVfxTask = null;
        }
    }

    public void stopFinishWarningOnly() {
        if (this.finishPhaseTask != null) {
            this.finishPhaseTask.cancel();
            this.finishPhaseTask = null;
        }
    }

    public void stop() {
        this.stopIdleVisualsOnly();
        this.stopRitualVfx();
        this.stopFinishWarningOnly();
    }

    private void stopIdleVisualsOnly() {
        if (this.animTask != null) {
            this.animTask.cancel();
            this.animTask = null;
        }

        this.motes.clear();
        ItemDisplay i = this.getItemDisplay();
        if (i != null) {
            i.remove();
        }

        this.itemDisplayId = null;
        TextDisplay t = this.getTextDisplay();
        if (t != null) {
            t.remove();
        }

        this.textDisplayId = null;
    }

    private ItemDisplay getItemDisplay() {
        if (this.itemDisplayId == null) {
            return null;
        } else {
            for (World w : this.plugin.getServer().getWorlds()) {
                Entity e = w.getEntity(this.itemDisplayId);
                if (e instanceof ItemDisplay id && id.isValid()) {
                    return id;
                }
            }

            return null;
        }
    }

    private TextDisplay getTextDisplay() {
        if (this.textDisplayId == null) {
            return null;
        } else {
            for (World w : this.plugin.getServer().getWorlds()) {
                Entity e = w.getEntity(this.textDisplayId);
                if (e instanceof TextDisplay td && td.isValid()) {
                    return td;
                }
            }

            return null;
        }
    }

    private static Component buildShoppingList(ItemStack shownItem, List<AltarManager.RequiredIngredient> requirements) {
        Component title = itemTitle(shownItem);
        Component c = title.append(Component.newline()).append(Component.text("──────────────", NamedTextColor.DARK_GRAY));
        int shown = 0;
        int total = requirements == null ? 0 : requirements.size();
        if (requirements != null) {
            for (AltarManager.RequiredIngredient req : requirements) {
                if (shown >= 8) {
                    break;
                }

                c = c.append(Component.newline()).append(Component.text("• ", NamedTextColor.GRAY)).append(Component.text(req.amount + "x ", NamedTextColor.WHITE)).append(itemTitle(req.item).colorIfAbsent(NamedTextColor.AQUA));
                ++shown;
            }
        }

        if (total > 8) {
            c = c.append(Component.newline()).append(Component.text("+ " + (total - 8) + " more...", NamedTextColor.GRAY));
        }

        return c;
    }

    private static Component itemTitle(ItemStack item) {
        if (item == null) {
            return Component.text("Required Materials", NamedTextColor.GOLD);
        } else {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                Component dn = meta.displayName();
                if (dn != null) {
                    return dn.colorIfAbsent(NamedTextColor.GOLD);
                }

                if (item.getType() == Material.PLAYER_HEAD && meta instanceof SkullMeta skullMeta) {
                    String ownerName = null;
                    if (skullMeta.getPlayerProfile() != null) {
                        ownerName = skullMeta.getPlayerProfile().getName();
                    }

                    if ((ownerName == null || ownerName.isBlank()) && skullMeta.getOwningPlayer() != null && skullMeta.getOwningPlayer().getName() != null) {
                        ownerName = skullMeta.getOwningPlayer().getName();
                    }

                    if (ownerName != null && !ownerName.isBlank()) {
                        return Component.text(ownerName + "'s Head", NamedTextColor.GOLD);
                    }

                    return Component.text("Player Head", NamedTextColor.GOLD);
                }
            }

            return Component.text(pretty(item.getType()), NamedTextColor.GOLD);
        }
    }

    private static String pretty(Material mat) {
        String s = mat.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        String[] parts = s.split(" ");
        StringBuilder out = new StringBuilder();

        for (String p : parts) {
            if (!p.isEmpty()) {
                out.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1)).append(" ");
            }
        }

        return out.toString().trim();
    }

    public void startFinishWarningVfx() {
        Location altar = this.altarManager.getAltarLocation();
        if (altar != null && altar.getWorld() != null) {
            final World w = altar.getWorld();
            final Location base = altar.clone().add(0.5F, 0.0F, 0.5F);
            if (this.finishPhaseTask == null) {
                this.finishPhaseTask = this.plugin.getServer().getScheduler().runTaskTimer(this.plugin, new Runnable() {
                    int ticks = 0;

                    public void run() {
                        if (AltarDisplayController.this.altarManager.isAltarSet() && AltarDisplayController.this.altarManager.getAltarLocation() != null) {
                            ++this.ticks;
                            double p = Math.min(1.0F, (double) this.ticks / 100.0F);
                            double radius = 4.8 - p * 4.6;
                            double yRadius = 1.8 - p * 1.55;
                            double centerY = 1.2 + p * 0.15;
                            Location center = base.clone().add(0.0F, centerY, 0.0F);
                            int points = (int) Math.round(10.0F + p * 20.0F);
                            double colorMix = AltarDisplayController.smoothstep(0.15, 1.0F, p);

                            for (int i = 0; i < points; ++i) {
                                double ang = Math.random() * Math.PI * 2.0F;
                                double shell = 0.55 + Math.random() * 0.45;
                                double r = radius * shell;
                                double yOff = Math.random() * 2.0F - 1.0F;
                                yOff = yOff * yRadius * (0.65 + Math.random() * 0.35);
                                double x = center.getX() + Math.cos(ang) * r;
                                double z = center.getZ() + Math.sin(ang) * r;
                                double y = center.getY() + yOff;
                                w.spawnParticle(Particle.DUST, x, y, z, 1, 0.012, 0.012, 0.012, 0.0F, new Particle.DustOptions(Color.fromRGB(12, 12, 12), 1.1F));
                                if (Math.random() < 0.05 + colorMix * 0.85) {
                                    w.spawnParticle(Particle.DUST, x, y, z, 1, 0.008, 0.008, 0.008, 0.0F, AltarDisplayController.pickCondenseColor(colorMix));
                                }

                                if (p > 0.75F && Math.random() < 0.08) {
                                    w.spawnParticle(Particle.FLAME, x, y, z, 1, 0.03, 0.03, 0.03, 0.01);
                                }
                            }

                            if (this.ticks >= 100) {
                                AltarDisplayController.this.stopFinishPhase();
                            }
                        } else {
                            AltarDisplayController.this.stopFinishPhase();
                        }
                    }
                }, 1L, 1L);
            }
        }
    }

    private void stopFinishPhase() {
        if (this.finishPhaseTask != null) {
            this.finishPhaseTask.cancel();
            this.finishPhaseTask = null;
        }
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        x = (x - edge0) / (edge1 - edge0);
        x = Math.max(0.0F, Math.min(1.0F, x));
        return x * x * (3.0F - 2.0F * x);
    }

    public void purgeNearbyDisplays() {
        Location altar = this.altarManager.getAltarLocation();
        if (altar != null && altar.getWorld() != null) {
            World w = altar.getWorld();
            Location c = altar.clone().add(0.5F, 1.5F, 0.5F);
            w.getNearbyEntities(c, 4.0F, 5.0F, 4.0F, (ent) -> {
                if (!(ent instanceof ItemDisplay) && !(ent instanceof TextDisplay)) {
                    return false;
                } else {
                    Set<String> tags = ent.getScoreboardTags();
                    return tags.contains(ALTAR_TAG) || tags.contains(ALTAR_ITEM_TAG) || tags.contains(ALTAR_TEXT_TAG);
                }
            }).forEach((ent) -> {
                try {
                    ent.remove();
                } catch (Throwable ignored) {
                }
            });
            this.itemDisplayId = null;
            this.textDisplayId = null;
        }
    }

    private static Particle.DustOptions pickCondenseColor(double mix01) {
        double r = Math.random();
        double wBlue = lerp(0.55, 0.2, mix01);
        double wRed = lerp(0.3, 0.2, mix01);
        double wWhite = lerp(0.1, 0.2, mix01);
        double wOrange = lerp(0.03, 0.2, mix01);
        double wLime = lerp(0.02, 0.2, mix01);
        double sum = wBlue + wRed + wWhite + wOrange + wLime;
        wBlue /= sum;
        wRed /= sum;
        wWhite /= sum;
        wOrange /= sum;
        if ((r = r - wBlue) < 0.0F) {
            return ORBIT2_BLUE;
        } else if ((r = r - wRed) < 0.0F) {
            return ORBIT_RED;
        } else if ((r = r - wWhite) < 0.0F) {
            return ORBIT3_WHITE;
        } else {
            return r - wOrange < 0.0F ? ORBIT4_ORANGE : ORBIT5_LIME;
        }
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    public void playFinishSpark() {
        Location altar = this.altarManager.getAltarLocation();
        if (altar != null && altar.getWorld() != null) {
            World w = altar.getWorld();
            Location center = altar.clone().add(0.5F, 1.1, 0.5F);
            w.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.6F, 1.8F);
            w.playSound(center, Sound.ENTITY_BLAZE_SHOOT, 0.7F, 1.4F);
            w.spawnParticle(Particle.DUST, center, 80, 0.18, 0.18, 0.18, 0.0F, FINISH_SPARK_Y);
            w.spawnParticle(Particle.DUST, center, 70, 0.18, 0.18, 0.18, 0.0F, FINISH_SPARK_O);
            w.spawnParticle(Particle.DUST, center, 55, 0.16, 0.16, 0.16, 0.0F, FINISH_SPARK_R);
            w.spawnParticle(Particle.FLAME, center, 22, 0.12, 0.12, 0.12, 0.01);
            w.spawnParticle(Particle.CRIT, center, 35, 0.2, 0.2, 0.2, 0.15);
        }
    }

    private static final class Mote {
        double x;
        double y;
        double z;
        double vx;
        double vy;
        double vz;
        int age;

        Mote(double x, double y, double z, double vx, double vy, double vz) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.age = 0;
        }
    }
}
