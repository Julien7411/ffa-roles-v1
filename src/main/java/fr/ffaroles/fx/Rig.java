package fr.ffaroles.fx;

import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Un "modele" 3D fait de plusieurs blocs qui bougent et tournent ensemble (chien d'ombre, Mahoraga...). */
public final class Rig {

    private record Part(BlockDisplay display, Vector offset) { }

    private final List<Part> parts = new ArrayList<>();

    /** offset : position de la piece par rapport aux pieds (x = cote, y = hauteur, z = devant). */
    public Rig add(Location at, BlockData data, Vector3f size, Vector offset) {
        parts.add(new Part(Fx.block(at, data, size, new Quaternionf()), offset.clone()));
        return this;
    }

    /** Place tout le modele : base = position des pieds, orientation = yaw de base. */
    public void move(Location base) {
        double yaw = Math.toRadians(base.getYaw());
        for (Part part : parts) {
            Vector off = part.offset().clone().rotateAroundY(-yaw);
            Location l = base.clone().add(off);
            l.setYaw(base.getYaw());
            l.setPitch(0f);
            part.display().teleport(l);
        }
    }

    public void remove() {
        for (Part part : parts) {
            Fx.remove(part.display());
        }
        parts.clear();
    }
}
