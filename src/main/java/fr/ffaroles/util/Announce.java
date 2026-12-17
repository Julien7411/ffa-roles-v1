package fr.ffaroles.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Duration;

/** Annonce d'un ultime : gros titre a l'ecran pour les joueurs proches + message dans le chat. */
public final class Announce {

    private Announce() { }

    public static void ultimate(Player caster, String roleName, NamedTextColor color, String title, String subtitle) {
        Title.Times times = Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2400), Duration.ofMillis(600));
        Title screen = Title.title(
                Component.text(title, NamedTextColor.GOLD),
                Component.text(subtitle, NamedTextColor.WHITE),
                times);
        for (Player nearby : caster.getWorld().getNearbyPlayers(caster.getLocation(), 60)) {
            nearby.showTitle(screen);
        }
        Bukkit.broadcast(Component.text("⚡ " + caster.getName() + " utilise l'ultime de " + roleName + " !", color));
    }
}
