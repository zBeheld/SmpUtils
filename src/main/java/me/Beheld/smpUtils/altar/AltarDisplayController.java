package me.Beheld.smpUtils.altar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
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
 * Everything seen at one altar: the forged item, a ring of its ingredients circling it, and the
 * hologram. During a ritual the ring speeds up and closes in on the item as time runs out.
 *
 * <p>The displays are never saved with the world. They are spawned when somebody is near and
 * replaced whenever they go missing, so unloading the chunk needs no special handling.</p>
 */
final class AltarDisplayController {
    private static final String ALTAR_TAG = "enyo_altar_display";
    private static final Set<String> TAGS = Set.of(ALTAR_TAG, "enyo_altar_item_display", "enyo_altar_text_display");

    private static final int PERIOD = 2;
    private static final double VIEW_DISTANCE = 48.0;
    private static final float TEXT_HEIGHT = 3.0F;
    private static final float TEXT_SCALE = 0.75F;
    /** Above this many ingredients the hologram puts two on each line. */
    private static final int SINGLE_COLUMN = 9;
    private static final int FINISH_SECONDS = 5;

    private static final Particle.DustOptions DARK = new Particle.DustOptions(Color.fromRGB(20, 10, 14), 1.4F);
    private static final Particle.DustOptions SMOKE = new Particle.DustOptions(Color.fromRGB(110, 110, 110), 1.2F);
    private static final Particle.DustOptions RED = new Particle.DustOptions(Color.fromRGB(255, 40, 40), 0.7F);
    private static final Particle.DustOptions ORANGE = new Particle.DustOptions(Color.fromRGB(255, 140, 40), 0.7F);
    private static final Particle.DustOptions GOLD = new Particle.DustOptions(Color.fromRGB(255, 225, 100), 1.0F);

    private final JavaPlugin plugin;
    private final Location base;

    private ItemStack shown;
    private List<AltarManager.RequiredIngredient> ingredients = List.of();
    private boolean ritual;
    private String starter;
    private int total;
    private int remaining;

    private ItemDisplay item;
    private TextDisplay text;
    private final List<ItemDisplay> ring = new ArrayList<>();
    private BukkitTask task;
    private long ticks;
    private float spin;

    AltarDisplayController(JavaPlugin plugin, Location altar) {
        this.plugin = plugin;
        this.base = altar.clone().add(0.5, 0.0, 0.5);
    }

    void showIdle(ItemStack result, List<AltarManager.RequiredIngredient> requirements) {
        this.begin(result, requirements, false);
    }

    void showRitual(ItemStack result, List<AltarManager.RequiredIngredient> requirements, String starter,
                    int total, int remaining, boolean burst) {
        this.starter = starter;
        this.total = total;
        this.remaining = remaining;
        this.begin(result, requirements, true);
        if (burst) this.playStartBurst();
    }

