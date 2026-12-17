package fr.ffaroles.util;

import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/** Recherche de cibles et utilitaires de visee. */
public final class Targets {

    private Targets() { }

    private static boolean valid(Entity owner, Entity e) {
        if (e == owner) {
            return false;
        }
        if (!(e instanceof LivingEntity living)) {
            return false;
        }
        if (living.isDead() || e instanceof ArmorStand) {
            return false;
        }
        if (e instanceof Player other) {
            GameMode mode = other.getGameMode();
            return mode != GameMode.SPECTATOR && mode != GameMode.CREATIVE;
        }
        return true;
    }

    /** Distance entre un point et la boite de collision de l'entite (0 si dedans). */
    public static double distance(Location c, LivingEntity e) {
        BoundingBox b = e.getBoundingBox();
        double dx = Math.max(Math.max(b.getMinX() - c.getX(), 0.0), c.getX() - b.getMaxX());
        double dy = Math.max(Math.max(b.getMinY() - c.getY(), 0.0), c.getY() - b.getMaxY());
        double dz = Math.max(Math.max(b.getMinZ() - c.getZ(), 0.0), c.getZ() - b.getMaxZ());
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static List<LivingEntity> near(Entity owner, Location c, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : c.getWorld().getNearbyEntities(c, radius + 1, radius + 1, radius + 1)) {
            if (!valid(owner, e)) {
                continue;
            }
            LivingEntity living = (LivingEntity) e;
            if (distance(c, living) <= radius) {
                out.add(living);
            }
        }
        return out;
    }

    public static LivingEntity nearest(Entity owner, Location c, double radius) {
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity e : near(owner, c, radius)) {
            double d = distance(c, e);
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }

    /** Degats de competence : ignore les frames d'invulnerabilite pour que le coup compte toujours. */
    public static void hurt(Player owner, LivingEntity target, double amount) {
        target.setNoDamageTicks(0);
        target.damage(amount, owner);
    }

    /** Point vise par le joueur (premier bloc touche, ou point a "max" blocs). */
    public static Location aimPoint(Player player, double max) {
        Location eye = player.getEyeLocation();
        RayTraceResult result = player.getWorld().rayTraceBlocks(eye, eye.getDirection(), max,
                FluidCollisionMode.NEVER, true);
        if (result != null && result.getHitPosition() != null) {
            return result.getHitPosition().toLocation(player.getWorld());
        }
        return eye.clone().add(eye.getDirection().multiply(max));
    }

    public static double groundY(Location l) {
        RayTraceResult result = l.getWorld().rayTraceBlocks(l.clone().add(0, 3, 0), new Vector(0, -1, 0), 10,
                FluidCollisionMode.NEVER, true);
        if (result != null && result.getHitPosition() != null) {
            return result.getHitPosition().getY();
        }
        return l.getY();
    }

    /** Direction horizontale "devant" le joueur (jamais nulle). */
    public static Vector flatForward(Player player) {
        double yaw = Math.toRadians(player.getLocation().getYaw());
        return new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** Direction horizontale "a droite" du joueur. */
    public static Vector flatRight(Player player) {
        double yaw = Math.toRadians(player.getLocation().getYaw());
        return new Vector(-Math.cos(yaw), 0, -Math.sin(yaw));
    }
}
