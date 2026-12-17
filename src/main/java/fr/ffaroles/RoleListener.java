package fr.ffaroles;

import fr.ffaroles.fx.Fx;
import fr.ffaroles.fx.Shapes;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class RoleListener implements Listener {

    private final FFARolesPlugin plugin;
    private final RoleManager manager;
    private final Map<UUID, Long> lastPick = new HashMap<>();
    private final Map<UUID, Long> lastHitFx = new HashMap<>();

    public RoleListener(FFARolesPlugin plugin) {
        this.plugin = plugin;
        this.manager = plugin.getRoleManager();
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!manager.isRoleItem(event.getItem())) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        manager.useAbility(player, player.isSneaking() ? 1 : 0);
    }

    /** Clic droit sur un piedestal (lire les pouvoirs) ou sur le portail (entrer dans l'arene). */
    @EventHandler
    public void onHubClick(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (!(event.getRightClicked() instanceof Interaction hitbox)) {
            return;
        }
        String roleId = hitbox.getPersistentDataContainer().get(plugin.getPedestalKey(), PersistentDataType.STRING);
        String action = hitbox.getPersistentDataContainer().get(plugin.getActionKey(), PersistentDataType.STRING);
        if (roleId == null && action == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        long now = System.currentTimeMillis();
        Long last = lastPick.get(player.getUniqueId());
        if (last != null && now - last < 400L) {
            return;
        }
        lastPick.put(player.getUniqueId(), now);

        if (action != null) {
            plugin.getArenaManager().enter(player);
            return;
        }
        Role role = manager.get(roleId);
        if (role == null) {
            return;
        }
        if (manager.randomRoles()) {
            manager.sendInfo(player, role);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1.4f);
            return;
        }
        manager.assign(player, role);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        Shapes.discRing(plugin, player.getLocation().add(0, 0.2, 0), new Vector(0, 1, 0), 3.0, 14,
                Material.WHITE_CONCRETE.createBlockData(), 0.25f, 8);
        Fx.sphere(player.getLocation().add(0, 1, 0), 1.4, 30, Particle.DUST,
                Fx.dust(role.getColor().red(), role.getColor().green(), role.getColor().blue(), 1.5f));
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (manager.getRole(player) == null) {
            return;
        }
        event.setCancelled(true);
        manager.useUltimate(player);
    }

    /** Charge l'ultime en infligeant des degats. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDealDamage(EntityDamageByEntityEvent event) {
        Player attacker = null;
        if (event.getDamager() instanceof Player direct) {
            attacker = direct;
        } else if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            attacker = shooter;
        }
        if (attacker != null && event.getEntity() != attacker) {
            manager.addCharge(attacker, event.getFinalDamage() * 1.5);
            Role attackerRole = manager.getRole(attacker);
            if (attackerRole != null && event.getEntity() instanceof LivingEntity victim && event.getFinalDamage() > 0) {
                long now = System.currentTimeMillis();
                if (now - lastHitFx.getOrDefault(attacker.getUniqueId(), 0L) > 200L) {
                    lastHitFx.put(attacker.getUniqueId(), now);
                    attackerRole.onHit(attacker, victim);
                }
            }
        }
    }

    /** Passifs : le role de la victime peut modifier les degats recus. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTakeDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Role role = manager.getRole(victim);
        if (role != null) {
            role.onDamaged(victim, event);
        }
    }

    /** Zone de spawn protegee : aucun degat. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSafeZoneDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player victim
                && plugin.getSpawnManager().inSafeZone(victim.getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player dead = event.getEntity();
        if (plugin.getConfig().getBoolean("kit.drop-on-death", false)) {
            event.getDrops().removeIf(manager::isRoleItem);
        } else {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
        manager.resetCharge(dead);
        Player killer = dead.getKiller();
        if (killer != null) {
            manager.addCharge(killer, 30.0);
            Role role = manager.getRole(killer);
            if (role != null) {
                role.onKill(killer, dead);
            }
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        SpawnManager spawn = plugin.getSpawnManager();
        if (spawn.hasSpawn()) {
            event.setRespawnLocation(spawn.getSpawn());
        }
        Bukkit.getScheduler().runTask(plugin, () -> manager.giveItem(player));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        manager.giveItem(player);
        SpawnManager spawn = plugin.getSpawnManager();
        if (spawn.hasSpawn() && spawn.teleportOnJoin()) {
            spawn.teleport(player);
            player.sendMessage(net.kyori.adventure.text.Component.text(
                    "Bienvenue ! Lis les pouvoirs sur les piédestaux, puis entre dans l'arène par le portail.", NamedTextColor.GOLD));
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (manager.isRoleItem(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (manager.isRoleItem(event.getCurrentItem()) || manager.isRoleItem(event.getCursor())) {
            event.setCancelled(true);
        }
    }
}
