package fr.ffaroles;

import org.bukkit.Material;
import org.joml.Vector3f;

/** Un anneau 3D de petits blocs qui tourne autour d'un joueur (aura d'un role). */
public record AuraSpec(Material material, Vector3f size, int count, double radius, double speed, double height) { }
