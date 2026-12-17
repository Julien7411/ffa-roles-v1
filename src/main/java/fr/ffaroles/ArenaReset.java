package fr.ffaroles;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reinitialisation de l'arene (blocs et eau) toutes les X minutes.
 * Principe : chaque bloc modifie pendant le cycle est memorise AVANT sa modification, puis remis a l'identique.
 */
public final class ArenaReset implements Listener {

    private final FFARolesPlugin plugin;
    private final Map<Long, BlockData> original = new HashMap<>();
    private List<Map.Entry<Long, BlockData>> queue = new ArrayList<>();
    private int queueIndex = 0;
    private World queueWorld;
    private BossBar bar;
    private BukkitTask timer;
    private BukkitTask restoreTask;
    private int total;
    private int left;

    public ArenaReset(FFARolesPlugin plugin) {
        this.plugin = plugin;
    }

    // ---------- Position compactee dans un long ----------

    private static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | ((y + 2048) & 0xFFF);
    }

    private static int unpackX(long k) {
        return (int) (k >> 38);
    }

    private static int unpackZ(long k) {
        return (int) (k << 26 >> 38);
    }

    private static int unpackY(long k) {
        return (int) (k & 0xFFF) - 2048;
    }

    // ---------- Suivi des modifications ----------

    /** Le bloc fait-il partie de la zone reinitialisee (arene, hors hub du ciel) ? */
    private boolean tracked(Block block) {
        Location c = plugin.getArenaManager().center();
        if (c == null || !block.getWorld().equals(c.getWorld())) {
            return false;
        }
        double half = plugin.getArenaManager().size() / 2.0 + 8.0;
        double dx = block.getX() + 0.5 - c.getX();
        double dz = block.getZ() + 0.5 - c.getZ();
        if (dx * dx + dz * dz > half * half) {
            return false;
        }
        SpawnManager spawn = plugin.getSpawnManager();
        if (spawn.hasSpawn() && spawn.isAir() && spawn.getSpawn().getWorld().equals(block.getWorld())) {
            double sx = block.getX() + 0.5 - spawn.getSpawn().getX();
            double sz = block.getZ() + 0.5 - spawn.getSpawn().getZ();
            if (Math.abs(sx) <= 14 && Math.abs(sz) <= 14 && block.getY() >= spawn.getSpawn().getBlockY() - 3) {
                return false;
            }
        }
        return true;
    }

    private void remember(Block block) {
        if (tracked(block)) {
            original.putIfAbsent(pack(block.getX(), block.getY(), block.getZ()), block.getBlockData());
        }
    }

    private void rememberState(BlockState state) {
        if (tracked(state.getBlock())) {
            original.putIfAbsent(pack(state.getX(), state.getY(), state.getZ()), state.getBlockData());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        remember(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (event instanceof BlockMultiPlaceEvent multi) {
            for (BlockState state : multi.getReplacedBlockStates()) {
                rememberState(state);
            }
        } else {
            rememberState(event.getBlockReplacedState());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        remember(event.getToBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        remember(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        remember(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        for (Block block : event.blockList()) {
            remember(block);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        for (Block block : event.blockList()) {
            remember(block);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        remember(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        remember(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent event) {
        remember(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onForm(BlockFormEvent event) {
        remember(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFade(BlockFadeEvent event) {
        remember(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLeavesDecay(LeavesDecayEvent event) {
        remember(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent event) {
        remember(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGrow(BlockGrowEvent event) {
        remember(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onStructureGrow(StructureGrowEvent event) {
        for (BlockState state : event.getBlocks()) {
            remember(state.getBlock());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        BlockFace face = event.getDirection();
        remember(event.getBlock().getRelative(face));
        for (Block block : event.getBlocks()) {
            remember(block);
            remember(block.getRelative(face));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        BlockFace back = event.getDirection().getOppositeFace();
        for (Block block : event.getBlocks()) {
            remember(block);
            remember(block.getRelative(back));
        }
    }

    // ---------- Minuteur et barre de boss ----------

    public int getSecondsLeft() {
        return left;
    }

    /** Oublie les modifications en cours (apres une generation : la nouvelle arene devient la reference). */
    public void clearTracked() {
        original.clear();
    }

    public void unstickPlayers(World world) {
        for (Player player : world.getPlayers()) {
            unstick(player);
        }
    }

    public int trackedCount() {
        return original.size();
    }

    public void start() {
        stop();
        total = Math.max(0, plugin.getConfig().getInt("arena.reset-minutes", 5)) * 60;
        if (total <= 0) {
            return;
        }
        left = total;
        bar = BossBar.bossBar(Component.text(""), 1f, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
        timer = new BukkitRunnable() {
            @Override
            public void run() {
                tick();
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    private void tick() {
        left--;
        if (left <= 0) {
            resetNow();
            left = total;
        }
        if (left == 30 || left == 10 || (left >= 1 && left <= 5)) {
            Bukkit.broadcast(Component.text("♻ L'arène se réinitialise dans " + left + " s !", NamedTextColor.YELLOW));
        }
        bar.name(Component.text(String.format("Réinitialisation de l'arène : %d:%02d", left / 60, left % 60),
                left <= 30 ? NamedTextColor.RED : NamedTextColor.GREEN));
        bar.progress(Math.max(0f, Math.min(1f, left / (float) total)));
        bar.color(left <= 30 ? BossBar.Color.RED : BossBar.Color.GREEN);
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.showBossBar(bar);
        }
    }

    private void stop() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
        if (bar != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.hideBossBar(bar);
            }
            bar = null;
        }
    }

    // ---------- Restauration ----------

    /** Remet tous les blocs modifies a leur etat d'origine, par paquets pour ne pas faire laguer. */
    public void resetNow() {
        if (restoreTask != null) {
            return;
        }
        Location c = plugin.getArenaManager().center();
        if (c == null || original.isEmpty()) {
            return;
        }
        queue = new ArrayList<>(original.entrySet());
        original.clear();
        queueIndex = 0;
        queueWorld = c.getWorld();
        int perTick = Math.max(200, plugin.getConfig().getInt("arena.reset-blocks-per-tick", 2000));
        Bukkit.broadcast(Component.text("♻ Réinitialisation de l'arène en cours (" + queue.size() + " blocs)...",
                NamedTextColor.GOLD));

        restoreTask = new BukkitRunnable() {
            @Override
            public void run() {
                restoreBatch(perTick);
                if (queueIndex >= queue.size()) {
                    cancel();
                    restoreTask = null;
                    finish();
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void restoreBatch(int count) {
        int end = Math.min(queue.size(), queueIndex + count);
        for (; queueIndex < end; queueIndex++) {
            Map.Entry<Long, BlockData> entry = queue.get(queueIndex);
            long key = entry.getKey();
            Block block = queueWorld.getBlockAt(unpackX(key), unpackY(key), unpackZ(key));
            if (!block.getBlockData().equals(entry.getValue())) {
                block.setBlockData(entry.getValue(), false);
            }
        }
    }

    private void finish() {
        World world = queueWorld;
        Location c = plugin.getArenaManager().center();
        if (world == null || c == null) {
            return;
        }
        double half = plugin.getArenaManager().size() / 2.0 + 8.0;
        for (Item item : world.getEntitiesByClass(Item.class)) {
            if (item.getLocation().distanceSquared(c.clone().add(0, item.getLocation().getY(), 0)) <= half * half) {
                item.remove();
            }
        }
        for (ExperienceOrb orb : world.getEntitiesByClass(ExperienceOrb.class)) {
            orb.remove();
        }
        for (Player player : world.getPlayers()) {
            unstick(player);
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.4f);
        }
        Bukkit.broadcast(Component.text("✔ Arène réinitialisée : blocs et eau remis en place.", NamedTextColor.GREEN));
    }

    /** Sort un joueur d'un bloc dans lequel il se retrouve coince apres la restauration. */
    private void unstick(Player player) {
        Location l = player.getLocation();
        if (l.getBlock().isPassable() && player.getEyeLocation().getBlock().isPassable()) {
            return;
        }
        Location up = l.clone();
        for (int i = 0; i < 80; i++) {
            up.add(0, 1, 0);
            if (up.getBlock().isPassable() && up.clone().add(0, 1, 0).getBlock().isPassable()) {
                player.teleport(up);
                return;
            }
        }
    }

    /** A l'arret du serveur : tout remettre en place tout de suite, pour redemarrer avec une arene propre. */
    public void shutdown() {
        stop();
        if (restoreTask != null) {
            restoreTask.cancel();
            restoreTask = null;
            restoreBatch(queue.size());
        }
        Location c = plugin.getArenaManager().center();
        if (c != null && !original.isEmpty()) {
            queue = new ArrayList<>(original.entrySet());
            original.clear();
            queueIndex = 0;
            queueWorld = c.getWorld();
            restoreBatch(queue.size());
        }
    }
}
