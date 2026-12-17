package fr.ffaroles.fx;

import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Orbe 3D : un coeur plein + 3 cubes translucides tournant dans des sens differents (forme de "sphere"). */
public final class Orb {

    private static final float[][] BASE = {{0f, 0f, 0f}, {0.785f, 0.785f, 0f}, {0f, 0.785f, 0.785f}};
    private static final float[][] SPEED = {{0.30f, 0.20f, 0.10f}, {-0.25f, 0.35f, 0.05f}, {0.15f, -0.30f, 0.25f}};

    private final List<BlockDisplay> cubes = new ArrayList<>();
    private final float size;
    private int tick = 0;

    public Orb(Location at, BlockData core, BlockData shell, float size) {
        this.size = size;
        cubes.add(Fx.block(at, core, new Vector3f(size * 0.55f), new Quaternionf()));
        for (int i = 0; i < 3; i++) {
            cubes.add(Fx.block(at, shell, new Vector3f(size), rotation(i, 0)));
        }
    }

    private static Quaternionf rotation(int shell, int t) {
        return new Quaternionf().rotateXYZ(
                BASE[shell][0] + SPEED[shell][0] * t,
                BASE[shell][1] + SPEED[shell][1] * t,
                BASE[shell][2] + SPEED[shell][2] * t);
    }

    /** Deplace l'orbe, la fait tourner, et applique un facteur de taille (1 = taille normale). */
    public void update(Location at, float scale) {
        tick++;
        for (int i = 0; i < cubes.size(); i++) {
            BlockDisplay display = cubes.get(i);
            display.teleport(at);
            if (i == 0) {
                Fx.spin(display, new Vector3f(size * 0.55f * scale), rotation(1, tick), 1);
            } else {
                Fx.spin(display, new Vector3f(size * scale), rotation(i - 1, tick), 1);
            }
        }
    }

    public void remove() {
        for (BlockDisplay display : cubes) {
            Fx.remove(display);
        }
        cubes.clear();
    }

    /** Orbe qui grossit sur place puis disparait (explosion). */
    public static void explode(JavaPlugin plugin, Location at, BlockData core, BlockData shell,
                               float size, float toScale, int ticks) {
        Orb orb = new Orb(at, core, shell, size);
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                t++;
                if (t > ticks) {
                    orb.remove();
                    cancel();
                    return;
                }
                orb.update(at, 1f + (toScale - 1f) * t / ticks);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
}