    private void begin(ItemStack result, List<AltarManager.RequiredIngredient> requirements, boolean ritual) {
        this.stop();
        this.shown = result.clone();
        this.ingredients = requirements;
        this.ritual = ritual;
        this.task = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tick, 1L, PERIOD);
    }

    void setRemaining(int seconds) {
        this.remaining = seconds;
        if (valid(this.text)) this.text.text(this.ritualText());
    }

    void stop() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
        this.removeDisplays();
    }

    private void removeDisplays() {
        if (this.item != null) this.item.remove();
        if (this.text != null) this.text.remove();
        this.ring.forEach(ItemDisplay::remove);
        this.item = null;
        this.text = null;
        this.ring.clear();
    }

    private static boolean valid(Display display) {
        return display != null && display.isValid();
    }

    // ── Animation ──

    private void tick() {
        World w = this.base.getWorld();
        if (!w.isChunkLoaded(this.base.getBlockX() >> 4, this.base.getBlockZ() >> 4)
                || w.getNearbyPlayers(this.base, VIEW_DISTANCE).isEmpty()) {
            return;
        }
        if (!valid(this.item) || !valid(this.text) || !this.ring.stream().allMatch(Display::isValid)) {
            this.spawn(w);
        }

        this.ticks += PERIOD;
        float progress = this.ritual ? 1.0F - (float) this.remaining / this.total : 0.0F;
        boolean finishing = this.ritual && this.remaining <= FINISH_SECONDS;
        this.spin += this.ritual ? 0.10F + 0.20F * progress : 0.05F;

        float bob = (float) Math.sin(this.ticks * 0.08F) * 0.08F;
        float itemHeight = 1.5F + bob + (this.ritual ? 0.5F * progress : 0.0F);
        pose(this.item, new Vector3f(0.0F, itemHeight, 0.0F), this.spin, this.ritual ? 0.45F + 0.45F * progress : 0.65F);

        int n = this.ring.size();
        float wide = Math.max(1.4F, n * 0.42F / (float) (Math.PI * 2));
        float radius = !this.ritual ? wide : finishing ? 0.35F : wide + 0.5F - (wide + 0.1F) * progress;
        for (int i = 0; i < n; i++) {
            double angle = this.spin * 0.5 + Math.PI * 2 * i / n;
            float x = (float) Math.cos(angle) * radius;
            float z = (float) Math.sin(angle) * radius;
            float y = this.ritual
                    ? itemHeight + (float) Math.sin(angle * 2 + this.ticks * 0.05F) * 0.25F
                    : 1.15F + (float) Math.sin(this.ticks * 0.06F + i) * 0.06F;
            pose(this.ring.get(i), new Vector3f(x, y, z), -this.spin, finishing ? 0.2F : 0.32F);
            if (this.ritual && this.ticks % 10 == 0) {
                w.spawnParticle(Particle.DUST, this.base.getX() + x, this.base.getY() + y, this.base.getZ() + z,
                        1, 0.02, 0.02, 0.02, 0.0, ORANGE);
            }
        }

        if (this.ritual) {
            this.ritualParticles(w, progress, finishing, itemHeight);
        } else if (ThreadLocalRandom.current().nextInt(12) == 0) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            w.spawnParticle(Particle.END_ROD, this.base.getX() + r.nextDouble(-2, 2), this.base.getY() + 0.3,
                    this.base.getZ() + r.nextDouble(-2, 2), 0, 0.0, 1.0, 0.0, 0.03);
        }
    }

    private void ritualParticles(World w, float progress, boolean finishing, float itemHeight) {
        // Two strands climbing from the altar to the item
        for (int strand = 0; strand < 2; strand++) {
            double climb = (this.ticks % 40) / 40.0;
            double angle = climb * Math.PI * 4 + strand * Math.PI + this.spin * 0.3;
            double r = 0.9 * (1.0 - climb) + 0.15;
            w.spawnParticle(Particle.DUST, this.base.getX() + Math.cos(angle) * r,
                    this.base.getY() + 0.4 + climb * (itemHeight - 0.2), this.base.getZ() + Math.sin(angle) * r,
                    1, 0.01, 0.01, 0.01, 0.0, strand == 0 ? RED : GOLD);
        }
        Location centre = this.base.clone().add(0, itemHeight, 0);
        if (this.ticks % 80 == 0) {
            w.playSound(centre, Sound.BLOCK_BEACON_AMBIENT, 1.2F, 0.6F + progress);
        }
        if (finishing) {
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            double reach = 1.0 + this.remaining * 0.6;
            for (int i = 0; i < 12; i++) {
                double angle = rnd.nextDouble(Math.PI * 2);
                w.spawnParticle(Particle.DUST, centre.getX() + Math.cos(angle) * reach,
                        centre.getY() + rnd.nextDouble(-0.8, 0.8), centre.getZ() + Math.sin(angle) * reach,
                        1, 0.02, 0.02, 0.02, 0.0, i % 3 == 0 ? GOLD : i % 3 == 1 ? RED : DARK);
            }
            if (this.ticks % 10 == 0) {
                w.playSound(centre, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.2F, 2.0F - this.remaining * 0.2F);
            }
        }
    }

    private static void pose(ItemDisplay display, Vector3f position, float yaw, float scale) {
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(PERIOD);
        display.setTransformation(new Transformation(position, new Quaternionf().rotateY(yaw),
                new Vector3f(scale, scale, scale), new Quaternionf()));
    }

    // ── Entities ──

    private void spawn(World w) {
        this.removeDisplays();
        purge(w.getNearbyEntitiesByType(Display.class, this.base.clone().add(0, 1.5, 0), 1.0, 5.0, 1.0));
        this.item = this.spawnItem(w, this.shown);
        this.item.setGlowing(true);
        this.item.setGlowColorOverride(Color.fromRGB(255, 200, 60));
        for (AltarManager.RequiredIngredient ingredient : this.ingredients) {
            this.ring.add(this.spawnItem(w, ingredient.item.asOne()));
        }
        this.text = w.spawn(this.base.clone().add(0, TEXT_HEIGHT, 0), TextDisplay.class, (t) -> {
            this.prepare(t);
            t.setBillboard(Billboard.CENTER);
            t.setShadowed(true);
            t.setSeeThrough(true);
            t.setDefaultBackground(true);
            t.setLineWidth(400);
            t.text(this.ritual ? this.ritualText() : idleText(this.shown, this.ingredients));
            t.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f(TEXT_SCALE, TEXT_SCALE, TEXT_SCALE), new Quaternionf()));
        });
    }

    private ItemDisplay spawnItem(World w, ItemStack stack) {
        return w.spawn(this.base, ItemDisplay.class, (d) -> {
            this.prepare(d);
            d.setItemStack(stack);
            d.setBrightness(new Display.Brightness(15, 15));
            // Hidden until the first pose, so it doesn't flash inside the altar block.
            d.setTransformation(new Transformation(new Vector3f(0, 1.5F, 0), new Quaternionf(), new Vector3f(), new Quaternionf()));
        });
    }

    private void prepare(Display display) {
        display.setPersistent(false);
        display.setInvulnerable(true);
        display.setGravity(false);
        display.addScoreboardTag(ALTAR_TAG);
    }

    /** Removes displays left in loaded chunks by a crash or by versions that saved them. */
    static void purgeLoaded() {
        for (World world : Bukkit.getWorlds()) {
            purge(world.getEntitiesByClass(Display.class));
        }
    }

    private static void purge(Iterable<? extends Display> displays) {
        for (Display display : displays) {
            if (display.getScoreboardTags().stream().anyMatch(TAGS::contains)) display.remove();
        }
    }

    // ── Hologram text ──

    private static Component idleText(ItemStack result, List<AltarManager.RequiredIngredient> requirements) {
        TextComponent.Builder out = Component.text().append(itemTitle(result, NamedTextColor.GOLD));
        out.append(Component.newline()).append(Component.text("──────────────", NamedTextColor.DARK_GRAY));
        boolean columns = requirements.size() > SINGLE_COLUMN;
        for (int i = 0; i < requirements.size(); i++) {
            AltarManager.RequiredIngredient req = requirements.get(i);
            out.append(columns && i % 2 == 1 ? Component.text("   ") : Component.newline())
                    .append(Component.text("• ", NamedTextColor.GRAY))
                    .append(Component.text(req.amount + "x ", NamedTextColor.WHITE))
                    .append(itemTitle(req.item, NamedTextColor.AQUA));
        }
        out.append(Component.newline()).append(requirements.isEmpty()
                ? Component.text("No recipe set yet", NamedTextColor.RED)
                : Component.text("Right-click to open", NamedTextColor.YELLOW));
        return out.build();
    }

    private Component ritualText() {
        int bars = 20;
        int filled = Math.round(bars * (1.0F - (float) this.remaining / this.total));
        return Component.text()
                .append(Component.text("Forging ", NamedTextColor.RED)).append(itemTitle(this.shown, NamedTextColor.GOLD))
                .append(Component.newline())
                .append(Component.text("|".repeat(filled), NamedTextColor.GREEN))
                .append(Component.text("|".repeat(bars - filled), NamedTextColor.DARK_GRAY))
                .append(Component.newline())
                .append(Component.text(AltarManager.formatTime(this.remaining), NamedTextColor.WHITE))
                .append(Component.text(" left · begun by " + this.starter, NamedTextColor.GRAY))
                .build();
    }

    private static Component itemTitle(ItemStack item, NamedTextColor color) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.displayName() != null) {
            return meta.displayName().colorIfAbsent(color);
        }
        if (meta instanceof SkullMeta skull && skull.getPlayerProfile() != null
                && skull.getPlayerProfile().getName() != null && !skull.getPlayerProfile().getName().isBlank()) {
            return Component.text(skull.getPlayerProfile().getName() + "'s Head", color);
        }
        return Component.text(pretty(item.getType()), color);
    }

    private static String pretty(Material material) {
        StringBuilder out = new StringBuilder();
        for (String word : material.name().toLowerCase(Locale.ROOT).split("_")) {
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    // ── One-off effects ──

    private void playStartBurst() {
        World w = this.base.getWorld();
        Location centre = this.base.clone().add(0, 1.0, 0);
        w.playSound(centre, Sound.ENTITY_GENERIC_EXPLODE, 2.5F, 0.7F);
        w.playSound(centre, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 2.0F, 0.9F);
        w.spawnParticle(Particle.DUST, centre, 300, 1.4, 1.0, 1.4, 0.02, DARK);
        w.spawnParticle(Particle.DUST, centre, 200, 2.0, 1.3, 2.0, 0.02, SMOKE);
        w.spawnParticle(Particle.DUST, centre, 150, 1.6, 0.8, 1.6, 0.0, ORANGE);
        w.spawnParticle(Particle.FLAME, centre, 80, 0.8, 0.5, 0.8, 0.03);

        for (Player p : w.getNearbyPlayers(centre, 5.0)) {
            Vector away = p.getLocation().toVector().subtract(centre.toVector());
            double dist = Math.max(0.35, away.length());
            if (away.lengthSquared() < 1.0E-4) away = new Vector(0, 1, 0);
            p.setVelocity(away.normalize().multiply(2.2 + 3.2 / dist).setY(0.65 + 0.35 / dist));
        }
    }

    void playFinishSpark() {
        World w = this.base.getWorld();
        Location centre = this.base.clone().add(0, 1.5, 0);
        w.playSound(centre, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.6F, 1.8F);
        w.playSound(centre, Sound.ENTITY_BLAZE_SHOOT, 0.7F, 1.4F);
        w.spawnParticle(Particle.DUST, centre, 150, 0.4, 0.4, 0.4, 0.0, GOLD);
        w.spawnParticle(Particle.DUST, centre, 80, 0.3, 0.3, 0.3, 0.0, RED);
        w.spawnParticle(Particle.FLAME, centre, 40, 0.15, 0.15, 0.15, 0.08);
        w.spawnParticle(Particle.END_ROD, centre, 40, 0.2, 0.2, 0.2, 0.15);
    }
}
