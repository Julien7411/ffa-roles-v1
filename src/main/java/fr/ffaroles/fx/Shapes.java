package fr.ffaroles.fx;

import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Formes 3D toutes faites : ondes de choc, piliers, lames croisees. */
public final class Shapes {

    private Shapes() { }

    /** Anneau de blocs qui s'ecarte du centre dans un plan perpendiculaire a "normal". */
    public static void discRing(JavaPlugin plugin, Location center, Vector normal, double radius, int count,
                                BlockData data, float cube, int ticks) {
        Vector n = normal.clone().normalize();
        Vector ref = Math.abs(n.getY()) > 0.9 ? new Vector(1, 0, 0) : new Vector(0, 1, 0);
        Vector u = n.clone().crossProduct(ref).normalize();
        Vector v = n.clone().crossProduct(u).normalize();
        for (int i = 0; i < count; i++) {
            double a = 2.0 * Math.PI * i / count;
            Vector off = u.clone().multiply(Math.cos(a) * radius).add(v.clone().multiply(Math.sin(a) * radius));
            BlockDisplay display = Fx.block(center, data, new Vector3f(cube), new Quaternionf());
            Vector3f offset = new Vector3f((float) off.getX(), (float) off.getY(), (float) off.getZ());
            Fx.animateTo(plugin, display, Fx.placed(new Vector3f(cube * 0.4f), new Quaternionf(), offset), ticks);
            Fx.removeLater(plugin, display, ticks + 2);
        }
    }

    /** Onde de choc 3D : trois anneaux (sol + deux verticaux) qui s'ecartent en meme temps. */
    public static void shockwave(JavaPlugin plugin, Location center, double radius, int count,
                                 BlockData data, float cube, int ticks) {
        discRing(plugin, center, new Vector(0, 1, 0), radius, count, data, cube, ticks);
        discRing(plugin, center, new Vector(1, 0, 0), radius, count, data, cube, ticks);
        discRing(plugin, center, new Vector(0, 0, 1), radius, count, data, cube, ticks);
    }

    /** Pilier qui jaillit du sol : base = position du pied. */
    public static void pillar(JavaPlugin plugin, Location base, BlockData data, float width, float height,
                              int growTicks, int lifeTicks) {
        Location mid = base.clone().add(0, height / 2.0, 0);
        BlockDisplay display = Fx.block(mid, data, new Vector3f(width, 0.1f, width), new Quaternionf());
        Fx.animate(plugin, display, new Vector3f(width, height, width), new Quaternionf().rotateY(0.8f), growTicks);
        Fx.removeLater(plugin, display, lifeTicks);
    }

    /** Deux lames fines croisees en X, orientees selon la direction de "at". */
    public static void cross(JavaPlugin plugin, Location at, BlockData data, float length, float height, int life) {
        for (int k = -1; k <= 1; k += 2) {
            Quaternionf rot = new Quaternionf().rotateZ(k * 0.6f);
            BlockDisplay display = Fx.block(at, data, new Vector3f(0.05f, height, length), rot);
            Fx.animate(plugin, display, new Vector3f(0.02f, height * 0.2f, length), rot, life);
            Fx.removeLater(plugin, display, life + 1);
        }
    }
}
