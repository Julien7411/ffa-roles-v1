package fr.ffaroles;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;

import java.util.Locale;

/** Stuff donne a l'entree dans l'arene : tout est incassable. */
public final class KitManager {

    private final FFARolesPlugin plugin;

    public KitManager(FFARolesPlugin plugin) {
        this.plugin = plugin;
    }

    private ItemStack gear(Material material, Enchantment enchantment, int level) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.addEnchant(enchantment, level, true);
        meta.setUnbreakable(true);
        item.setItemMeta(meta);
        return item;
    }

    private Material blockMaterial() {
        String name = plugin.getConfig().getString("kit.block", "COBBLESTONE");
        Material material = Material.matchMaterial(name.toUpperCase(Locale.ROOT));
        return material != null && material.isBlock() ? material : Material.COBBLESTONE;
    }

    public void give(Player player) {
        PlayerInventory inv = player.getInventory();
        inv.clear();

        inv.setHelmet(gear(Material.DIAMOND_HELMET, Enchantment.PROTECTION, 2));
        inv.setChestplate(gear(Material.DIAMOND_CHESTPLATE, Enchantment.PROTECTION, 2));
        inv.setLeggings(gear(Material.IRON_LEGGINGS, Enchantment.PROTECTION, 3));
        inv.setBoots(gear(Material.DIAMOND_BOOTS, Enchantment.PROTECTION, 2));

        Material block = blockMaterial();
        inv.setItem(0, gear(Material.DIAMOND_SWORD, Enchantment.SHARPNESS, 3));
        inv.setItem(1, gear(Material.BOW, Enchantment.POWER, 3));
        inv.setItem(2, new ItemStack(Material.GOLDEN_APPLE, 32));
        inv.setItem(3, new ItemStack(Material.WATER_BUCKET));
        inv.setItem(4, new ItemStack(Material.LAVA_BUCKET));
        inv.setItem(5, new ItemStack(block, 64));
        inv.setItem(6, new ItemStack(block, 64));
        inv.setItem(7, new ItemStack(Material.WATER_BUCKET));
        // case 8 : objet de pouvoirs du role (ajoute plus bas)
        inv.setItem(9, new ItemStack(Material.ARROW, 64));
        inv.setItem(10, new ItemStack(Material.LAVA_BUCKET));
        inv.setItem(11, new ItemStack(Material.LAVA_BUCKET));
        inv.setItem(12, new ItemStack(Material.WATER_BUCKET));
        inv.setItem(13, new ItemStack(block, 64));
        inv.setItem(14, new ItemStack(block, 64));
        inv.setItem(15, new ItemStack(block, 64));

        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        player.setHealth(max != null ? max.getValue() : 20.0);
        player.setFoodLevel(20);
        player.setSaturation(20f);
        player.setFireTicks(0);

        plugin.getRoleManager().giveItem(player);
        player.sendMessage(Component.text("Stuff reçu : armure, épée, arc, pommes, seaux et blocs (tout est incassable).", NamedTextColor.GRAY));
    }
}
