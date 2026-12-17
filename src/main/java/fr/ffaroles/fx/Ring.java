package fr.ffaroles.fx;

import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Anneau 3D de petits blocs qui tourne autour d'un centre (accretion, halo, bouclier de lames...). */
public final class Ring {

    private final List<BlockDisplay> cubes = new ArrayList<>();

    public Ring(Location at, BlockData data, Vector3f cubeSize, int count) {
        for (int i = 0; i < count; i++) {
            cubes.add(Fx.block(at, data, cubeSize, new Quaternionf()));
        }
    }

    /** u et v : deux vecteurs perpendiculaires qui definissent le plan de l'anneau. */
    public void update(Location center, double radius, double phase, Vector u, Vector v) {
        int n = cubes.size();
        for (int i = 0; i < n; i++) {
            double a = phase + 2.0 * Math.PI * i / n;
            Location l = center.clone()
                    .add(u.clone().multiply(Math.cos(a) * radius))
                    .add(v.clone().multiply(Math.sin(a) * radius));
            cubes.get(i).teleport(l);
        }
    }

    public void remove() {
        for (BlockDisplay display : cubes) {
            Fx.remove(display);
        }
        cubes.clear();
    }
}
