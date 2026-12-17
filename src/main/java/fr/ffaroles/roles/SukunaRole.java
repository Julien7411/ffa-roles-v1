package fr.ffaroles.roles;

import fr.ffaroles.FFARolesPlugin;
import fr.ffaroles.AuraSpec;
import fr.ffaroles.Role;
import fr.ffaroles.fx.Fx;
import fr.ffaroles.fx.Ring;
import fr.ffaroles.fx.Shapes;
import fr.ffaroles.util.Announce;
import fr.ffaroles.util.Targets;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class SukunaRole extends Role {

    private static final Particle.DustOptions DARK_RED = Fx.dust(150, 10, 20, 1.5f);
    private static final BlockData WHITE = Material.WHITE_CONCRETE.createBlockData();
    private static final BlockData BLACK = Material.BLACKSTONE.createBlockData();
    private static final BlockData CRIMSON = Material.RED_NETHER_BRICKS.createBlockData();

    public SukunaRole(FFARolesPlugin plugin) {
        super(plugin, "sukuna", "Sukuna", "Jujutsu Kaisen", NamedTextColor.DARK_RED, Material.BONE,
                "Demantelement", 6, "Fendre", 10, "Sanctuaire",
                "Roi des fleaux : recupere 3 coeurs a chaque kill");
        describe("Rafale de 5 grandes entailles qui tranchent tout sur leur passage.",
                "Dash tranchant vers l'avant qui blesse tous les ennemis traversés.",
                "Extension du territoire : un temple géant blesse tous les ennemis proches pendant 7 secondes.");
    }

    // ---------- Demantelement : rafale de 5 grandes entailles en X ----------
    @Override
    public boolean ability1(Player p) {
        for (int i = 0; i < 5; i++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> slash(p), i * 2L);
        }
        return true;
    }

    private void slash(Player p) {
        if (!p.isOnline() || p.isDead()) {
            return;
        }
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().clone().rotateAroundY(Math.toRadians(r.nextDouble(-14, 14)));
        dir.setY(dir.getY() + r.nextDouble(-0.12, 0.12));
        dir.normalize();

        World w = eye.getWorld();
        w.playSound(eye, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.7f + (float) r.nextDouble(0.5));
        Set<UUID> hit = new HashSet<>();
        double reach = 14.0;
        for (double d = 1.0; d <= 14.0; d += 0.6) {
            Location l = eye.clone().add(dir.clone().multiply(d));
            if (!l.getBlock().isPassable()) {
                reach = d;
                break;
            }
            Fx.p(l, Particle.DUST, 1, 0.05, DARK_RED);
            Fx.p(l, Particle.CRIT, 1, 0.05, null);
            for (LivingEntity target : Targets.near(p, l, 1.4)) {
                if (hit.add(target.getUniqueId())) {
                    Targets.hurt(p, target, 3.5);
                    Vector push = dir.clone().multiply(0.5);
                    push.setY(0.2);
                    target.setVelocity(push);
                }
            }
        }

        // grande croix de lames 3D au milieu de la trajectoire + petite a l'impact
        Location mid = eye.clone().add(dir.clone().multiply(Math.min(reach, 7.0)));
        mid.setDirection(dir);
        Shapes.cross(plugin, mid, WHITE, 6.5f, 3.2f, 5);
        Location end = eye.clone().add(dir.clone().multiply(reach));
        end.setDirection(dir);
        Shapes.cross(plugin, end, WHITE, 3.0f, 2.0f, 4);
    }

    // ---------- Fendre : dash tranchant qui laisse une traine de lames ----------
    @Override
    public boolean ability2(Player p) {
        World w = p.getWorld();
        w.playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.2f, 0.5f);
        Vector dir = p.getLocation().getDirection().clone();
        dir.setY(Math.max(-0.3, Math.min(dir.getY(), 0.35)));
        dir.normalize();
        Vector velocity = dir.clone().multiply(1.9);
        velocity.setY(velocity.getY() + 0.12);
        Set<UUID> hit = new HashSet<>();

        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                t++;
                if (t > 6 || !p.isOnline() || p.isDead()) {
                    if (p.isOnline()) {
                        Shapes.shockwave(plugin, p.getLocation().add(0, 1, 0), 4.0, 10, WHITE, 0.35f, 6);
                    }
                    cancel();
                    return;
                }
                p.setVelocity(velocity);
                p.setFallDistance(0f);
                Location body = p.getLocation().add(0, 1.0, 0);
                Fx.sphere(body, 1.3, 16, Particle.DUST, DARK_RED);
                Fx.p(body, Particle.SWEEP_ATTACK, 1, 0.4, null);

                Location bladeLoc = body.clone();
                bladeLoc.setDirection(dir);
                Shapes.cross(plugin, bladeLoc, WHITE, 3.5f, 3.0f, 5);

                for (LivingEntity target : Targets.near(p, body, 2.2)) {
                    if (hit.add(target.getUniqueId())) {
                        Targets.hurt(p, target, 5.0);
                        Vector push = dir.clone().multiply(1.0);
                        push.setY(0.35);
                        target.setVelocity(push);
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
        return true;
    }

    // ---------- Sanctuaire malefique : temple rouge geant, lames dans le ciel, taches rouges ----------
    private static final Particle.DustOptions SPLAT_RED = Fx.dust(120, 0, 12, 3.6f);
    private static final Particle.DustOptions SPLAT_DARK = Fx.dust(45, 0, 6, 3.0f);
    private static final BlockData RED = Material.RED_CONCRETE.createBlockData();
    private static final BlockData BRICKS = Material.RED_NETHER_BRICKS.createBlockData();
    private static final BlockData BLACK_C = Material.BLACK_CONCRETE.createBlockData();
    private static final BlockData GRAY_C = Material.GRAY_CONCRETE.createBlockData();

    private record SkyBlade(BlockDisplay black, BlockDisplay gray, double phase, double radius, double height, float tilt) { }

    private BlockDisplay grow(List<BlockDisplay> parts, Location c, double dx, double dy, double dz,
                              BlockData data, Vector3f size, Quaternionf rot, int ticks) {
        BlockDisplay d = Fx.block(c.clone().add(dx, dy, dz), data, new Vector3f(0.05f), rot);
        Fx.animate(plugin, d, size, rot, ticks);
        parts.add(d);
        return d;
    }

    @Override
    public void ultimate(Player p) {
        Announce.ultimate(p, getName(), NamedTextColor.DARK_RED, "EXTENSION DU TERRITOIRE", "SANCTUAIRE MALÉFIQUE");
        Location c = p.getLocation().clone();
        World w = c.getWorld();
        w.playSound(c, Sound.ENTITY_WITHER_SPAWN, 1.5f, 0.6f);
        w.playSound(c, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 0.6f);
        Shapes.shockwave(plugin, c.clone().add(0, 1, 0), 13.0, 18, BLACK_C, 0.7f, 14);

        List<BlockDisplay> parts = new ArrayList<>();
        Quaternionf none = new Quaternionf();

        // sol rouge + bordure rouge vif
        grow(parts, c, 0, 0.1, 0, BRICKS, new Vector3f(24f, 0.2f, 24f), none, 10);
        grow(parts, c, 12, 0.35, 0, RED, new Vector3f(0.4f, 0.5f, 24.8f), none, 10);
        grow(parts, c, -12, 0.35, 0, RED, new Vector3f(0.4f, 0.5f, 24.8f), none, 10);
        grow(parts, c, 0, 0.35, 12, RED, new Vector3f(24.8f, 0.5f, 0.4f), none, 10);
        grow(parts, c, 0, 0.35, -12, RED, new Vector3f(24.8f, 0.5f, 0.4f), none, 10);

        // 4 piliers noirs
        double[][] corners = {{7, 7}, {-7, 7}, {7, -7}, {-7, -7}};
        for (double[] k : corners) {
            grow(parts, c, k[0], 4.0, k[1], BLACK, new Vector3f(1.2f, 8.0f, 1.2f), none, 14);
        }

        // grand toit rouge en pente (deux pans)
        float theta = 0.62f;
        float len = 10f;
        double baseY = 8.0;
        double halfRise = (len / 2.0) * Math.sin(theta);
        double halfRun = (len / 2.0) * Math.cos(theta);
        grow(parts, c, 0, baseY + halfRise, halfRun, RED, new Vector3f(17f, 0.5f, len),
                new Quaternionf().rotateX(theta), 16);
        grow(parts, c, 0, baseY + halfRise, -halfRun, RED, new Vector3f(17f, 0.5f, len),
                new Quaternionf().rotateX(-theta), 16);
        grow(parts, c, 0, baseY + len * Math.sin(theta) + 0.1, 0, BLACK_C, new Vector3f(18f, 0.5f, 0.7f), none, 16);

        // lames geantes noires et grises qui tournent dans le ciel
        List<SkyBlade> blades = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            double phase = i * Math.PI / 3;
            double height = 13 + (i % 2) * 5;
            Location at = c.clone().add(Math.cos(phase) * 16, height, Math.sin(phase) * 16);
            BlockDisplay black = Fx.block(at, BLACK_C, new Vector3f(0.3f, 0.9f, 30f), none);
            BlockDisplay gray = Fx.block(at, GRAY_C, new Vector3f(0.3f, 0.6f, 30f), none);
            blades.add(new SkyBlade(black, gray, phase, 16, height, 0.12f * (i % 3 - 1)));
        }

        Ring floor = new Ring(c, WHITE, new Vector3f(0.3f), 24);

        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                t++;
                if (t > 140 || !p.isOnline()) {
                    for (BlockDisplay d : parts) {
                        Fx.remove(d);
                    }
                    for (SkyBlade b : blades) {
                        Fx.remove(b.black());
                        Fx.remove(b.gray());
                    }
                    floor.remove();
                    Shapes.shockwave(plugin, c.clone().add(0, 1, 0), 13.0, 18, RED, 0.6f, 12);
                    w.playSound(c, Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.6f);
                    cancel();
                    return;
                }
                floor.update(c.clone().add(0, 0.5, 0), 10.5, t * 0.05, new Vector(1, 0, 0), new Vector(0, 0, 1));

                // lames du ciel : orbite lente autour du sanctuaire
                if (t % 2 == 0) {
                    for (SkyBlade b : blades) {
                        double a = b.phase() + t * 0.012;
                        Location at = c.clone().add(Math.cos(a) * b.radius(), b.height(), Math.sin(a) * b.radius());
                        Quaternionf rot = new Quaternionf().rotateY((float) -a).rotateX(b.tilt());
                        b.black().teleport(at);
                        b.gray().teleport(at);
                        b.black().setInterpolationDelay(0);
                        b.black().setInterpolationDuration(2);
                        b.black().setTransformation(Fx.placed(new Vector3f(0.3f, 0.9f, 30f), rot, new Vector3f(0f, 0.2f, 0f)));
                        b.gray().setInterpolationDelay(0);
                        b.gray().setInterpolationDuration(2);
                        b.gray().setTransformation(Fx.placed(new Vector3f(0.3f, 0.6f, 30f), rot, new Vector3f(0f, -0.35f, 0f)));
                    }
                }

                ThreadLocalRandom r = ThreadLocalRandom.current();
                // grosses taches rouges pixelisees
                for (int i = 0; i < 7; i++) {
                    double ang = r.nextDouble(Math.PI * 2);
                    double rad = Math.sqrt(r.nextDouble()) * 12.0;
                    Location l = c.clone().add(Math.cos(ang) * rad, r.nextDouble(0.5, 9.0), Math.sin(ang) * rad);
                    Fx.p(l, Particle.DUST, 1, 0.0, i % 3 == 0 ? SPLAT_DARK : SPLAT_RED);
                }
                // grandes croix de lames
                if (t % 3 == 0) {
                    double ang = r.nextDouble(Math.PI * 2);
                    double rad = Math.sqrt(r.nextDouble()) * 10.0;
                    Location s = c.clone().add(Math.cos(ang) * rad, r.nextDouble(0.5, 5.0), Math.sin(ang) * rad);
                    Vector dir = new Vector(r.nextDouble(-1, 1), r.nextDouble(-0.6, 0.6), r.nextDouble(-1, 1));
                    if (dir.lengthSquared() < 0.01) {
                        dir = new Vector(1, 0, 0);
                    }
                    dir.normalize();
                    s.setDirection(dir);
                    Shapes.cross(plugin, s, WHITE, 8.0f, 4.0f, 4);
                    Fx.p(s, Particle.SWEEP_ATTACK, 1, 0.0, null);
                }
                if (t % 8 == 0) {
                    for (LivingEntity target : Targets.near(p, c, 12)) {
                        Targets.hurt(p, target, 3.5);
                        Fx.p(target.getBoundingBox().getCenter().toLocation(w), Particle.CRIT, 14, 0.4, null);
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ---------- Passif : soin a chaque kill ----------
    @Override
    public void onKill(Player killer) {
        AttributeInstance max = killer.getAttribute(Attribute.MAX_HEALTH);
        double maxHealth = max != null ? max.getValue() : 20.0;
        killer.setHealth(Math.min(maxHealth, killer.getHealth() + 6.0));
    }

    // ---------- Effets 3D permanents et sur coups ----------
    private static final java.util.List<AuraSpec> AURAS = java.util.List.of(
            new AuraSpec(Material.WHITE_CONCRETE, new Vector3f(0.07f, 0.9f, 0.07f), 4, 1.4, 0.2, 1.0),
            new AuraSpec(Material.BLACK_CONCRETE, new Vector3f(0.22f), 6, 1.0, -0.3, 0.3));

    @Override
    public java.util.List<AuraSpec> auras() {
        return AURAS;
    }

    @Override
    public void onHit(Player attacker, LivingEntity victim) {
        Location c = victim.getBoundingBox().getCenter().toLocation(victim.getWorld());
        Location s = c.clone();
        s.setDirection(attacker.getEyeLocation().getDirection());
        Shapes.cross(plugin, s, WHITE, 3.0f, 1.8f, 4);
        Fx.p(c, Particle.CRIT, 10, 0.3, null);
    }

    @Override
    public void onKill(Player killer, Player victim) {
        super.onKill(killer, victim);
        Location c = victim.getLocation().add(0, 1, 0);
        Shapes.shockwave(plugin, c, 4.5, 12, RED, 0.45f, 8);
        for (int i = 0; i < 3; i++) {
            Location s = c.clone();
            s.setDirection(new Vector(Math.cos(i * 2.1), 0.3 * i - 0.3, Math.sin(i * 2.1)));
            Shapes.cross(plugin, s, WHITE, 6.0f, 3.0f, 5);
        }
    }
}
