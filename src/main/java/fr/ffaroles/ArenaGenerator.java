package fr.ffaroles;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Leaves;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Generateur d'arene CARREE (la taille de la bordure) : muraille avec tours d'angle, 4 avenues dorees avec torii,
 * colisee central, 8 aires d'apparition et 4 quartiers : volcan, cristaux, ruines, jardin de cerisiers.
 * Le travail est fait par petits paquets a chaque tick pour ne pas faire laguer le serveur.
 */
public final class ArenaGenerator {

    private final FFARolesPlugin plugin;
    private BukkitTask task;
    private boolean running;

    // parametres de la generation en cours
    private World world;
    private int cx;
    private int cz;
    private int baseY;
    private int sea;
    private int clearTop;
    private int half;
    private int qc;
    private long seed;
    private int[][] pads;
    private boolean floating;
    private boolean elevated;

    public ArenaGenerator(FFARolesPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isRunning() {
        return running;
    }

    // ---------- Bruit ----------

    private static double hash(long s, int x, int z) {
        long h = s ^ ((long) x * 0x9E3779B97F4A7C15L) ^ ((long) z * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * (1.0 / (1L << 53));
    }

    private static double noise(long s, double x, double z) {
        int xi = (int) Math.floor(x);
        int zi = (int) Math.floor(z);
        double xf = x - xi;
        double zf = z - zi;
        double u = xf * xf * (3 - 2 * xf);
        double v = zf * zf * (3 - 2 * zf);
        double a = hash(s, xi, zi);
        double b = hash(s, xi + 1, zi);
        double c = hash(s, xi, zi + 1);
        double d = hash(s, xi + 1, zi + 1);
        double top = a + (b - a) * u;
        double bottom = c + (d - c) * u;
        return top + (bottom - top) * v;
    }

    private static double fbm(long s, double x, double z, int octaves) {
        double sum = 0;
        double amp = 1;
        double norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise(s + i * 131L, x, z);
            norm += amp;
            amp *= 0.5;
            x *= 2;
            z *= 2;
        }
        return sum / norm;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double smooth(double t) {
        t = clamp(t, 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }

    // ---------- Relief ----------

    /** 0 = volcan (+,-)  1 = cristaux (-,-)  2 = ruines (+,+)  3 = jardin (-,+) */
    private static int quadrant(int dx, int dz) {
        if (dx >= 0 && dz < 0) {
            return 0;
        }
        if (dx < 0 && dz < 0) {
            return 1;
        }
        if (dx >= 0) {
            return 2;
        }
        return 3;
    }

    /** Hauteur du terrain par rapport au niveau de base (0 = sol du colisee et des avenues). */
    private double height(int dx, int dz) {
        int ax = Math.abs(dx);
        int az = Math.abs(dz);
        int cheb = Math.max(ax, az);
        double d = Math.sqrt((double) dx * dx + (double) dz * dz);
        int q = quadrant(dx, dz);
        double h = (fbm(seed, dx / 34.0, dz / 34.0, 3) - 0.5) * 20.0;

        if (q == 0) {
            double dv = Math.hypot(dx - qc, dz + qc);
            if (dv < 30.0) {
                double cone = 30.0 * (1.0 - dv / 30.0);
                if (dv < 6.0) {
                    cone -= (6.0 - dv) * 2.6;
                }
                h = Math.max(h * 0.3, cone);
            }
        } else if (q == 1) {
            h += Math.max(0.0, fbm(seed + 3, dx / 16.0, dz / 16.0, 2) - 0.55) * 60.0;
            double lake = fbm(seed + 21, dx / 18.0 + 300, dz / 18.0 + 300, 2);
            if (lake > 0.66) {
                h = Math.min(h, -3.5 - (lake - 0.66) * 30.0);
            }
        } else if (q == 2) {
            double dr = Math.max(Math.abs(dx - qc), Math.abs(dz - qc));
            double plateau = smooth((28.0 - dr) / 6.0);
            h = h * (1.0 - plateau) * 0.5 + 4.0 * plateau;
        } else {
            h += (fbm(seed + 9, dx / 20.0, dz / 20.0, 2) - 0.5) * 8.0;
            double dp = Math.hypot(dx + qc, dz - qc);
            if (dp < 15.0) {
                h = Math.min(h, -4.0 - (15.0 - dp) * 0.2);
            }
        }

        // aplatissements : colisee, avenues, bordure, aires d'apparition
        double m = smooth((d - 14.0) / 12.0);
        m = Math.min(m, smooth((Math.min(ax, az) - 7.0) / 10.0));
        m = Math.min(m, smooth((half - 8.0 - cheb) / 6.0));
        for (int[] p : pads) {
            m = Math.min(m, smooth((Math.hypot(dx - p[0], dz - p[1]) - 6.0) / 5.0));
        }
        h *= m;
        return clamp(h, -10.0, clearTop - baseY - 3.0);
    }

    private int groundTop(int dx, int dz) {
        return baseY + (int) Math.round(height(dx, dz));
    }

    // ---------- Materiaux ----------

    private Material floorPattern(int dx, int dz, double d) {
        if (d < 3.0) {
            return Material.GOLD_BLOCK;
        }
        if (d < 4.0) {
            return Material.POLISHED_BLACKSTONE;
        }
        if (d < 10.0) {
            return ((dx + dz) & 1) == 0 ? Material.POLISHED_ANDESITE : Material.STONE_BRICKS;
        }
        if (d < 11.0) {
            return Material.RED_NETHER_BRICKS;
        }
        return Material.POLISHED_ANDESITE;
    }

    private Material padPattern(double dp) {
        if (dp < 1.6) {
            return Material.GOLD_BLOCK;
        }
        if (dp < 3.4) {
            return Material.POLISHED_BLACKSTONE;
        }
        if (dp < 4.5) {
            return Material.RED_NETHER_BRICKS;
        }
        return Material.POLISHED_BLACKSTONE_BRICKS;
    }

    private Material avenue(int dx, int dz, int ax) {
        int across = ax <= 6 ? ax : Math.abs(dz);
        if (across == 0) {
            return Material.GOLD_BLOCK;
        }
        if (across == 6) {
            return Material.RED_NETHER_BRICKS;
        }
        if (across == 3) {
            return Material.POLISHED_BLACKSTONE;
        }
        return ((dx + dz) & 1) == 0 ? Material.POLISHED_DEEPSLATE : Material.POLISHED_BLACKSTONE_BRICKS;
    }

    private Material surface(int dx, int dz, double h, int top) {
        int ax = Math.abs(dx);
        int az = Math.abs(dz);
        int cheb = Math.max(ax, az);
        double d = Math.sqrt((double) dx * dx + (double) dz * dz);
        if (d < 14.0) {
            return floorPattern(dx, dz, d);
        }
        for (int[] p : pads) {
            double dp = Math.hypot(dx - p[0], dz - p[1]);
            if (dp < 6.0) {
                return padPattern(dp);
            }
        }
        if (cheb >= half - 8) {
            if (cheb == half - 8) {
                return Material.GOLD_BLOCK;
            }
            return ((dx + dz) & 1) == 0 ? Material.DEEPSLATE_TILES : Material.POLISHED_DEEPSLATE;
        }
        if (Math.min(ax, az) <= 6) {
            return avenue(dx, dz, ax);
        }
        if (top <= sea + 1) {
            return Material.SAND;
        }
        double r = hash(seed + 5, dx, dz);
        double zone = fbm(seed + 33, dx / 18.0, dz / 18.0, 2);
        int q = quadrant(dx, dz);
        if (q == 0) {
            double dv = Math.hypot(dx - qc, dz + qc);
            if (dv < 9.0 && h > 12.0) {
                return r < 0.35 ? Material.MAGMA_BLOCK : Material.BASALT;
            }
            if (dv < 26.0 && h > 6.0) {
                return r < 0.5 ? Material.BLACKSTONE : (r < 0.8 ? Material.BASALT : Material.SMOOTH_BASALT);
            }
            return zone < 0.40 ? Material.BLACKSTONE : (zone < 0.55 ? Material.BASALT
                    : (zone < 0.70 ? Material.RED_TERRACOTTA : Material.ORANGE_TERRACOTTA));
        }
        if (q == 1) {
            return zone < 0.40 ? Material.PRISMARINE : (zone < 0.55 ? Material.PRISMARINE_BRICKS
                    : (zone < 0.70 ? Material.CYAN_TERRACOTTA : Material.LIGHT_BLUE_TERRACOTTA));
        }
        if (q == 2) {
            return r < 0.30 ? Material.MOSSY_COBBLESTONE : (r < 0.60 ? Material.COBBLESTONE
                    : (r < 0.80 ? Material.MOSS_BLOCK : Material.STONE_BRICKS));
        }
        return r < 0.60 ? Material.GRASS_BLOCK : (r < 0.85 ? Material.MOSS_BLOCK : Material.PODZOL);
    }

    private static Material sub(Material surf) {
        if (surf == Material.SAND) {
            return Material.SANDSTONE;
        }
        if (surf == Material.GRASS_BLOCK || surf == Material.MOSS_BLOCK || surf == Material.PODZOL) {
            return Material.DIRT;
        }
        return Material.STONE;
    }

    // ---------- Pose de blocs ----------

    private void set(int dx, int y, int dz, Material material) {
        if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
            return;
        }
        world.getBlockAt(cx + dx, y, cz + dz).setType(material, false);
    }

    private void buildColumn(int dx, int dz) {
        int x = cx + dx;
        int z = cz + dz;
        double h = height(dx, dz);
        int top = baseY + (int) Math.round(h);
        top = Math.max(baseY - 10, Math.min(top, clearTop - 2));
        int existing = world.getHighestBlockYAt(x, z);
        Material surf = surface(dx, dz, h, top);
        Material under = sub(surf);

        int bottom = baseY - 12;
        if (floating) {
            double t = 1.0 - Math.min(1.0, Math.max(Math.abs(dx), Math.abs(dz)) / (double) (half + 1));
            bottom = baseY - 14 - (int) Math.round(30.0 * Math.pow(t, 1.7) + 4.0 * fbm(seed + 77, dx / 10.0, dz / 10.0, 2));
        }
        for (int y = bottom; y <= top; y++) {
            Material m;
            if (y == top) {
                m = surf;
            } else if (y >= top - 2) {
                m = under;
            } else if (floating && y < baseY - 8) {
                double r = hash(seed + 90, dx * 7 + y, dz);
                m = r < 0.55 ? Material.DEEPSLATE : (r < 0.80 ? Material.TUFF : (r < 0.95 ? Material.BLACKSTONE : Material.CRYING_OBSIDIAN));
            } else {
                m = Material.STONE;
            }
            set(dx, y, dz, m);
        }
        if (top < sea) {
            for (int y = top + 1; y <= sea; y++) {
                set(dx, y, dz, Material.WATER);
            }
        }
        int filled = Math.max(top, sea);
        if (quadrant(dx, dz) == 0 && Math.hypot(dx - qc, dz + qc) < 4.0) {
            int lavaLevel = baseY + 16;
            if (top < lavaLevel) {
                for (int y = top + 1; y <= lavaLevel; y++) {
                    set(dx, y, dz, Material.LAVA);
                }
                filled = Math.max(filled, lavaLevel);
            }
        }
        int to = Math.min(clearTop, existing);
        for (int y = filled + 1; y <= to; y++) {
            Block block = world.getBlockAt(x, y, z);
            if (block.getType() != Material.AIR) {
                block.setType(Material.AIR, false);
            }
        }
    }

    // ---------- Constructions : muraille et tours ----------

    private void wallColumn(int dx, int dz, int along) {
        int mod = Math.floorMod(along, 8);
        boolean pillar = mod == 0 || mod == 1;
        int height = pillar ? 13 : 9;
        for (int dy = 1; dy <= height; dy++) {
            Material m = pillar ? (dy >= 12 ? Material.GOLD_BLOCK : Material.GILDED_BLACKSTONE)
                    : (dy == 7 ? Material.RED_NETHER_BRICKS : Material.POLISHED_BLACKSTONE_BRICKS);
            set(dx, baseY + dy, dz, m);
        }
        if (!pillar && Math.floorMod(along, 2) == 0) {
            set(dx, baseY + 10, dz, Material.POLISHED_BLACKSTONE_BRICKS);
        }
        if (mod == 0) {
            set(dx, baseY + 14, dz, Material.LANTERN);
        }
    }

    private void perimeter() {
        for (int i = -half; i <= half; i++) {
            wallColumn(i, half, i);
            wallColumn(i, half - 1, i);
            wallColumn(i, -half, i);
            wallColumn(i, -half + 1, i);
            wallColumn(half, i, i);
            wallColumn(half - 1, i, i);
            wallColumn(-half, i, i);
            wallColumn(-half + 1, i, i);
        }
    }

    private void tower(int tx, int tz) {
        for (int ox = -3; ox <= 3; ox++) {
            for (int oz = -3; oz <= 3; oz++) {
                boolean edge = Math.abs(ox) == 3 || Math.abs(oz) == 3;
                boolean corner = Math.abs(ox) == 3 && Math.abs(oz) == 3;
                for (int dy = 1; dy <= 22; dy++) {
                    Material m;
                    if (corner) {
                        m = Material.POLISHED_BLACKSTONE_BRICKS;
                    } else if (edge) {
                        m = (dy % 6 == 3 && (ox == 0 || oz == 0)) ? Material.SEA_LANTERN : Material.STONE_BRICKS;
                    } else {
                        m = Material.STONE;
                    }
                    set(tx + ox, baseY + dy, tz + oz, m);
                }
            }
        }
        for (int k = 0; k < 5; k++) {
            int ext = 4 - k;
            for (int ox = -ext; ox <= ext; ox++) {
                for (int oz = -ext; oz <= ext; oz++) {
                    set(tx + ox, baseY + 23 + k, tz + oz, Material.RED_NETHER_BRICKS);
                }
            }
        }
        for (int dy = 28; dy <= 31; dy++) {
            set(tx, baseY + dy, tz, Material.END_ROD);
        }
    }

    // ---------- Constructions : colisee, avenues, aires d'apparition ----------

    private void coliseum() {
        java.util.Set<Long> done = new java.util.HashSet<>();
        for (double a = 0; a < 360.0; a += 0.4) {
            double rad = Math.toRadians(a);
            for (double rr = 14.0; rr <= 15.6; rr += 0.5) {
                int dx = (int) Math.round(Math.cos(rad) * rr);
                int dz = (int) Math.round(Math.sin(rad) * rr);
                if (!done.add(((long) dx << 32) ^ (dz & 0xFFFFFFFFL))) {
                    continue;
                }
                if (Math.abs(dx) <= 3 || Math.abs(dz) <= 3) {
                    continue; // 4 grandes portes sur les avenues
                }
                int hgt = 5 + (((dx + dz) % 3 == 0) ? 1 : 0);
                double r = hash(seed + 6, dx, dz);
                Material m = r < 0.2 ? Material.CRACKED_STONE_BRICKS : (r < 0.4 ? Material.MOSSY_STONE_BRICKS : Material.STONE_BRICKS);
                for (int dy = 1; dy <= hgt; dy++) {
                    set(dx, baseY + dy, dz, m);
                }
            }
        }
        for (int i = 0; i < 12; i++) {
            double rad = Math.toRadians(i * 30.0 + 15.0);
            int dx = (int) Math.round(Math.cos(rad) * 17.5);
            int dz = (int) Math.round(Math.sin(rad) * 17.5);
            pillar(dx, baseY, dz, 9);
        }
    }

    private void lamp(int dx, int dz) {
        int g = groundTop(dx, dz);
        for (int dy = 1; dy <= 4; dy++) {
            set(dx, g + dy, dz, Material.POLISHED_BLACKSTONE_WALL);
        }
        set(dx, g + 5, dz, Material.LANTERN);
    }

    private void padDecor(int px, int pz) {
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int dx = px + sx * 5;
                int dz = pz + sz * 5;
                int g = groundTop(dx, dz);
                for (int dy = 1; dy <= 3; dy++) {
                    set(dx, g + dy, dz, Material.POLISHED_BLACKSTONE_WALL);
                }
                set(dx, g + 4, dz, Material.SEA_LANTERN);
            }
        }
    }

