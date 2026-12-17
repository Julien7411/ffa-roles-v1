package fr.ffaroles.fx;

import fr.ffaroles.util.Targets;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Projectile 3D : un bloc qui vole droit, touche un joueur/mob ou un mur, puis appelle onEnd. */
public final class Projectiles {

    private Projectiles() { }

    /**
     * @param trail appele a chaque tick avec la position (particules...)
     * @param onEnd appele a la fin (cible touchee ou null si mur / fin de portee)
     */
    public static void launch(JavaPlugin plugin, Player owner, Location start, Vector dir, double speed, int maxTicks,
                              double radius, BlockData data, Vector3f size, boolean spin,
                              Consumer<Location> trail, BiConsumer<Location, LivingEntity> onEnd) {
        Vector velocity = dir.clone().normalize().multiply(speed);
        Location pos = start.clone();
        pos.setDirection(velocity);
        BlockDisplay core = Fx.block(pos, data, size, new Quaternionf());
        int sub = Math.max(1, (int) Math.ceil(speed / 0.5));
        Vector step = velocity.clone().multiply(1.0 / sub);

        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                t++;
                for (int i = 0; i < sub; i++) {
                    pos.add(step);
                    if (!pos.getBlock().isPassable()) {
                        pos.subtract(step);
                        finish(null);
                        return;
                    }
                    List<LivingEntity> hit = Targets.near(owner, pos, radius);
                    if (!hit.isEmpty()) {
                        finish(hit.get(0));
                        return;
                    }
                }
                core.teleport(pos);
                if (spin) {
                    Fx.spin(core, size, new Quaternionf().rotateXYZ(t * 0.5f, t * 0.35f, 0f), 1);
                }
                if (trail != null) {
                    trail.accept(pos.clone());
                }
                if (t >= maxTicks) {
                    finish(null);
                }
            }

            private void finish(LivingEntity target) {
                cancel();
                Fx.remove(core);
                if (onEnd != null) {
                    onEnd.accept(pos.clone(), target);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
}
