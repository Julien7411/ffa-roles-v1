package fr.ffaroles;

import fr.ffaroles.fx.Ring;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Auras 3D permanentes : anneaux de blocs qui tournent autour des joueurs qui ont un role (hors spawn). */
public final class AuraManager {

    private static final Vector U = new Vector(1, 0, 0);
    private static final Vector V = new Vector(0, 0, 1);

    private final FFARolesPlugin plugin;
    private final Map<UUID, List<Ring>> rings = new HashMap<>();
    private final Map<UUID, Role> auraRole = new HashMap<>();
    private BukkitTask task;
    private int t = 0;

    public AuraManager(FFARolesPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        task = new BukkitRunnable() {
            @Override
            public void run() {
                tick();
            }
        }.runTaskTimer(plugin, 20L, 2L);
    }

    private void tick() {
        t += 2;
        if (!plugin.getConfig().getBoolean("game.auras", true)) {
            for (UUID id : new ArrayList<>(rings.keySet())) {
                remove(id);
            }
            return;
        }
        int max = plugin.getConfig().getInt("game.aura-max-players", 30);
        int count = 0;
        Set<UUID> active = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            Role role = plugin.getRoleManager().getRole(player);
            if (role == null || role.auras().isEmpty() || player.isDead() || player.getGameMode() == GameMode.SPECTATOR
                    || plugin.getSpawnManager().inSafeZone(player.getLocation())) {
                continue;
            }
            if (++count > max) {
                break;
            }
            UUID id = player.getUniqueId();
            active.add(id);
            List<AuraSpec> specs = role.auras();
            List<Ring> list = rings.get(id);
            if (list == null || auraRole.get(id) != role) {
                remove(id);
                list = new ArrayList<>();
                for (AuraSpec spec : specs) {
                    list.add(new Ring(player.getLocation(), spec.material().createBlockData(), spec.size(), spec.count()));
                }
                rings.put(id, list);
                auraRole.put(id, role);
            }
            Location base = player.getLocation();
            for (int i = 0; i < list.size() && i < specs.size(); i++) {
                AuraSpec spec = specs.get(i);
                list.get(i).update(base.clone().add(0, spec.height(), 0), spec.radius(), t * spec.speed(), U, V);
            }
        }
        for (UUID id : new ArrayList<>(rings.keySet())) {
            if (!active.contains(id)) {
                remove(id);
            }
        }
    }

    private void remove(UUID id) {
        List<Ring> list = rings.remove(id);
        auraRole.remove(id);
        if (list != null) {
            for (Ring ring : list) {
                ring.remove();
            }
        }
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (UUID id : new ArrayList<>(rings.keySet())) {
            remove(id);
        }
    }
}
