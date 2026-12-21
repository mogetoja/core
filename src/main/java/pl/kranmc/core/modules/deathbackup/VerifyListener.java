package pl.kranmc.core.modules.deathbackup;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.modules.deathbackup.DeathBackupPlugin;

public class VerifyListener
implements Listener {
    private final DeathBackupPlugin plugin;

    public VerifyListener(DeathBackupPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (!p.hasPermission("krancore.backup.verify")) {
            return;
        }
        Bukkit.getScheduler().runTaskLater(this.plugin.core(), () -> {
            if (!p.isOnline()) {
                return;
            }
            int count = this.plugin.manager().allPending().size();
            if (count > 0) {
                this.plugin.sendClickable(p, "\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7eMasz \u00a7f" + count + " \u00a7ebackupow do zweryfikowania. ", "\u00a7a\u00a7l[OTWORZ /backup-verify]");
            }
        }, 60L);
    }
}

