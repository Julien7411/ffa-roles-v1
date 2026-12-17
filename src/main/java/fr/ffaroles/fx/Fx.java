package fr.ffaroles.fx;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/** Outils d'effets visuels : formes 3D (entites d'affichage) et particules en volume. */
public final class Fx {

    private static final Set<Display> ACTIVE = new HashSet<>();

    private Fx() { }

    // ---------- Formes 3D ----------

    /** Transformation qui garde le bloc centre sur sa position, meme avec une rotation. */
    public static Transformation centered(Vector3f size, Quaternionf rot) {
        Vector3f translation = new Vector3f(size).mul(0.5f);
        rot.transform(translation);
        translation.negate();
        return new Transformation(translation, new Quaternionf(rot), new Vector3f(size), new Quaternionf());
    }

    /** Fait apparaitre un bloc 3D centre sur "at". L'orientation (yaw/pitch) de "at" est utilisee. */
    public static BlockDisplay block(Location at, BlockData data, Vector3f size, Quaternionf rot) {
        BlockDisplay display = at.getWorld().spawn(at, BlockDisplay.class, bd -> {
            bd.setBlock(data);
            bd.setPersistent(false);
            bd.setBrightness(new Display.Brightness(15, 15));
            bd.setTransformation(centered(size, rot));
            bd.setTeleportDuration(1);
        });
        ACTIVE.add(display);
        return display;
    }

    /** Anime le bloc vers une nouvelle taille / rotation en "ticks" ticks. */
    public static void animate(JavaPlugin plugin, BlockDisplay display, Vector3f toSize, Quaternionf toRot, int ticks) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (display.isValid()) {
                spin(display, toSize, toRot, ticks);
            }
        }, 1L);
    }

    /** Change la transformation avec une interpolation douce. */
    public static void spin(BlockDisplay display, Vector3f size, Quaternionf rot, int ticks) {
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(centered(size, rot));
    }

    /** Un cube qui grossit en tournant puis disparait. */
    public static void burst(JavaPlugin plugin, Location center, BlockData data, float from, float to, int ticks, float spinDegrees) {
        BlockDisplay display = block(center, data, new Vector3f(from), new Quaternionf());
        Quaternionf rot = new Quaternionf()
                .rotateY((float) Math.toRadians(spinDegrees))
                .rotateX((float) Math.toRadians(spinDegrees * 0.5f));
        animate(plugin, display, new Vector3f(to), rot, ticks);
        removeLater(plugin, display, ticks + 2);
    }

    public static void remove(Display display) {
        if (display == null) {
            return;
        }
        ACTIVE.remove(display);
        if (display.isValid()) {
            display.remove();
        }
    }

    public static void removeLater(JavaPlugin plugin, Display display, int ticks) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> remove(display), ticks);
    }

    public static void removeAll() {
        for (Display display : new ArrayList<>(ACTIVE)) {
            if (display.isValid()) {
                display.remove();
            }
        }
        ACTIVE.clear();
    }

    /** Comme centered(), mais avec un decalage (offset) par rapport a la position de l'entite. */
    public static Transformation placed(Vector3f size, Quaternionf rot, Vector3f offset) {
        Vector3f translation = new Vector3f(size).mul(0.5f);
        rot.transform(translation);
        translation.negate().add(offset);
        return new Transformation(translation, new Quaternionf(rot), new Vector3f(size), new Quaternionf());
    }

    /** Anime le bloc vers une transformation donnee en "ticks" ticks. */
    public static void animateTo(JavaPlugin plugin, BlockDisplay display, Transformation target, int ticks) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (display.isValid()) {
                display.setInterpolationDelay(0);
                display.setInterpolationDuration(ticks);
                display.setTransformation(target);
            }
        }, 1L);
    }

    /** Objet 3D flottant (utilise le modele 3D du resource pack). */
    public static ItemDisplay item(Location at, ItemStack stack, float scale) {
        ItemDisplay display = at.getWorld().spawn(at, ItemDisplay.class, id -> {
            id.setItemStack(stack);
            id.setPersistent(false);
            id.setBrightness(new Display.Brightness(15, 15));
            id.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            id.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale), new Quaternionf()));
            id.setTeleportDuration(1);
        });
        ACTIVE.add(display);
        return display;
    }

    public static void spinItem(ItemDisplay display, float scale, Quaternionf rot, int ticks) {
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(ticks);
        display.setTransformation(new Transformation(new Vector3f(), rot, new Vector3f(scale), new Quaternionf()));
    }

    /** Texte flottant qui regarde toujours le joueur. */
    public static TextDisplay text(Location at, Component text, float scale) {
        TextDisplay display = at.getWorld().spawn(at, TextDisplay.class, td -> {
            td.text(text);
            td.setBillboard(Display.Billboard.CENTER);
            td.setPersistent(false);
            td.setDefaultBackground(false);
            td.setShadowed(true);
            td.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale), new Quaternionf()));
        });
        ACTIVE.add(display);
        return display;
    }

    // ---------- Particules ----------

    public static Particle.DustOptions dust(int r, int g, int b, float size) {
        return new Particle.DustOptions(Color.fromRGB(r, g, b), size);
    }

    /** Une particule (data peut etre null, sauf pour DUST). */
    public static void p(Location at, Particle particle, int count, double spread, Object data) {
        if (data == null) {
            at.getWorld().spawnParticle(particle, at, count, spread, spread, spread, 0.0);
        } else {
            at.getWorld().spawnParticle(particle, at, count, spread, spread, spread, 0.0, data);
        }
    }

    /** Sphere de particules (repartition reguliere). */
    public static void sphere(Location center, double radius, int points, Particle particle, Object data) {
        double golden = Math.PI * (3.0 - Math.sqrt(5.0));
        for (int i = 0; i < points; i++) {
            double y = 1.0 - (i / (double) Math.max(1, points - 1)) * 2.0;
            double ring = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            double theta = golden * i;
            Location l = center.clone().add(Math.cos(theta) * ring * radius, y * radius, Math.sin(theta) * ring * radius);
            p(l, particle, 1, 0.0, data);
        }
    }

    /** Anneau horizontal de particules. */
    public static void ring(Location center, double radius, int points, Particle particle, Object data) {
        for (int i = 0; i < points; i++) {
            double a = 2.0 * Math.PI * i / points;
            Location l = center.clone().add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            p(l, particle, 1, 0.0, data);
        }
    }

    /** Ligne de particules entre deux points. */
    public static void line(Location from, Location to, double step, Particle particle, Object data) {
        Vector delta = to.toVector().subtract(from.toVector());
        double length = delta.length();
        if (length < 0.01) {
            return;
        }
        delta.multiply(1.0 / length);
        for (double d = 0; d <= length; d += step) {
            p(from.clone().add(delta.clone().multiply(d)), particle, 1, 0.0, data);
        }
    }
}