    /** Porte torii qui enjambe une avenue. alongX = true : la porte s'etend sur l'axe X. */
    private void torii(int tx, int tz, boolean alongX, int halfW) {
        for (int w = 0; w <= 1; w++) {
            for (int dy = 1; dy <= 9; dy++) {
                setUW(tx, tz, alongX, -halfW, w, baseY + dy, Material.RED_CONCRETE);
                setUW(tx, tz, alongX, halfW, w, baseY + dy, Material.RED_CONCRETE);
            }
            for (int u = -halfW; u <= halfW; u++) {
                setUW(tx, tz, alongX, u, w, baseY + 7, Material.RED_CONCRETE);
                setUW(tx, tz, alongX, u, w, baseY + 10, Material.RED_CONCRETE);
            }
            for (int u = -halfW - 3; u <= halfW + 3; u++) {
                setUW(tx, tz, alongX, u, w, baseY + 11, Material.BLACK_CONCRETE);
            }
        }
        setUW(tx, tz, alongX, 0, 0, baseY + 8, Material.GOLD_BLOCK);
        setUW(tx, tz, alongX, 0, 1, baseY + 8, Material.GOLD_BLOCK);
        for (int u = -halfW - 3; u <= halfW + 3; u += halfW + 3) {
            setUW(tx, tz, alongX, u, 0, baseY + 12, Material.LANTERN);
        }
    }

