package pl.kranmc.core.modules.deathbackup;

import java.util.ArrayList;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.modules.deathbackup.DeathBackupPlugin;
import pl.kranmc.core.modules.deathbackup.ItemCleaner;

public class CleanupListener
implements Listener {
    private final DeathBackupPlugin plugin;

    public CleanupListener(DeathBackupPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        ItemCleaner cleaner = this.plugin.cleaner();
        if (!cleaner.hasPending()) {
            return;
        }
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(this.plugin.core(), () -> {
            if (p.isOnline()) {
                cleaner.cleanPlayer(p, cleaner.pendingIds());
            }
        }, 20L);
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        ItemCleaner cleaner = this.plugin.cleaner();
        if (e.isNewChunk() || !cleaner.hasPending()) {
            return;
        }
        Chunk chunk = e.getChunk();
        Bukkit.getScheduler().runTask(this.plugin.core(), () -> {
            if (chunk.isLoaded()) {
                cleaner.cleanChunk(chunk, cleaner.pendingIds());
            }
        });
    }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        ItemCleaner cleaner = this.plugin.cleaner();
        if (!cleaner.hasPending()) {
            return;
        }
        ArrayList entities = new ArrayList(e.getEntities());
        Bukkit.getScheduler().runTask(this.plugin.core(), () -> {
            Set<Long> ids = cleaner.pendingIds();
            cleaner.cleanEntities(entities, ids);
        });
    }
}

