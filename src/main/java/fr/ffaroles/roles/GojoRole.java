package fr.ffaroles.roles;

import fr.ffaroles.FFARolesPlugin;
import fr.ffaroles.AuraSpec;
import fr.ffaroles.Role;
import fr.ffaroles.fx.Fx;
import fr.ffaroles.fx.Orb;
import fr.ffaroles.fx.Projectiles;
import fr.ffaroles.fx.Ring;
import fr.ffaroles.fx.Shapes;
import fr.ffaroles.util.Announce;
import fr.ffaroles.util.Targets;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class GojoRole extends Role {

    private static final Particle.DustOptions RED = Fx.dust(255, 50, 50, 1.4f);
    private static final Particle.DustOptions BLUE = Fx.dust(70, 130, 255, 1.4f);
    private static final Particle.DustOptions VIOLET = Fx.dust(180, 70, 255, 1.8f);

    private static final BlockData RED_CORE = Material.RED_CONCRETE.createBlockData();
    private static final BlockData RED_SHELL = Material.RED_STAINED_GLASS.createBlockData();
    private static final BlockData BLUE_CORE = Material.BLUE_CONCRETE.createBlockData();
    private static final BlockData BLUE_SHELL = Material.LIGHT_BLUE_STAINED_GLASS.createBlockData();
    private static final BlockData PURPLE_CORE = Material.PURPLE_CONCRETE.createBlockData();
    private static final BlockData PURPLE_SHELL = Material.PURPLE_STAINED_GLASS.createBlockData();

    public GojoRole(FFARolesPlugin plugin) {
        super(plugin, "gojo", "Gojo", "Jujutsu Kaisen", NamedTextColor.AQUA, Material.ENDER_EYE,
                "Rouge", 8, "Bleu", 12, "Violet",
                "Infini : degats de projectiles reduits de moitie");
        describe("Lance une orbe rouge qui explose au contact et repousse tous les ennemis autour.",
                "Crée un trou noir à l'endroit visé : il attire et blesse les ennemis pendant 3 secondes.",
                "Fusionne Rouge et Bleu en une orbe géante qui traverse tout et inflige de gros dégâts.");
    }

    // ---------- Rouge : grosse orbe 3D qui explose avec une onde de choc ----------
    @Override
    public boolean ability1(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().clone();
        Location start = eye.clone().add(dir.clone().multiply(1.6));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1f, 0.6f);
        Orb orb = new Orb(start, RED_CORE, RED_SHELL, 1.3f);
        Projectiles.launch(plugin, p, start, dir, 1.3, 30, 1.5,
                Material.AIR.createBlockData(), new Vector3f(0.1f), false,
                loc -> {
                    orb.update(loc, 1f);
                    Fx.sphere(loc, 1.2, 14, Particle.DUST, RED);
                },
                (loc, hit) -> {
                    orb.remove();
                    explodeRed(p, loc);
                });
        return true;
    }

    private void explodeRed(Player owner, Location loc) {
        World w = loc.getWorld();
        w.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1.2f);
        Orb.explode(plugin, loc, RED_CORE, RED_SHELL, 1.3f, 4.5f, 7);
        Shapes.shockwave(plugin, loc, 5.5, 12, RED_CORE, 0.5f, 8);
        Fx.sphere(loc, 4.0, 90, Particle.DUST, RED);
        w.spawnParticle(Particle.EXPLOSION, loc, 1);
        for (LivingEntity target : Targets.near(owner, loc, 5.0)) {
            Vector push = target.getLocation().toVector().subtract(loc.toVector());
            if (push.lengthSquared() < 0.01) {
                push = new Vector(0, 1, 0);
            }
            push.normalize().multiply(1.7);
            push.setY(0.6);
            target.setVelocity(push);
            Targets.hurt(owner, target, 6.0);
        }
    }

    // ---------- Bleu : trou noir 3D avec deux anneaux d'accretion qui tournent ----------
    @Override
    public boolean ability2(Player p) {
        Location center = Targets.aimPoint(p, 12).add(0, 1.2, 0);
        World w = center.getWorld();
        w.playSound(center, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.8f);
        Orb orb = new Orb(center, BLUE_CORE, BLUE_SHELL, 2.0f);
        Ring ringA = new Ring(center, BLUE_CORE, new Vector3f(0.4f), 12);
        Ring ringB = new Ring(center, Material.LIGHT_BLUE_CONCRETE.createBlockData(), new Vector3f(0.3f), 10);

        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                t++;
                if (t > 70) {
                    orb.remove();
                    ringA.remove();
                    ringB.remove();
                    Shapes.shockwave(plugin, center, 4.0, 10, BLUE_CORE, 0.4f, 6);
                    cancel();
                    return;
                }
                orb.update(center, 1f + 0.1f * (float) Math.sin(t * 0.4));
                ringA.update(center, 3.4, t * 0.25, new Vector(1, 0, 0), new Vector(0, 0, 1));
                double tilt = t * 0.12;
                ringB.update(center, 2.6, -t * 0.3,
                        new Vector(Math.cos(tilt), 0, Math.sin(tilt)), new Vector(0, 1, 0));

                for (LivingEntity target : Targets.near(p, center, 8)) {
                    Vector pull = center.toVector().subtract(target.getBoundingBox().getCenter());
                    double len = pull.length();
                    if (len > 0.3) {
                        target.setVelocity(target.getVelocity().multiply(0.4).add(pull.multiply(0.5 / len)));
                    }
                    if (t % 10 == 0) {
                        Targets.hurt(p, target, 2.0);
                    }
                }
                for (int arm = 0; arm < 3; arm++) {
                    for (double r = 7.0; r > 1.0; r -= 1.5) {
                        double ang = t * 0.5 + arm * (2 * Math.PI / 3) + r * 0.8;
                        Location l = center.clone().add(Math.cos(ang) * r, Math.sin(ang * 0.5) * r * 0.25, Math.sin(ang) * r);
                        Fx.p(l, Particle.DUST, 1, 0.0, BLUE);
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
        return true;
    }

    // ---------- Violet : fusion des deux orbes puis gigantesque orbe qui traverse tout ----------
    @Override
    public void ultimate(Player p) {
        Announce.ultimate(p, getName(), NamedTextColor.AQUA, "VIOLET", "Rouge et Bleu fusionnent");
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1.5f, 0.8f);
        Orb red = new Orb(p.getEyeLocation(), RED_CORE, RED_SHELL, 0.9f);
        Orb blue = new Orb(p.getEyeLocation(), BLUE_CORE, BLUE_SHELL, 0.9f);

        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead()) {
                    red.remove();
                    blue.remove();
                    cancel();
                    return;
                }
                t++;
                Location eye = p.getEyeLocation();
                Vector fwd = eye.getDirection();
                Vector right = fwd.clone().crossProduct(new Vector(0, 1, 0));
                if (right.lengthSquared() < 0.001) {
                    right = new Vector(1, 0, 0);
                }
                right.normalize();
                Vector up = right.clone().crossProduct(fwd).normalize();

                Location front = eye.clone().add(fwd.clone().multiply(2.5));
                double radius = 2.0 * (1.0 - t / 20.0);
                double ang = t * 0.6;
                Vector off = right.clone().multiply(Math.cos(ang) * radius).add(up.clone().multiply(Math.sin(ang) * radius));
                Location redPos = front.clone().add(off);
                Location bluePos = front.clone().subtract(off);
                red.update(redPos, 1f + t * 0.03f);
                blue.update(bluePos, 1f + t * 0.03f);
                Fx.p(redPos, Particle.DUST, 3, 0.1, RED);
                Fx.p(bluePos, Particle.DUST, 3, 0.1, BLUE);

                if (t >= 20) {
                    red.remove();
                    blue.remove();
                    cancel();
                    fireViolet(p);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void fireViolet(Player p) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().clone();
        World w = eye.getWorld();
        w.playSound(eye, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.6f);
        w.playSound(eye, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.2f, 1.4f);
        Set<UUID> hit = new HashSet<>();
        Orb head = new Orb(eye.clone().add(dir.clone().multiply(1.5)), PURPLE_CORE, PURPLE_SHELL, 3.0f);

        new BukkitRunnable() {
            double d = 1.5;
            Location last = eye.clone();

            @Override
            public void run() {
                for (int i = 0; i < 5; i++) {
                    Location l = eye.clone().add(dir.clone().multiply(d));
                    boolean blocked = !l.getBlock().isPassable();
                    if (blocked || d > 34) {
                        finish(blocked ? last : l);
                        return;
                    }
                    last = l;
                    Fx.sphere(l, 1.8, 14, Particle.DUST, VIOLET);
                    Fx.p(l, Particle.END_ROD, 2, 0.4, null);
                    if (((int) d) % 4 == 0) {
                        Shapes.discRing(plugin, l, dir, 3.2, 10, PURPLE_CORE, 0.4f, 7);
                    }
                    for (LivingEntity target : Targets.near(p, l, 2.4)) {
                        if (hit.add(target.getUniqueId())) {
                            Targets.hurt(p, target, 14.0);
                            Vector push = dir.clone().multiply(1.2);
                            push.setY(0.4);
                            target.setVelocity(push);
                        }
                    }
                    d += 1.0;
                }
                head.update(last, 1f);
            }

            private void finish(Location at) {
                cancel();
                head.remove();
                Orb.explode(plugin, at, PURPLE_CORE, PURPLE_SHELL, 3.0f, 3f, 8);
                Shapes.shockwave(plugin, at, 7.0, 14, PURPLE_CORE, 0.6f, 9);
                Fx.sphere(at, 5.0, 100, Particle.DUST, VIOLET);
                at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.7f);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ---------- Passif : Infini ----------
    @Override
    public void onDamaged(Player victim, EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.PROJECTILE) {
            event.setDamage(event.getDamage() * 0.5);
        }
    }

    // ---------- Effets 3D permanents et sur coups ----------
    private static final java.util.List<AuraSpec> AURAS = java.util.List.of(
            new AuraSpec(Material.LIGHT_BLUE_CONCRETE, new Vector3f(0.2f), 6, 1.25, 0.22, 1.1),
            new AuraSpec(Material.RED_CONCRETE, new Vector3f(0.28f), 3, 0.8, -0.35, 1.7),
            new AuraSpec(Material.PURPLE_CONCRETE, new Vector3f(0.28f), 3, 0.8, 0.35, 0.5));

    @Override
    public java.util.List<AuraSpec> auras() {
        return AURAS;
    }

    @Override
    public void onHit(Player attacker, LivingEntity victim) {
        Location c = victim.getBoundingBox().getCenter().toLocation(victim.getWorld());
        Orb.explode(plugin, c, BLUE_CORE, BLUE_SHELL, 0.4f, 2.6f, 5);
        Shapes.discRing(plugin, c, new Vector(0, 1, 0), 1.8, 8, BLUE_CORE, 0.18f, 5);
    }

    @Override
    public void onKill(Player killer, Player victim) {
        super.onKill(killer, victim);
        Location c = victim.getLocation().add(0, 1, 0);
        Orb.explode(plugin, c, PURPLE_CORE, PURPLE_SHELL, 0.8f, 5f, 8);
        Shapes.shockwave(plugin, c, 4.5, 12, PURPLE_CORE, 0.4f, 8);
    }
}
