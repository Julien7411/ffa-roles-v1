package fr.ffaroles;

import fr.ffaroles.fx.Shapes;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Arene : centre, bordure du monde, points d'apparition aleatoires et entree par le portail du spawn. */
public final class ArenaManager {

    private final FFARolesPlugin plugin;

    public ArenaManager(FFARolesPlugin plugin) {
        this.plugin = plugin;
    }

    /** Taille de la bordure (diametre, en blocs). */
    public int size() {
        return plugin.getConfig().getInt("arena.size", 200);
    }

    /** Centre de l'arene : celui defini par /setarena, sinon l'aplomb du spawn. */
    public Location center() {
        FileConfiguration cfg = plugin.getConfig();
        String worldName = cfg.getString("arena.world");
        if (worldName != null) {
            World world = Bukkit.getWorld(worldName);
            if (world != null) {
                return new Location(world, cfg.getDouble("arena.x"), 0, cfg.getDouble("arena.z"));
            }
        }
        SpawnManager spawn = plugin.getSpawnManager();
        if (spawn.hasSpawn()) {
            Location s = spawn.getSpawn();
            return new Location(s.getWorld(), s.getX(), 0, s.getZ());
        }
        return null;
    }

    public void setCenter(Location where, Integer newSize) {
        FileConfiguration cfg = plugin.getConfig();
        cfg.set("arena.world", where.getWorld().getName());
        cfg.set("arena.x", where.getX());
        cfg.set("arena.z", where.getZ());
        if (newSize != null) {
            cfg.set("arena.size", newSize);
        }
        plugin.saveConfig();
        applyBorder();
    }

    /** Bordure du monde centree sur l'arene. */
    public void applyBorder() {
        if (!plugin.getConfig().getBoolean("arena.border", true)) {
            return;
        }
        Location c = center();
        if (c == null) {
            return;
        }
        WorldBorder border = c.getWorld().getWorldBorder();
        border.setCenter(c.getX(), c.getZ());
        border.setSize(size());
        border.setWarningDistance(10);
    }

    /** Point d'apparition aleatoire au sol dans l'arene (evite l'eau, la lave et le hub du ciel). */
    public Location randomSpot() {
        Location c = center();
        if (c == null) {
            return null;
        }
        FileConfiguration cfg = plugin.getConfig();
        List<String> pads = cfg.getStringList("arena.pads");
        if (cfg.getBoolean("arena.generated", false) && !pads.isEmpty()) {
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            String[] xz = pads.get(rnd.nextInt(pads.size())).split(",");
            try {
                double px = c.getBlockX() + Integer.parseInt(xz[0].trim()) + 0.5;
                double pz = c.getBlockZ() + Integer.parseInt(xz[1].trim()) + 0.5;
                double angle = rnd.nextDouble(Math.PI * 2);
                double radius = Math.sqrt(rnd.nextDouble()) * 2.5;
                Location spot = new Location(c.getWorld(), px + Math.cos(angle) * radius,
                        cfg.getInt("arena.base-y", 64) + 1.0, pz + Math.sin(angle) * radius);
                spot.setDirection(new org.bukkit.util.Vector(c.getBlockX() + 0.5 - spot.getX(), 0, c.getBlockZ() + 0.5 - spot.getZ()));
                return spot;
            } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                plugin.getLogger().warning("arena.pads invalide dans config.yml : " + e.getMessage());
            }
        }
        World world = c.getWorld();
        SpawnManager spawn = plugin.getSpawnManager();
        double spread = Math.min(plugin.getConfig().getDouble("arena.spawn-radius", 70.0), size() / 2.0 - 5.0);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 25; i++) {
            double angle = r.nextDouble(Math.PI * 2);
            double radius = Math.sqrt(r.nextDouble()) * spread;
            int x = (int) Math.floor(c.getX() + Math.cos(angle) * radius);
            int z = (int) Math.floor(c.getZ() + Math.sin(angle) * radius);
            if (spawn.hasSpawn() && spawn.isAir()) {
                double dx = x - spawn.getSpawn().getX();
                double dz = z - spawn.getSpawn().getZ();
                if (dx * dx + dz * dz < 15 * 15) {
                    continue;
                }
            }
            Block ground = world.getHighestBlockAt(x, z);
            if (ground.isLiquid() || ground.getType() == Material.BARRIER || ground.getType() == Material.MAGMA_BLOCK
                    || ground.getType() == Material.RED_MUSHROOM_BLOCK) {
                continue;
            }
            return new Location(world, x + 0.5, ground.getY() + 1.0, z + 0.5, (float) r.nextDouble(360.0), 0f);
        }
        int fx = c.getBlockX() + 20;
        int fz = c.getBlockZ();
        return new Location(world, fx + 0.5, world.getHighestBlockYAt(fx, fz) + 1.0, fz + 0.5);
    }

    /** Appele par le portail du spawn : role aleatoire (si active) puis teleportation dans l'arene. */
    public void enter(Player player) {
        Location spot = randomSpot();
        if (spot == null) {
            player.sendMessage(Component.text("L'arène n'est pas définie : un admin doit faire /setspawn ou /setarena.", NamedTextColor.RED));
            return;
        }
        RoleManager roles = plugin.getRoleManager();
        Role role;
        if (roles.randomRoles()) {
            role = roles.assignRandom(player);
        } else {
            role = roles.getRole(player);
        }
        if (role == null) {
            player.sendMessage(Component.text("Choisis d'abord un rôle avec /role <nom>.", NamedTextColor.RED));
            return;
        }

        var purple = Material.PURPLE_CONCRETE.createBlockData();
        Shapes.shockwave(plugin, player.getLocation().add(0, 1, 0), 3.0, 8, purple, 0.25f, 8);
        player.teleport(spot);
        player.setFallDistance(0f);
        plugin.getKitManager().give(player);
        Shapes.shockwave(plugin, spot.clone().add(0, 1, 0), 3.0, 8, purple, 0.25f, 8);
        spot.getWorld().spawnParticle(Particle.PORTAL, spot.clone().add(0, 1, 0), 60, 0.6, 1.0, 0.6, 0.5);
        spot.getWorld().playSound(spot, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.8f);

        player.showTitle(Title.title(
                Component.text(role.getName().toUpperCase(), role.getColor()),
                Component.text(role.getUniverse() + " : " + role.getAbilityName(0) + " · " + role.getAbilityName(1)
                        + " · " + role.getUltimateName(), NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(2200), Duration.ofMillis(500))));
        player.sendMessage(Component.text("Bonne chance ! Zone de combat : " + size() + " blocs.", NamedTextColor.GOLD));
    }
}