    private void setUW(int tx, int tz, boolean alongX, int u, int w, int y, Material material) {
        if (alongX) {
            set(tx + u, y, tz + w, material);
        } else {
            set(tx + w, y, tz + u, material);
        }
    }

    // ---------- Constructions : decors des quartiers ----------

    private void pillar(int dx, int y, int dz, int height) {
        for (int ox = -1; ox <= 1; ox++) {
            for (int oz = -1; oz <= 1; oz++) {
                set(dx + ox, y + 1, dz + oz, Material.COBBLESTONE);
            }
        }
        for (int dy = 1; dy <= height; dy++) {
            double r = hash(seed + 8, dx * 31 + dy, dz);
            Material m = dy == height ? Material.CHISELED_STONE_BRICKS
                    : (r < 0.25 ? Material.CRACKED_STONE_BRICKS : (r < 0.5 ? Material.MOSSY_STONE_BRICKS : Material.STONE_BRICKS));
            set(dx, y + dy, dz, m);
        }
    }

    private void spire(int dx, int dz, int height, Material main, Material tip) {
        int g = groundTop(dx, dz);
        for (int dy = 1; dy <= height; dy++) {
            int rad = dy < height * 0.4 ? 2 : (dy < height * 0.75 ? 1 : 0);
            for (int ox = -rad; ox <= rad; ox++) {
                for (int oz = -rad; oz <= rad; oz++) {
                    if (Math.abs(ox) + Math.abs(oz) > rad + (rad == 2 ? 1 : 0)) {
                        continue;
                    }
                    set(dx + ox, g + dy, dz + oz, dy == height ? tip : main);
                }
            }
        }
    }

