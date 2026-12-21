package pl.kranmc.core.modules.deathbackup;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import pl.kranmc.core.modules.deathbackup.BackupEntry;
import pl.kranmc.core.modules.deathbackup.DeathBackupPlugin;

public class BarManager
implements Listener {
    private static final String TITLE = "\u00a7a\u00a7lMasz do odebrania backup \u00a7r\u00a77aby odebrac wpisz \u00a7e/backup-odbierz";
    private final DeathBackupPlugin plugin;
    private final Map<UUID, BossBar> bars = new HashMap<UUID, BossBar>();

    public BarManager(DeathBackupPlugin plugin) {
        this.plugin = plugin;
    }

    public void refresh(UUID id) {
        Player p = Bukkit.getPlayer((UUID)id);
        if (p == null) {
            this.remove(id);
            return;
        }
        boolean pending = false;
        if (!p.hasPermission("krancore.backup.odbierz")) {
            this.remove(id);
            return;
        }
        for (BackupEntry e : this.plugin.manager().get(id)) {
            if (!e.granted || e.claimed) continue;
            pending = true;
            break;
        }
        if (pending) {
            if (!this.bars.containsKey(id)) {
                BossBar bar = Bukkit.createBossBar((String)TITLE, (BarColor)BarColor.GREEN, (BarStyle)BarStyle.SOLID, (BarFlag[])new BarFlag[0]);
                bar.setProgress(1.0);
                bar.addPlayer(p);
                this.bars.put(id, bar);
            }
        } else {
            this.remove(id);
        }
    }

    private void remove(UUID id) {
        BossBar bar = this.bars.remove(id);
        if (bar != null) {
            bar.removeAll();
        }
    }

    public void removeAll() {
        for (BossBar bar : this.bars.values()) {
            bar.removeAll();
        }
        this.bars.clear();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        this.refresh(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        this.remove(e.getPlayer().getUniqueId());
    }
}

