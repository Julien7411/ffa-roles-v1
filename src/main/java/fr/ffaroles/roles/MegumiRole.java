package fr.ffaroles.roles;

import fr.ffaroles.FFARolesPlugin;
import fr.ffaroles.AuraSpec;
import fr.ffaroles.Role;
import fr.ffaroles.fx.Fx;
import fr.ffaroles.fx.Ring;
import fr.ffaroles.fx.Rig;
import fr.ffaroles.fx.Shapes;
import fr.ffaroles.util.Announce;
import fr.ffaroles.util.Targets;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.concurrent.ThreadLocalRandom;

public final class MegumiRole extends Role {

    private static final Particle.DustOptions SHADOW = Fx.dust(15, 15, 25, 1.6f);
    private static final BlockData BLACK = Material.BLACK_CONCRETE.createBlockData();
    private static final BlockData WHITE = Material.WHITE_CONCRETE.createBlockData();
    private static final BlockData IRON = Material.IRON_BLOCK.createBlockData();
    private static final float S = 1.35f;

    public MegumiRole(FFARolesPlugin plugin) {
        super(plugin, "megumi", "Megumi", "Jujutsu Kaisen", NamedTextColor.DARK_GRAY, Material.INK_SAC,
                "Chiens d'ombre", 9, "Ombre", 14, "Mahoraga", "");
        describe("Invoque 2 chiens d'ombre qui poursuivent l'ennemi le plus proche.",
                "Te téléporte derrière l'ennemi le plus proche et ralentit ceux qui sont autour.",
                "Invoque Mahoraga, un géant qui se bat pour toi pendant 10 secondes.");
    }

