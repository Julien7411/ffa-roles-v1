package fr.ffaroles;

import fr.ffaroles.fx.Fx;
import fr.ffaroles.roles.GojoRole;
import fr.ffaroles.roles.MegumiRole;
import fr.ffaroles.roles.NobaraRole;
import fr.ffaroles.roles.SukunaRole;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class FFARolesPlugin extends JavaPlugin {

    private RoleManager roleManager;
    private NamespacedKey roleItemKey;
    private NamespacedKey pedestalKey;
    private SpawnManager spawnManager;
    private ArenaManager arenaManager;
    private ArenaReset arenaReset;
    private ArenaGenerator arenaGenerator;
    private PackManager packManager;
    private KitManager kitManager;
    private AuraManager auraManager;
    private NamespacedKey actionKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();
        roleItemKey = new NamespacedKey(this, "role_item");
        pedestalKey = new NamespacedKey(this, "pedestal_role");
        actionKey = new NamespacedKey(this, "hub_action");
        roleManager = new RoleManager(this);
        spawnManager = new SpawnManager(this);
        arenaManager = new ArenaManager(this);
        arenaReset = new ArenaReset(this);
        arenaGenerator = new ArenaGenerator(this);
        packManager = new PackManager(this);
        kitManager = new KitManager(this);
        auraManager = new AuraManager(this);

        // Jujutsu Kaisen
        roleManager.register(new GojoRole(this));
        roleManager.register(new SukunaRole(this));
        roleManager.register(new MegumiRole(this));
        roleManager.register(new NobaraRole(this));

        getServer().getPluginManager().registerEvents(new RoleListener(this), this);
        getServer().getPluginManager().registerEvents(arenaReset, this);
        getServer().getPluginManager().registerEvents(packManager, this);

        RoleCommand command = new RoleCommand(this);
        PluginCommand pluginCommand = getCommand("role");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        SpawnCommand spawnCommand = new SpawnCommand(this);
        for (String name : new String[]{"setspawn", "spawn", "setarena", "arena"}) {
            PluginCommand c = getCommand(name);
            if (c != null) {
                c.setExecutor(spawnCommand);
            }
        }

        roleManager.startHud();
        auraManager.start();
        spawnManager.load();
        getServer().getScheduler().runTaskLater(this, arenaManager::applyBorder, 60L);
        getServer().getScheduler().runTaskLater(this, arenaReset::start, 80L);
        getLogger().info(roleManager.all().size() + " roles charges.");
    }

    @Override
    public void onDisable() {
        if (roleManager != null) {
            roleManager.shutdown();
        }
        if (auraManager != null) {
            auraManager.shutdown();
        }
        if (arenaGenerator != null) {
            arenaGenerator.shutdown();
        }
        if (arenaReset != null) {
            arenaReset.shutdown();
        }
        if (spawnManager != null) {
            spawnManager.shutdown();
        }
        Fx.removeAll();
    }

    public RoleManager getRoleManager() {
        return roleManager;
    }

    public ArenaGenerator getArenaGenerator() {
        return arenaGenerator;
    }

    public ArenaReset getArenaReset() {
        return arenaReset;
    }

    public KitManager getKitManager() {
        return kitManager;
    }

    public PackManager getPackManager() {
        return packManager;
    }

    public ArenaManager getArenaManager() {
        return arenaManager;
    }

    public NamespacedKey getActionKey() {
        return actionKey;
    }

    public SpawnManager getSpawnManager() {
        return spawnManager;
    }

    public NamespacedKey getPedestalKey() {
        return pedestalKey;
    }

    public NamespacedKey getRoleItemKey() {
        return roleItemKey;
    }
}