    private void ruinWall(int dx, int dz) {
        boolean alongX = hash(seed + 12, dx, dz) < 0.5;
        int len = 6 + (int) (hash(seed + 13, dx, dz) * 6);
        for (int i = -len / 2; i <= len / 2; i++) {
            int wx = alongX ? dx + i : dx;
            int wz = alongX ? dz : dz + i;
            int ground = groundTop(wx, wz);
            int hgt = 2 + (i % 3 == 0 ? 1 : 0);
            for (int dy = 1; dy <= hgt; dy++) {
                set(wx, ground + dy, wz, hash(seed + 14, wx, wz) < 0.3 ? Material.MOSSY_STONE_BRICKS : Material.STONE_BRICKS);
            }
        }
    }

    private void arch(int dx, int dz) {
        int g = groundTop(dx, dz);
        for (int dy = 1; dy <= 7; dy++) {
            set(dx - 3, g + dy, dz, Material.STONE_BRICKS);
            set(dx + 3, g + dy, dz, Material.MOSSY_STONE_BRICKS);
        }
        for (int ox = -3; ox <= 3; ox++) {
            set(dx + ox, g + 8, dz, ox == 0 ? Material.CHISELED_STONE_BRICKS : Material.STONE_BRICKS);
        }
    }

    private void cherryTree(int dx, int dz) {
        int g = groundTop(dx, dz);
        int trunk = 5 + (int) (hash(seed + 15, dx, dz) * 3);
        for (int dy = 1; dy <= trunk; dy++) {
            set(dx, g + dy, dz, Material.CHERRY_LOG);
        }
        Leaves leaves = (Leaves) Material.CHERRY_LEAVES.createBlockData();
        leaves.setPersistent(true);
        int top = g + trunk;
        for (int ox = -3; ox <= 3; ox++) {
            for (int oy = -2; oy <= 3; oy++) {
                for (int oz = -3; oz <= 3; oz++) {
                    if (ox * ox + oy * oy * 1.6 + oz * oz > 10.5 || (ox == 0 && oz == 0 && oy <= 0)) {
                        continue;
                    }
                    int y = top + oy;
                    if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
                        continue;
                    }
                    Block block = world.getBlockAt(cx + dx + ox, y, cz + dz + oz);
                    if (block.getType() == Material.AIR) {
                        block.setBlockData(leaves, false);
                    }
                }
            }
        }
    }

    private void stoneLantern(int dx, int dz) {
        int g = groundTop(dx, dz);
        set(dx, g + 1, dz, Material.STONE_BRICK_WALL);
        set(dx, g + 2, dz, Material.STONE_BRICK_WALL);
        set(dx, g + 3, dz, Material.LANTERN);
    }

    // ---------- Liste des travaux ----------

    private boolean farFromPads(int x, int z, double min) {
        for (int[] p : pads) {
            if (Math.hypot(x - p[0], z - p[1]) < min) {
                return false;
            }
        }
        return true;
    }

    private boolean okSpot(int x, int z) {
        if (Math.min(Math.abs(x), Math.abs(z)) < 12 || Math.hypot(x, z) < 30) {
            return false;
        }
        if (Math.max(Math.abs(x), Math.abs(z)) > half - 12 || !farFromPads(x, z, 10)) {
            return false;
        }
        return groundTop(x, z) > sea + 1;
    }

    private List<Runnable> collectFeatures() {
        List<Runnable> jobs = new ArrayList<>();
        jobs.add(this::perimeter);
        int t = half - 6;
        jobs.add(() -> tower(t, t));
        jobs.add(() -> tower(-t, t));
        jobs.add(() -> tower(t, -t));
        jobs.add(() -> tower(-t, -t));
        jobs.add(this::coliseum);
        for (int[] p : pads) {
            jobs.add(() -> padDecor(p[0], p[1]));
        }
        int[] steps = {20, 32, 44, 56, 68, 80};
        for (int k : steps) {
            jobs.add(() -> {
                lamp(7, k);
                lamp(-7, k);
                lamp(7, -k);
                lamp(-7, -k);
                lamp(k, 7);
                lamp(k, -7);
                lamp(-k, 7);
                lamp(-k, -7);
            });
        }
        int gate = 40;
        jobs.add(() -> torii(0, gate, true, 8));
        jobs.add(() -> torii(0, -gate, true, 8));
        jobs.add(() -> torii(gate, 0, false, 8));
        jobs.add(() -> torii(-gate, 0, false, 8));

        // volcan : pointes d'obsidienne autour du cratere
        for (int i = 0; i < 7; i++) {
            double a = i * (Math.PI * 2 / 7) + hash(seed + 40, i, 0);
            double r = 13 + hash(seed + 41, i, 0) * 9;
            int x = (int) Math.round(qc + Math.cos(a) * r);
            int z = (int) Math.round(-qc + Math.sin(a) * r);
            int h = 6 + (int) (hash(seed + 42, i, 0) * 6);
            if (Math.min(Math.abs(x), Math.abs(z)) < 12 || Math.max(Math.abs(x), Math.abs(z)) > half - 12) {
                continue;
            }
            jobs.add(() -> spire(x, z, h, Material.OBSIDIAN, Material.CRYING_OBSIDIAN));
        }
        // cristaux
        for (int i = 0; i < 18; i++) {
            int x = -(16 + (int) (hash(seed + 50, i, 1) * 72));
            int z = -(16 + (int) (hash(seed + 51, i, 2) * 72));
            if (!okSpot(x, z)) {
                continue;
            }
            int h = 8 + (int) (hash(seed + 52, i, 3) * 10);
            boolean sea2 = hash(seed + 53, i, 4) < 0.35;
            jobs.add(() -> spire(x, z, h, sea2 ? Material.PRISMARINE : Material.AMETHYST_BLOCK,
                    sea2 ? Material.SEA_LANTERN : Material.AMETHYST_CLUSTER));
        }
        // ruines
        for (int i = 0; i < 22; i++) {
            int x = qc + (int) ((hash(seed + 60, i, 1) - 0.5) * 52);
            int z = qc + (int) ((hash(seed + 61, i, 2) - 0.5) * 52);
            if (!okSpot(x, z)) {
                continue;
            }
            double type = hash(seed + 62, i, 3);
            if (type < 0.5) {
                int h = 4 + (int) (hash(seed + 63, i, 4) * 8);
                jobs.add(() -> pillar(x, groundTop(x, z), z, h));
            } else if (type < 0.8) {
                jobs.add(() -> ruinWall(x, z));
            } else {
                jobs.add(() -> arch(x, z));
            }
        }
        // jardin : cerisiers et lanternes de pierre
        for (int i = 0; i < 16; i++) {
            int x = -qc + (int) ((hash(seed + 70, i, 1) - 0.5) * 64);
            int z = qc + (int) ((hash(seed + 71, i, 2) - 0.5) * 64);
            if (!okSpot(x, z) || Math.hypot(x + qc, z - qc) < 18) {
                continue;
            }
            jobs.add(() -> cherryTree(x, z));
        }
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            int x = (int) Math.round(-qc + Math.cos(a) * 17);
            int z = (int) Math.round(qc + Math.sin(a) * 17);
            if (okSpot(x, z)) {
                jobs.add(() -> stoneLantern(x, z));
            }
        }
        return jobs;
    }

    // ---------- Lancement ----------

    public void start(Player admin, long newSeed, Integer height) {
        if (running) {
            admin.sendMessage(Component.text("Une génération est déjà en cours.", NamedTextColor.RED));
            return;
        }
        Location center = plugin.getArenaManager().center();
        if (center == null) {
            admin.sendMessage(Component.text("Définis d'abord le spawn ou l'arène (/setspawn ou /setarena).", NamedTextColor.RED));
            return;
        }
        int size = plugin.getArenaManager().size();
        if (size < 160) {
            admin.sendMessage(Component.text("La bordure doit faire au moins 160 blocs pour cette arène (actuellement " + size + ").", NamedTextColor.RED));
            return;
        }
        SpawnManager spawn = plugin.getSpawnManager();
        if (height == null && spawn.hasSpawn() && spawn.isAir() && spawn.getSpawn().getWorld().equals(admin.getWorld())
                && Math.abs(admin.getLocation().getY() - spawn.getSpawn().getY()) < 12) {
            admin.sendMessage(Component.text("Tu es dans le hub du ciel : va au sol, sous le hub, puis refais /arena generate.", NamedTextColor.RED));
            return;
        }
        world = center.getWorld();
        cx = center.getBlockX();
        cz = center.getBlockZ();
        baseY = height != null ? height : admin.getLocation().getBlockY() - 1;
        sea = baseY - 3;
        elevated = height != null;
        floating = elevated && world.getHighestBlockYAt(cx, cz) < baseY - 20;
        half = size / 2 - 2;
        qc = (int) Math.round(half * 0.63);
        int p1 = (int) Math.round(half * 0.61);
        int p2 = (int) Math.round(half * 0.82);
        pads = new int[][]{{p1, 0}, {-p1, 0}, {0, p1}, {0, -p1}, {p2, p2}, {-p2, p2}, {p2, -p2}, {-p2, -p2}};
        seed = newSeed;

        clearTop = Math.min(baseY + 44, world.getMaxHeight() - 2);
        if (spawn.hasSpawn() && spawn.isAir() && spawn.getSpawn().getWorld().equals(world)) {
            clearTop = Math.min(clearTop, spawn.getSpawn().getBlockY() - 8);
        }
        if (clearTop - baseY < 36 || baseY - (floating ? 52 : 12) < world.getMinHeight()) {
            admin.sendMessage(Component.text("Pas assez de hauteur ici : il faut au moins 45 blocs entre le sol de l'arène et le hub (monte le hub avec /setspawn air 150), et de la place en dessous.", NamedTextColor.RED));
            return;
        }

        List<int[]> columns = new ArrayList<>();
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                columns.add(new int[]{dx, dz});
            }
        }
        List<Runnable> jobs = collectFeatures();
        int perTick = Math.max(5, plugin.getConfig().getInt("arena.generate-columns-per-tick", 40));

        running = true;
        Bukkit.broadcast(Component.text("🛠 Génération de la nouvelle arène en cours (" + columns.size()
                + " colonnes). Éloignez-vous de la zone !", NamedTextColor.GOLD));
        admin.sendMessage(Component.text("Graine : " + seed + " (refais /arena generate " + seed + " pour la même arène).", NamedTextColor.GRAY));

        task = new BukkitRunnable() {
            int index = 0;
            int jobIndex = 0;

            @Override
            public void run() {
                if (index < columns.size()) {
                    int end = Math.min(columns.size(), index + perTick);
                    for (; index < end; index++) {
                        int[] c = columns.get(index);
                        buildColumn(c[0], c[1]);
                    }
                    if (index % (perTick * 20) < perTick && admin.isOnline()) {
                        admin.sendActionBar(Component.text("Génération : " + (index * 100 / columns.size()) + " %", NamedTextColor.GOLD));
                    }
                    return;
                }
                if (jobIndex < jobs.size()) {
                    int end = Math.min(jobs.size(), jobIndex + 2);
                    for (; jobIndex < end; jobIndex++) {
                        jobs.get(jobIndex).run();
                    }
                    return;
                }
                cancel();
                finish(admin);
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void finish(Player admin) {
        running = false;
        task = null;
        List<String> padList = new ArrayList<>();
        for (int[] p : pads) {
            padList.add(p[0] + "," + p[1]);
        }
        plugin.getConfig().set("arena.generated", true);
        plugin.getConfig().set("arena.base-y", baseY);
        plugin.getConfig().set("arena.pads", padList);
        plugin.saveConfig();
        plugin.getArenaReset().clearTracked();
        plugin.getArenaReset().unstickPlayers(world);
        plugin.getArenaManager().applyBorder();
        Bukkit.broadcast(Component.text("✔ Nouvelle arène générée !", NamedTextColor.GREEN));
        if (elevated && admin.isOnline()) {
            Location spot = plugin.getArenaManager().randomSpot();
            if (spot != null) {
                admin.teleport(spot);
            }
        }
        if (admin.isOnline()) {
            admin.sendMessage(Component.text("Arène prête. Le portail du spawn envoie les joueurs sur les 8 aires d'apparition.", NamedTextColor.GREEN));
        }
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        running = false;
    }

    /** Graine aleatoire pour /arena generate sans argument. */
    public static long randomSeed() {
        return ThreadLocalRandom.current().nextLong();
    }
}
