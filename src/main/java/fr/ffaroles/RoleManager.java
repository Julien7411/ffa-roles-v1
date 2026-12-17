package fr.ffaroles;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class RoleManager {

    private final FFARolesPlugin plugin;
    private final Map<String, Role> registry = new LinkedHashMap<>();
    private final Map<UUID, Role> assigned = new HashMap<>();
    private final Map<UUID, long[]> cooldowns = new HashMap<>();
    private final Map<UUID, Double> ultCharge = new HashMap<>();
    private BukkitTask hudTask;

    public RoleManager(FFARolesPlugin plugin) {
        this.plugin = plugin;
    }

    public void register(Role role) {
        registry.put(role.getId().toLowerCase(Locale.ROOT), role);
    }

    public Collection<Role> all() {
        return registry.values();
    }

    public Role get(String id) {
        return registry.get(id.toLowerCase(Locale.ROOT));
    }

    public Role getRole(Player player) {
        return assigned.get(player.getUniqueId());
    }

    public void assign(Player player, Role role) {
        Role old = assigned.get(player.getUniqueId());
        if (old != null) {
            old.onRemove(player);
        }
        removeRoleItems(player);
        assigned.put(player.getUniqueId(), role);
        cooldowns.put(player.getUniqueId(), new long[]{0L, 0L});
        ultCharge.put(player.getUniqueId(), 0.0);
        giveItem(player);
        role.onAssign(player);
        player.sendMessage(Component.text("Tu es maintenant ", NamedTextColor.GRAY)
                .append(Component.text(role.getName(), role.getColor(), TextDecoration.BOLD))
                .append(Component.text(" (" + role.getUniverse() + ")", NamedTextColor.DARK_GRAY)));
        player.sendMessage(Component.text("Objet de pouvoirs en case 9 : clic droit, accroupi + clic droit, touche F pour l'ultime.", NamedTextColor.GRAY));
    }

    public void clear(Player player) {
        Role old = assigned.remove(player.getUniqueId());
        if (old != null) {
            old.onRemove(player);
        }
        cooldowns.remove(player.getUniqueId());
        ultCharge.remove(player.getUniqueId());
        removeRoleItems(player);
    }

    public boolean isRoleItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(plugin.getRoleItemKey(), PersistentDataType.BYTE);
    }

    private void removeRoleItems(Player player) {
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (isRoleItem(stack)) {
                player.getInventory().setItem(i, null);
            }
        }
    }

    public void giveItem(Player player) {
        Role role = assigned.get(player.getUniqueId());
        if (role == null) {
            return;
        }
        ItemStack item = new ItemStack(role.getIcon());
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Pouvoirs de " + role.getName(), role.getColor(), TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(loreLine("Clic droit", role.getAbilityName(0), NamedTextColor.WHITE));
        lore.add(loreLine("Accroupi + clic droit", role.getAbilityName(1), NamedTextColor.WHITE));
        lore.add(loreLine("Touche F (ultime)", role.getUltimateName(), NamedTextColor.GOLD));
        if (!role.getPassive().isEmpty()) {
            lore.add(loreLine("Passif", role.getPassive(), NamedTextColor.GREEN));
        }
        meta.lore(lore);
        if (plugin.getPackManager().hasPack(player) && PackManager.MODELS.contains(role.getId())) {
            NamespacedKey model = NamespacedKey.fromString("ffaroles:" + role.getId());
            if (model != null) {
                meta.setItemModel(model);
            }
        }
        meta.getPersistentDataContainer().set(plugin.getRoleItemKey(), PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        player.getInventory().setItem(8, item);
    }

    private Component loreLine(String key, String value, NamedTextColor color) {
        return Component.text(key + " : ", NamedTextColor.GRAY)
                .append(Component.text(value, color))
                .decoration(TextDecoration.ITALIC, false);
    }

    /** index 0 = competence 1, index 1 = competence 2 */
    public void useAbility(Player player, int index) {
        Role role = getRole(player);
        if (role == null) {
            return;
        }
        if (plugin.getSpawnManager().inSafeZone(player.getLocation())) {
            player.sendActionBar(Component.text("Pouvoirs desactives au spawn", NamedTextColor.RED));
            return;
        }
        long[] cd = cooldowns.computeIfAbsent(player.getUniqueId(), k -> new long[]{0L, 0L});
        long now = System.currentTimeMillis();
        if (cd[index] > now) {
            double left = (cd[index] - now) / 1000.0;
            player.sendActionBar(Component.text(
                    String.format(Locale.ROOT, "%s en recharge : %.1fs", role.getAbilityName(index), left),
                    NamedTextColor.RED));
            return;
        }
        boolean used = index == 0 ? role.ability1(player) : role.ability2(player);
        if (used) {
            cd[index] = now + role.getCooldownSeconds(index) * 1000L;
        }
    }

    public void useUltimate(Player player) {
        Role role = getRole(player);
        if (role == null) {
            return;
        }
        if (plugin.getSpawnManager().inSafeZone(player.getLocation())) {
            player.sendActionBar(Component.text("Pouvoirs desactives au spawn", NamedTextColor.RED));
            return;
        }
        double charge = getCharge(player);
        if (charge < 100.0) {
            player.sendActionBar(Component.text("Ultime pas encore pret : " + (int) charge + "%", NamedTextColor.RED));
            return;
        }
        ultCharge.put(player.getUniqueId(), 0.0);
        role.ultimate(player);
    }

    public void addCharge(Player player, double amount) {
        if (getRole(player) == null) {
            return;
        }
        double now = ultCharge.getOrDefault(player.getUniqueId(), 0.0);
        ultCharge.put(player.getUniqueId(), Math.min(100.0, now + amount));
    }

    public void resetCharge(Player player) {
        if (assigned.containsKey(player.getUniqueId())) {
            ultCharge.put(player.getUniqueId(), 0.0);
        }
    }

    public double getCharge(Player player) {
        return ultCharge.getOrDefault(player.getUniqueId(), 0.0);
    }

    public boolean randomRoles() {
        return plugin.getConfig().getBoolean("game.random-roles", true);
    }

    /** Donne un role au hasard (different du precedent s'il y en a plusieurs). */
    public Role assignRandom(Player player) {
        List<Role> list = new ArrayList<>(registry.values());
        if (list.isEmpty()) {
            return null;
        }
        Role current = assigned.get(player.getUniqueId());
        if (list.size() > 1 && current != null) {
            list.remove(current);
        }
        Role pick = list.get(ThreadLocalRandom.current().nextInt(list.size()));
        assign(player, pick);
        return pick;
    }

    /** Affiche dans le chat ce que fait un role. */
    public void sendInfo(Player player, Role role) {
        player.sendMessage(Component.text("=== " + role.getName() + " (" + role.getUniverse() + ") ===",
                role.getColor(), TextDecoration.BOLD));
        player.sendMessage(infoLine("Clic droit", role.getAbilityName(0), role.getCooldownSeconds(0) + " s",
                role.getAbilityDescription(0), NamedTextColor.WHITE));
        player.sendMessage(infoLine("Accroupi + clic droit", role.getAbilityName(1), role.getCooldownSeconds(1) + " s",
                role.getAbilityDescription(1), NamedTextColor.WHITE));
        player.sendMessage(infoLine("Touche F", role.getUltimateName(), "jauge pleine",
                role.getUltimateDescription(), NamedTextColor.GOLD));
        if (!role.getPassive().isEmpty()) {
            player.sendMessage(Component.text("Passif : ", NamedTextColor.GREEN)
                    .append(Component.text(role.getPassive(), NamedTextColor.GRAY)));
        }
    }

    private Component infoLine(String key, String name, String detail, String description, NamedTextColor color) {
        return Component.text("▶ " + name, color, TextDecoration.BOLD)
                .append(Component.text(" (" + key + ", " + detail + ") ", NamedTextColor.DARK_GRAY))
                .append(Component.text(description, NamedTextColor.GRAY));
    }

    public void startHud() {
        hudTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Map.Entry<UUID, Role> entry : assigned.entrySet()) {
                Player player = Bukkit.getPlayer(entry.getKey());
                if (player != null && player.isOnline() && !player.isDead()) {
                    player.sendActionBar(hud(player, entry.getValue()));
                }
            }
        }, 10L, 5L);
    }

    public void shutdown() {
        if (hudTask != null) {
            hudTask.cancel();
        }
    }

    private Component hud(Player player, Role role) {
        long now = System.currentTimeMillis();
        long[] cd = cooldowns.getOrDefault(player.getUniqueId(), new long[]{0L, 0L});
        Component bar = Component.text(role.getName() + "   ", role.getColor(), TextDecoration.BOLD);
        for (int i = 0; i < 2; i++) {
            long left = cd[i] - now;
            Component part = left > 0
                    ? Component.text(role.getAbilityName(i) + " " + (left / 1000 + 1) + "s", NamedTextColor.RED)
                    : Component.text(role.getAbilityName(i) + " OK", NamedTextColor.GREEN);
            bar = bar.append(part).append(Component.text("  |  ", NamedTextColor.DARK_GRAY));
        }
        double charge = getCharge(player);
        Component ult = charge >= 100.0
                ? Component.text(role.getUltimateName() + " PRET [F]", NamedTextColor.GOLD, TextDecoration.BOLD)
                : Component.text(role.getUltimateName() + " " + (int) charge + "%", NamedTextColor.GRAY);
        return bar.append(ult);
    }
}