    private static Rig buildDog(Location pos) {
        BlockData red = Material.RED_CONCRETE.createBlockData();
        Rig rig = new Rig();
        rig.add(pos, BLACK, new Vector3f(0.55f, 0.5f, 1.2f), new Vector(0, 0, 0));
        rig.add(pos, BLACK, new Vector3f(0.45f, 0.42f, 0.45f), new Vector(0, 0.2, 0.8));
        rig.add(pos, BLACK, new Vector3f(0.25f, 0.2f, 0.3f), new Vector(0, 0.12, 1.1));
        rig.add(pos, BLACK, new Vector3f(0.12f, 0.25f, 0.1f), new Vector(0.16, 0.55, 0.75));
        rig.add(pos, BLACK, new Vector3f(0.12f, 0.25f, 0.1f), new Vector(-0.16, 0.55, 0.75));
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                rig.add(pos, BLACK, new Vector3f(0.15f, 0.4f, 0.15f), new Vector(0.2 * sx, -0.4, 0.4 * sz));
            }
        }
        rig.add(pos, BLACK, new Vector3f(0.12f, 0.12f, 0.55f), new Vector(0, 0.3, -0.85));
        rig.add(pos, red, new Vector3f(0.08f), new Vector(0.12, 0.3, 1.03));
        rig.add(pos, red, new Vector3f(0.08f), new Vector(-0.12, 0.3, 1.03));
        return rig;
    }

    // ---------- Chiens d'ombre : deux chiens 3D detailles qui poursuivent l'ennemi ----------
    @Override
    public boolean ability1(Player p) {
        Location base = p.getLocation().clone().add(0, 0.8, 0);
        Vector forward = p.getEyeLocation().getDirection().clone();
        Vector right = Targets.flatRight(p);
        LivingEntity target = Targets.nearest(p, p.getLocation(), 25);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WOLF_GROWL, 1.2f, 0.6f);
        spawnDog(p, base.clone().add(right.clone().multiply(1.2)).add(forward.clone().multiply(0.8)), forward, target);
        spawnDog(p, base.clone().add(right.clone().multiply(-1.2)).add(forward.clone().multiply(0.8)), forward, target);
        return true;
    }

    private void spawnDog(Player owner, Location start, Vector initialDir, LivingEntity target) {
        Location pos = start.clone();
        pos.setDirection(initialDir);
        Rig rig = buildDog(pos);
        Vector velocity = initialDir.clone().normalize().multiply(0.9);

        new BukkitRunnable() {
            int t = 0;
            Vector vel = velocity;

            @Override
            public void run() {
                t++;
                boolean alive = target != null && target.isValid() && !target.isDead();
                Vector desired = vel.clone();
                if (alive) {
                    desired = target.getBoundingBox().getCenter().subtract(pos.toVector());
                    if (desired.lengthSquared() < 1e-6) {
                        desired = vel.clone();
                    }
                }
                desired.normalize().multiply(0.9);
                vel = vel.clone().multiply(0.6).add(desired.multiply(0.4));
                if (vel.lengthSquared() < 1e-6) {
                    vel = desired.clone();
                }
                vel.normalize().multiply(0.9);
                pos.add(vel);
                pos.setDirection(vel);
                rig.move(pos);
                Fx.p(pos, Particle.SMOKE, 2, 0.2, null);
                Fx.p(pos, Particle.DUST, 3, 0.3, SHADOW);

                boolean blocked = !pos.getBlock().isPassable();
                boolean hit = alive && Targets.distance(pos, target) < 1.3;
                if (hit) {
                    Targets.hurt(owner, target, 4.5);
                    Vector push = vel.clone().normalize().multiply(0.9);
                    push.setY(0.35);
                    target.setVelocity(push);
                    pos.getWorld().playSound(pos, Sound.ENTITY_WOLF_HURT, 1f, 0.5f);
                    Shapes.shockwave(plugin, pos, 2.5, 8, BLACK, 0.3f, 6);
                    Fx.sphere(pos, 1.5, 30, Particle.DUST, SHADOW);
                }
                if (hit || blocked || t > 45) {
                    rig.remove();
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ---------- Ombre : saute derriere l'ennemi, flaque d'ombre qui ralentit ----------
    @Override
    public boolean ability2(Player p) {
        LivingEntity target = Targets.nearest(p, p.getLocation(), 25);
        if (target == null) {
            p.sendActionBar(Component.text("Aucune cible a portee", NamedTextColor.RED));
            return false;
        }
        Location from = p.getLocation().clone();
        Vector facing = target.getLocation().getDirection().clone().setY(0);
        if (facing.lengthSquared() < 1e-4) {
            facing = new Vector(0, 0, 1);
        }
        facing.normalize();
        Location dest = target.getLocation().clone().subtract(facing.multiply(1.8));
        dest.setY(target.getLocation().getY());
        if (!dest.getBlock().isPassable() || !dest.clone().add(0, 1, 0).getBlock().isPassable()) {
            dest = target.getLocation().clone();
        }
        Vector look = target.getLocation().toVector().subtract(dest.toVector());
        if (look.lengthSquared() > 1e-4) {
            dest.setDirection(look);
        }

        World w = from.getWorld();
        Shapes.pillar(plugin, from, BLACK, 1.4f, 4.0f, 5, 14);
        Fx.sphere(from.clone().add(0, 1, 0), 1.4, 30, Particle.DUST, SHADOW);
        p.teleport(dest);
        w.playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.6f);
        Shapes.pillar(plugin, dest, BLACK, 1.6f, 4.5f, 5, 16);
        Fx.sphere(dest.clone().add(0, 1, 0), 1.4, 30, Particle.DUST, SHADOW);

        Location poolCenter = dest.clone();
        poolCenter.setY(Targets.groundY(dest) + 0.03);
        BlockDisplay pool = Fx.block(poolCenter, BLACK, new Vector3f(0.1f, 0.04f, 0.1f), new Quaternionf());
        Fx.animate(plugin, pool, new Vector3f(8f, 0.04f, 8f), new Quaternionf(), 6);
        Ring edge = new Ring(poolCenter, BLACK, new Vector3f(0.5f, 0.3f, 0.5f), 20);

        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                t++;
                if (t > 40) {
                    Fx.remove(pool);
                    edge.remove();
                    cancel();
                    return;
                }
                edge.update(poolCenter.clone().add(0, 0.2, 0), 3.8, t * 0.15, new Vector(1, 0, 0), new Vector(0, 0, 1));
                if (t % 4 == 0) {
                    for (LivingEntity e : Targets.near(p, poolCenter, 4.0)) {
                        e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 2, false, false));
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
        return true;
    }

    private static void part(Rig rig, Location base, BlockData data, float sx, float sy, float sz,
                             double ox, double oy, double oz) {
        rig.add(base, data, new Vector3f(sx * S, sy * S, sz * S), new Vector(ox * S, oy * S, oz * S));
    }

    // ---------- Mahoraga : geant 3D avec roue lumineuse qui se bat pendant 10 secondes ----------
    @Override
    public void ultimate(Player p) {
        Announce.ultimate(p, getName(), NamedTextColor.DARK_GRAY, "MAHORAGA", "Le Général Divin");
        World w = p.getWorld();
        Location base = p.getLocation().clone().add(Targets.flatForward(p).multiply(3));
        base.setY(Targets.groundY(base));
        base.setYaw(p.getLocation().getYaw());
        w.playSound(base, Sound.ENTITY_IRON_GOLEM_REPAIR, 1.5f, 0.5f);
        w.playSound(base, Sound.BLOCK_BELL_RESONATE, 1.5f, 0.5f);
        Shapes.shockwave(plugin, base.clone().add(0, 1, 0), 6.0, 12, WHITE, 0.5f, 10);
        Shapes.pillar(plugin, base, WHITE, 2.0f, 8.0f, 6, 14);

        BlockData gray = Material.LIGHT_GRAY_CONCRETE.createBlockData();
        Rig rig = new Rig();
        part(rig, base, gray, 0.6f, 1.5f, 0.6f, 0.5, 0.75, 0);
        part(rig, base, gray, 0.6f, 1.5f, 0.6f, -0.5, 0.75, 0);
        part(rig, base, WHITE, 1.7f, 1.8f, 0.9f, 0, 2.4, 0);
        part(rig, base, WHITE, 0.9f, 0.9f, 0.9f, 0, 3.75, 0);
        part(rig, base, WHITE, 0.5f, 1.6f, 0.5f, 1.2, 2.5, 0);
        part(rig, base, WHITE, 0.5f, 1.6f, 0.5f, -1.2, 2.5, 0);
        part(rig, base, IRON, 0.16f, 0.16f, 3.2f, 1.2, 2.0, 1.6);
        part(rig, base, WHITE, 0.4f, 0.4f, 0.4f, 1.2, 1.6, 0.2);
        part(rig, base, WHITE, 0.4f, 0.4f, 0.4f, -1.2, 1.6, 0.2);
        rig.move(base);
        Ring halo = new Ring(base, Material.GOLD_BLOCK.createBlockData(), new Vector3f(0.3f), 8);

        Location pos = base.clone();

        new BukkitRunnable() {
            int t = 0;
            int swing = 0;

            @Override
            public void run() {
                t++;
                if (t > 200 || !p.isOnline() || p.isDead()) {
                    rig.remove();
                    halo.remove();
                    Fx.p(pos.clone().add(0, 2, 0), Particle.POOF, 40, 1.2, null);
                    Shapes.shockwave(plugin, pos.clone().add(0, 1, 0), 5.0, 10, WHITE, 0.4f, 8);
                    w.playSound(pos, Sound.BLOCK_BELL_USE, 1.5f, 0.5f);
                    cancel();
                    return;
                }
                LivingEntity target = Targets.nearest(p, pos, 14);
                Location goal = target != null ? target.getLocation() : p.getLocation();
                Vector to = goal.toVector().subtract(pos.toVector());
                to.setY(0);
                double dist = to.length();
                double stop = target != null ? 3.2 : 4.5;
                if (dist > stop) {
                    to.multiply(0.5 / dist);
                    pos.add(to);
                }
                if (dist > 0.2) {
                    pos.setDirection(goal.toVector().subtract(pos.toVector()).setY(0));
                }
                pos.setY(Targets.groundY(pos));
                rig.move(pos);

                double yaw = Math.toRadians(pos.getYaw());
                Vector right = new Vector(-Math.cos(yaw), 0, -Math.sin(yaw));
                halo.update(pos.clone().add(0, 6.6, 0), 1.2, t * 0.2, right, new Vector(0, 1, 0));

                swing--;
                if (target != null && dist < 4.8 && swing <= 0) {
                    swing = 14;
                    Vector forward = pos.getDirection().clone().setY(0);
                    if (forward.lengthSquared() < 1e-4) {
                        forward = new Vector(0, 0, 1);
                    }
                    forward.normalize();
                    Location front = pos.clone().add(forward.clone().multiply(2.4)).add(0, 2.0, 0);
                    w.playSound(front, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.5f, 0.6f);
                    Location arc = front.clone();
                    arc.setDirection(forward);
                    ThreadLocalRandom r = ThreadLocalRandom.current();
                    BlockDisplay blade = Fx.block(arc, IRON, new Vector3f(0.14f, 3.4f, 5.4f),
                            new Quaternionf().rotateZ((float) r.nextDouble(Math.PI)));
                    Fx.removeLater(plugin, blade, 4);
                    Shapes.discRing(plugin, front, forward, 3.5, 12, WHITE, 0.35f, 6);
                    Fx.p(front, Particle.SWEEP_ATTACK, 3, 1.0, null);
                    for (LivingEntity e : Targets.near(p, front, 3.8)) {
                        Targets.hurt(p, e, 8.0);
                        Vector push = forward.clone().multiply(1.2);
                        push.setY(0.5);
                        e.setVelocity(push);
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ---------- Effets 3D permanents et sur coups ----------
    private static final java.util.List<AuraSpec> AURAS = java.util.List.of(
            new AuraSpec(Material.BLACK_CONCRETE, new Vector3f(0.3f), 6, 1.2, 0.18, 0.5),
            new AuraSpec(Material.RED_CONCRETE, new Vector3f(0.12f), 3, 1.0, -0.25, 1.4));

    @Override
    public java.util.List<AuraSpec> auras() {
        return AURAS;
    }

    @Override
    public void onHit(Player attacker, LivingEntity victim) {
        Location c = victim.getBoundingBox().getCenter().toLocation(victim.getWorld());
        Shapes.discRing(plugin, c, new Vector(0, 1, 0), 1.6, 8, BLACK, 0.2f, 5);
        Fx.sphere(c, 0.9, 12, Particle.DUST, SHADOW);
    }

    @Override
    public void onKill(Player killer, Player victim) {
        super.onKill(killer, victim);
        Location c = victim.getLocation().add(0, 1, 0);
        Shapes.pillar(plugin, victim.getLocation(), BLACK, 1.6f, 5f, 5, 14);
        Shapes.shockwave(plugin, c, 4.0, 10, BLACK, 0.4f, 8);
    }
}
