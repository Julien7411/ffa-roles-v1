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
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class NobaraRole extends Role {

    private static final Particle.DustOptions ORANGE = Fx.dust(255, 140, 30, 1.4f);
    private static final BlockData IRON = Material.IRON_BLOCK.createBlockData();
    private static final BlockData ORANGE_CORE = Material.ORANGE_CONCRETE.createBlockData();
    private static final BlockData ORANGE_SHELL = Material.ORANGE_STAINED_GLASS.createBlockData();
    private static final long MARK_DURATION_MS = 7000L;

    private record Mark(UUID owner, long expires) { }

    private final Map<UUID, Mark> marks = new HashMap<>();

    public NobaraRole(FFARolesPlugin plugin) {
        super(plugin, "nobara", "Nobara", "Jujutsu Kaisen", NamedTextColor.GOLD, Material.IRON_NUGGET,
                "Clous", 5, "Resonance", 10, "Pluie de clous", "");
        describe("Lance 3 clous en éventail : ils blessent et marquent l'ennemi touché.",
                "Fait exploser tous les ennemis marqués, où qu'ils soient.",
                "Un clou géant s'abat, puis une pluie de clous tombe sur la zone visée pendant 5 secondes.");
    }

    private void mark(Player owner, LivingEntity target) {
        marks.put(target.getUniqueId(), new Mark(owner.getUniqueId(), System.currentTimeMillis() + MARK_DURATION_MS));
        target.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 140, 0, false, false));
        Location c = target.getBoundingBox().getCenter().toLocation(target.getWorld());
        Fx.sphere(c, 0.9, 16, Particle.DUST, ORANGE);
        Shapes.discRing(plugin, c, new Vector(0, 1, 0), 1.6, 8, ORANGE_CORE, 0.2f, 5);
    }

    private List<LivingEntity> marked(Player owner) {
        long now = System.currentTimeMillis();
        List<LivingEntity> out = new ArrayList<>();
        Iterator<Map.Entry<UUID, Mark>> it = marks.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Mark> entry = it.next();
            if (entry.getValue().expires() < now) {
                it.remove();
                continue;
            }
            if (!entry.getValue().owner().equals(owner.getUniqueId())) {
                continue;
            }
            Entity entity = Bukkit.getEntity(entry.getKey());
            if (entity instanceof LivingEntity living && !living.isDead()) {
                out.add(living);
            } else {
                it.remove();
            }
        }
        return out;
    }

    // ---------- Clous : 3 gros clous en eventail qui marquent l'ennemi ----------
    @Override
    public boolean ability1(Player p) {
        Location eye = p.getEyeLocation();
        p.getWorld().playSound(eye, Sound.ENTITY_ARROW_SHOOT, 1f, 1.6f);
        double[] angles = {-9, 0, 9};
        for (double angle : angles) {
            Vector dir = eye.getDirection().clone().rotateAroundY(Math.toRadians(angle));
            Location start = eye.clone().add(dir.clone().multiply(1.0));
            Projectiles.launch(plugin, p, start, dir, 1.8, 14, 1.0,
                    IRON, new Vector3f(0.16f, 0.16f, 1.4f), false,
                    loc -> Fx.p(loc, Particle.CRIT, 2, 0.05, null),
                    (loc, hit) -> {
                        Fx.p(loc, Particle.CRIT, 10, 0.3, null);
                        Shapes.shockwave(plugin, loc, 1.6, 6, IRON, 0.2f, 5);
                        if (hit != null) {
                            Targets.hurt(p, hit, 3.0);
                            mark(p, hit);
                        }
                    });
        }
        return true;
    }

    // ---------- Resonance : charge puis fait exploser tous les ennemis marques ----------
    @Override
    public boolean ability2(Player p) {
        List<LivingEntity> targets = marked(p);
        if (targets.isEmpty()) {
            p.sendActionBar(Component.text("Aucun ennemi marque", NamedTextColor.RED));
            return false;
        }
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 1f, 1.8f);
        for (LivingEntity target : targets) {
            Location start = target.getBoundingBox().getCenter().toLocation(target.getWorld());
            Fx.line(p.getEyeLocation(), start, 0.4, Particle.DUST, ORANGE);
            Orb.explode(plugin, start, ORANGE_CORE, ORANGE_SHELL, 0.8f, 1.8f, 8);
            marks.remove(target.getUniqueId());
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (target.isDead() || !target.isValid()) {
                    return;
                }
                Location l = target.getBoundingBox().getCenter().toLocation(target.getWorld());
                World w = l.getWorld();
                w.playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.4f);
                w.spawnParticle(Particle.EXPLOSION, l, 1);
                Fx.sphere(l, 3.0, 60, Particle.DUST, ORANGE);
                Orb.explode(plugin, l, ORANGE_CORE, ORANGE_SHELL, 1.0f, 4.5f, 6);
                Shapes.shockwave(plugin, l, 4.5, 12, ORANGE_CORE, 0.4f, 8);
                Targets.hurt(p, target, 8.0);
                target.setVelocity(new Vector(0, 0.8, 0));
            }, 8L);
        }
        return true;
    }

    // ---------- Pluie de clous : un clou geant s'abat, puis une pluie de clous pendant 5 secondes ----------
    @Override
    public void ultimate(Player p) {
        Announce.ultimate(p, getName(), NamedTextColor.GOLD, "PLUIE DE CLOUS", "Technique de la poupée de paille");
        Location center = Targets.aimPoint(p, 22);
        World w = center.getWorld();
        w.playSound(center, Sound.ENTITY_EVOKER_PREPARE_ATTACK, 1.5f, 0.8f);

        Location giantTop = center.clone().add(0, 19, 0);
        giantTop.setPitch(90f);
        BlockDisplay giant = Fx.block(giantTop, IRON, new Vector3f(0.7f, 0.7f, 7.0f), new Quaternionf());
        giant.setTeleportDuration(12);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (giant.isValid()) {
                Location land = center.clone().add(0, 3.5, 0);
                land.setPitch(90f);
                giant.teleport(land);
            }
        }, 1L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Fx.remove(giant);
            w.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.7f);
            Shapes.shockwave(plugin, center.clone().add(0, 0.5, 0), 8.0, 14, IRON, 0.5f, 10);
            Fx.sphere(center.clone().add(0, 1, 0), 4.0, 70, Particle.DUST, ORANGE);
            for (LivingEntity target : Targets.near(p, center, 4.0)) {
                Targets.hurt(p, target, 6.0);
                mark(p, target);
            }
        }, 13L);

        Ring zone = new Ring(center, ORANGE_CORE, new Vector3f(0.4f), 24);

        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                t++;
                if (t > 100 || !p.isOnline()) {
                    zone.remove();
                    cancel();
                    return;
                }
                zone.update(center.clone().add(0, 0.3, 0), 7.0, t * 0.08, new Vector(1, 0, 0), new Vector(0, 0, 1));
                if (t < 12) {
                    return;
                }
                ThreadLocalRandom r = ThreadLocalRandom.current();
                for (int i = 0; i < 2; i++) {
                    double angle = r.nextDouble(Math.PI * 2);
                    double radius = Math.sqrt(r.nextDouble()) * 7.0;
                    Location ground = center.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
                    ground.setY(Targets.groundY(ground.clone().add(0, 4, 0)));
                    strike(p, ground);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void strike(Player owner, Location ground) {
        Location top = ground.clone().add(0, 16, 0);
        top.setPitch(90f);
        BlockDisplay nail = Fx.block(top, IRON, new Vector3f(0.2f, 0.2f, 2.2f), new Quaternionf());
        nail.setTeleportDuration(5);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (nail.isValid()) {
                Location g = ground.clone().add(0, 1.1, 0);
                g.setPitch(90f);
                nail.teleport(g);
            }
        }, 1L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Fx.remove(nail);
            Fx.p(ground.clone().add(0, 0.2, 0), Particle.CRIT, 12, 0.4, null);
            Shapes.discRing(plugin, ground.clone().add(0, 0.2, 0), new Vector(0, 1, 0), 2.5, 8, IRON, 0.25f, 5);
            ground.getWorld().playSound(ground, Sound.ENTITY_ARROW_HIT, 0.6f, 1.5f);
            for (LivingEntity target : Targets.near(owner, ground, 2.0)) {
                Targets.hurt(owner, target, 3.0);
                mark(owner, target);
            }
        }, 7L);
    }

    // ---------- Effets 3D permanents et sur coups ----------
    private static final java.util.List<AuraSpec> AURAS = java.util.List.of(
            new AuraSpec(Material.IRON_BLOCK, new Vector3f(0.1f, 0.5f, 0.1f), 5, 1.2, 0.2, 1.2),
            new AuraSpec(Material.ORANGE_CONCRETE, new Vector3f(0.15f), 4, 0.9, -0.3, 0.6));

    @Override
    public java.util.List<AuraSpec> auras() {
        return AURAS;
    }

    @Override
    public void onHit(Player attacker, LivingEntity victim) {
        Location c = victim.getBoundingBox().getCenter().toLocation(victim.getWorld());
        Shapes.shockwave(plugin, c, 1.4, 6, IRON, 0.15f, 4);
        Fx.p(c, Particle.CRIT, 8, 0.3, null);
    }

    @Override
    public void onKill(Player killer, Player victim) {
        super.onKill(killer, victim);
        Location c = victim.getLocation().add(0, 1, 0);
        Orb.explode(plugin, c, ORANGE_CORE, ORANGE_SHELL, 0.8f, 4.5f, 7);
        Shapes.shockwave(plugin, c, 4.5, 12, ORANGE_CORE, 0.4f, 8);
    }
}
