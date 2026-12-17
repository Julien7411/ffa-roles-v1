package fr.ffaroles;

import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Envoie le resource pack a la connexion et retient qui l'a bien charge (pour les icones de roles). */
public final class PackManager implements Listener {

    /** Roles qui ont un modele 3D dans le pack. */
    public static final Set<String> MODELS = Set.of("gojo", "sukuna", "megumi", "nobara");

    /** Empreinte SHA-1 du pack fourni avec le plugin (ffaroles-pack.zip). */
    private static final String PACK_SHA1 = "d104006640858feea55196ecc7352071ff7e91aa";
    private static final Set<String> OLD_SHA1 = Set.of("97e698c24a24c7d76fdc6176836cfae770bf0e1d");

    private final FFARolesPlugin plugin;
    private final Set<UUID> loaded = new HashSet<>();

    public PackManager(FFARolesPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean hasPack(Player player) {
        return loaded.contains(player.getUniqueId());
    }

    private String url() {
        return plugin.getConfig().getString("resource-pack.url", "").trim();
    }

    private String sha1() {
        String configured = plugin.getConfig().getString("resource-pack.sha1", "").trim();
        if (configured.isEmpty() || OLD_SHA1.contains(configured.toLowerCase())) {
            return PACK_SHA1;
        }
        return configured;
    }

    private boolean mandatory() {
        return plugin.getConfig().getBoolean("resource-pack.mandatory", true);
    }

    public boolean enabled() {
        return !url().isEmpty();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!enabled()) {
            if (player.hasPermission("ffaroles.admin")) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> player.sendMessage(Component.text(
                        "⚠ Resource pack non configuré : mets le lien du zip dans plugins/FFARoles/config.yml (resource-pack.url).",
                        net.kyori.adventure.text.format.NamedTextColor.RED)), 40L);
            }
            return;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> send(player), 20L);
    }

    public void send(Player player) {
        if (!enabled() || !player.isOnline()) {
            return;
        }
        try {
            ResourcePackInfo info = ResourcePackInfo.resourcePackInfo()
                    .id(UUID.nameUUIDFromBytes(url().getBytes(StandardCharsets.UTF_8)))
                    .uri(URI.create(url()))
                    .hash(sha1())
                    .build();
            ResourcePackRequest request = ResourcePackRequest.resourcePackRequest()
                    .packs(info)
                    .prompt(Component.text(plugin.getConfig().getString("resource-pack.prompt", "Pack de textures du serveur")))
                    .required(mandatory())
                    .replace(true)
                    .build();
            player.sendResourcePacks(request);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("resource-pack.url invalide : " + e.getMessage());
        }
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent event) {
        Player player = event.getPlayer();
        switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED -> {
                loaded.add(player.getUniqueId());
                plugin.getRoleManager().giveItem(player);
            }
            case DECLINED, FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL -> {
                loaded.remove(player.getUniqueId());
                if (mandatory() && !player.hasPermission("ffaroles.admin")) {
                    player.kick(Component.text("Le resource pack du serveur est obligatoire pour jouer (modèles 3D des rôles)."));
                }
            }
            case DISCARDED -> loaded.remove(player.getUniqueId());
            default -> { }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        loaded.remove(event.getPlayer().getUniqueId());
    }
}
