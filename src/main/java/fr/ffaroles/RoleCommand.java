package fr.ffaroles;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class RoleCommand implements CommandExecutor, TabCompleter {

    private final FFARolesPlugin plugin;

    public RoleCommand(FFARolesPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Commande reservee aux joueurs.");
            return true;
        }
        RoleManager manager = plugin.getRoleManager();

        if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
            sendList(player, manager);
            return true;
        }
        if (args[0].equalsIgnoreCase("info")) {
            Role role = args.length > 1 ? manager.get(args[1]) : manager.getRole(player);
            if (role == null) {
                player.sendMessage(Component.text("Utilisation : /role info <nom>", NamedTextColor.RED));
                return true;
            }
            manager.sendInfo(player, role);
            return true;
        }
        if (!player.hasPermission("ffaroles.admin") && manager.randomRoles()) {
            player.sendMessage(Component.text("Les rôles sont aléatoires : entre dans l'arène par le portail du spawn. "
                    + "Utilise /role info <nom> pour lire un rôle.", NamedTextColor.RED));
            return true;
        }
        if (args[0].equalsIgnoreCase("off")) {
            manager.clear(player);
            player.sendMessage(Component.text("Role retire.", NamedTextColor.GRAY));
            return true;
        }
        Role role = manager.get(args[0]);
        if (role == null) {
            player.sendMessage(Component.text("Role inconnu. Fais /role list pour voir la liste.", NamedTextColor.RED));
            return true;
        }
        manager.assign(player, role);
        return true;
    }

    private void sendList(Player player, RoleManager manager) {
        Map<String, List<Role>> byUniverse = new LinkedHashMap<>();
        for (Role role : manager.all()) {
            byUniverse.computeIfAbsent(role.getUniverse(), k -> new ArrayList<>()).add(role);
        }
        player.sendMessage(Component.text("=== Rôles (/role info <nom> pour lire les pouvoirs) ===", NamedTextColor.GOLD, TextDecoration.BOLD));
        for (Map.Entry<String, List<Role>> entry : byUniverse.entrySet()) {
            Component line = Component.text(entry.getKey() + " : ", NamedTextColor.GRAY);
            boolean first = true;
            for (Role role : entry.getValue()) {
                if (!first) {
                    line = line.append(Component.text(", ", NamedTextColor.DARK_GRAY));
                }
                line = line.append(Component.text(role.getId(), role.getColor()));
                first = false;
            }
            player.sendMessage(line);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.add("list");
            options.add("info");
            options.add("off");
            for (Role role : plugin.getRoleManager().all()) {
                options.add(role.getId());
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("info")) {
            for (Role role : plugin.getRoleManager().all()) {
                options.add(role.getId());
            }
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        for (String option : options) {
            if (option.startsWith(prefix)) {
                out.add(option);
            }
        }
        return out;
    }
}
