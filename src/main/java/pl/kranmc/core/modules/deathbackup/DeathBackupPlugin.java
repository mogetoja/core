package pl.kranmc.core.modules.deathbackup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.ModuleBase;
import pl.kranmc.core.modules.deathbackup.BackupEntry;
import pl.kranmc.core.modules.deathbackup.BackupManager;
import pl.kranmc.core.modules.deathbackup.BarManager;
import pl.kranmc.core.modules.deathbackup.CleanupListener;
import pl.kranmc.core.modules.deathbackup.DeathListener;
import pl.kranmc.core.modules.deathbackup.DiscordLog;
import pl.kranmc.core.modules.deathbackup.ItemCleaner;
import pl.kranmc.core.modules.deathbackup.MenuListener;
import pl.kranmc.core.modules.deathbackup.Menus;
import pl.kranmc.core.modules.deathbackup.VerifyListener;

public class DeathBackupPlugin
extends ModuleBase
implements TabExecutor {
    public static final String PREFIX = "\u00a78[\u00a7cBackup\u00a78] \u00a7r";
    public static final String PERM_NADAJ = "krancore.backup.nadaj";
    public static final String PERM_ODBIERZ = "krancore.backup.odbierz";
    public static final String PERM_VERIFY = "krancore.backup.verify";
    public static final String PERM_BYPASS = "krancore.backup.verify.bypass";
    public static final String PERM_HISTORY = "krancore.backup.history";
    public static final String PERM_ALERTS = "krancore.backup.alerts";
    private BackupManager manager;
    private BarManager bars;
    private ItemCleaner cleaner;

    public void onEnable() {
        this.saveDefaultConfig();
        this.manager = new BackupManager(this);
        this.bars = new BarManager(this);
        this.cleaner = new ItemCleaner(this);
        Bukkit.getPluginManager().registerEvents((Listener)new DeathListener(this), this.core());
        Bukkit.getPluginManager().registerEvents((Listener)new MenuListener(this), this.core());
        Bukkit.getPluginManager().registerEvents((Listener)this.bars, this.core());
        Bukkit.getPluginManager().registerEvents((Listener)new CleanupListener(this), this.core());
        Bukkit.getPluginManager().registerEvents((Listener)new VerifyListener(this), this.core());
        for (Player p : Bukkit.getOnlinePlayers()) {
            this.bars.refresh(p.getUniqueId());
        }
        this.getCommand("backup").setExecutor((CommandExecutor)this);
        this.getCommand("backup").setTabCompleter((TabCompleter)this);
        this.getCommand("backup-odbierz").setExecutor((CommandExecutor)this);
        this.getCommand("backup-verify").setExecutor((CommandExecutor)this);
        this.getCommand("backup-history").setExecutor((CommandExecutor)this);
        this.getCommand("backup-history").setTabCompleter((TabCompleter)this);
        this.getLogger().info("DeathBackup wlaczony (limit 50 smierci na gracza).");
    }

    public void onDisable() {
        if (this.bars != null) {
            this.bars.removeAll();
        }
    }

    public BackupManager manager() {
        return this.manager;
    }

    public BarManager bars() {
        return this.bars;
    }

    public ItemCleaner cleaner() {
        return this.cleaner;
    }

    public void grantNow(UUID target, String targetName, BackupEntry entry, String requester, String verifier) {
        entry.granted = true;
        entry.claimed = false;
        entry.pendingVerify = false;
        entry.grantedBy = requester == null ? "" : requester;
        String string = entry.verifiedBy = verifier == null ? "" : verifier;
        if (!entry.verifiedBy.isBlank()) {
            entry.log("VERIFIED", entry.verifiedBy);
        }
        entry.log("GRANTED", entry.grantedBy);
        this.manager.save(target);
        Player online = Bukkit.getPlayer((UUID)target);
        if (online != null) {
            online.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7fAdministrator \u00a7c" + entry.grantedBy + " \u00a7fnadal Ci backup. Wpisz \u00a7e/backup-odbierz \u00a7faby go odebrac.");
        }
        this.bars.refresh(target);
        this.announceGrant(entry.grantedBy, targetName, entry.verifiedBy);
    }

    public void requestVerification(UUID target, String targetName, BackupEntry entry, String requester) {
        entry.pendingVerify = true;
        entry.granted = false;
        entry.claimed = false;
        entry.grantedBy = requester;
        entry.verifiedBy = "";
        entry.log("SENT", requester);
        this.manager.save(target);
        this.bars.refresh(target);
        this.announcePending(requester, targetName, entry);
    }

    public void rejectRequest(UUID target, String targetName, BackupEntry entry, String verifier) {
        Player r;
        String requester = entry.grantedBy;
        entry.log("REJECTED", verifier);
        entry.pendingVerify = false;
        entry.granted = false;
        entry.grantedBy = "";
        entry.verifiedBy = "";
        this.manager.save(target);
        this.alerts(PERM_ALERTS, "\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7c" + verifier + " \u00a7fodrzucil backup gracza \u00a7a" + targetName + " \u00a77(wystawil: \u00a7f" + (requester == null || requester.isBlank() ? "?" : requester) + "\u00a77)\u00a7f.");
        if (!(requester == null || requester.isBlank() || requester.equalsIgnoreCase(verifier) || (r = Bukkit.getPlayerExact((String)requester)) == null || r.hasPermission(PERM_ALERTS))) {
            r.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cTwoj backup dla gracza \u00a7a" + targetName + " \u00a7czostal odrzucony przez \u00a7f" + verifier + "\u00a7c.");
        }
        DiscordLog.rejected(this, targetName, requester, verifier);
    }

    private void alerts(String perm, String msg) {
        for (Player pl : Bukkit.getOnlinePlayers()) {
            if (!pl.hasPermission(perm)) continue;
            pl.sendMessage(msg);
        }
        Bukkit.getConsoleSender().sendMessage(msg);
    }

    public void announceGrant(String admin, String player, String verifier) {
        String extra = verifier == null || verifier.isBlank() ? "" : " \u00a77(zweryfikowal: \u00a7f" + verifier + "\u00a77)";
        this.alerts(PERM_ALERTS, "\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7fAdministrator \u00a7c" + admin + " \u00a7fnadal backupa dla gracza \u00a7a" + player + "\u00a7f." + extra);
        if (verifier == null || verifier.isBlank()) {
            DiscordLog.grant(this, player, admin);
        } else {
            DiscordLog.verified(this, player, admin, verifier);
        }
    }

    public void announceClaim(String player, String admin, BackupEntry entry) {
        String by = admin == null || admin.isBlank() ? "?" : admin;
        this.alerts(PERM_ALERTS, "\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7fGracz \u00a7a" + player + " \u00a7fodebral backup nadany przez administratora \u00a7c" + by + "\u00a7f.");
        DiscordLog.claim(this, player, admin, entry.verifiedBy);
    }

    public void announcePending(String requester, String player, BackupEntry entry) {
        String msg = "\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7eAdministrator \u00a7c" + requester + " \u00a7ewystawil backup dla gracza \u00a7a" + player + " \u00a7edo weryfikacji.";
        for (Player pl : Bukkit.getOnlinePlayers()) {
            if (pl.hasPermission(PERM_VERIFY)) {
                this.sendClickable(pl, msg + " ", "\u00a7a\u00a7l[OTWORZ /backup-verify]");
                continue;
            }
            if (!pl.hasPermission(PERM_ALERTS)) continue;
            pl.sendMessage(msg);
        }
        Bukkit.getConsoleSender().sendMessage(msg);
        DiscordLog.pending(this, player, requester);
    }

    public void sendClickable(Player p, String text, String button) {
        ArrayList<BaseComponent> parts = new ArrayList<BaseComponent>(Arrays.asList(TextComponent.fromLegacyText((String)text)));
        for (BaseComponent b : TextComponent.fromLegacyText((String)button)) {
            b.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/backup-verify"));
            parts.add(b);
        }
        p.spigot().sendMessage(parts.toArray(new BaseComponent[0]));
    }

    private Target resolve(Player p, String arg) {
        Player online = Bukkit.getPlayerExact((String)arg);
        if (online != null) {
            return new Target(online.getUniqueId(), online.getName());
        }
        OfflinePlayer off = Bukkit.getOfflinePlayer((String)arg);
        if (!this.manager.hasData(off.getUniqueId()) && !off.hasPlayedBefore()) {
            p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cNie znaleziono gracza \u00a7f" + arg + "\u00a7c.");
            return null;
        }
        return new Target(off.getUniqueId(), off.getName() != null ? off.getName() : arg);
    }

    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String name;
        if (!(sender instanceof Player)) {
            sender.sendMessage("Tylko dla graczy.");
            return true;
        }
        Player p = (Player)sender;
        switch (name = cmd.getName().toLowerCase(Locale.ROOT)) {
            case "backup-verify": {
                if (!p.hasPermission(PERM_VERIFY)) {
                    p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cBrak uprawnien.");
                    return true;
                }
                Menus.openVerify(this, p);
                break;
            }
            case "backup": {
                if (!p.hasPermission(PERM_NADAJ)) {
                    p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cBrak uprawnien.");
                    return true;
                }
                if (args.length < 1) {
                    p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cUzycie: /backup <nick>");
                    return true;
                }
                Target t = this.resolve(p, args[0]);
                if (t == null) break;
                Menus.openList(this, p, t.id(), t.name(), Menus.Mode.ADMIN);
                break;
            }
            case "backup-history": {
                if (!p.hasPermission(PERM_HISTORY)) {
                    p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cBrak uprawnien.");
                    return true;
                }
                if (args.length < 1) {
                    p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cUzycie: /backup-history <nick>");
                    return true;
                }
                Target t = this.resolve(p, args[0]);
                if (t == null) break;
                Menus.openHistory(this, p, t.id(), t.name());
                break;
            }
            default: {
                if (!p.hasPermission(PERM_ODBIERZ)) {
                    p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cBrak uprawnien.");
                    return true;
                }
                Menus.openList(this, p, p.getUniqueId(), p.getName(), Menus.Mode.CLAIM);
            }
        }
        return true;
    }

    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        String perm;
        ArrayList<String> out = new ArrayList<String>();
        String string = perm = cmd.getName().equalsIgnoreCase("backup-history") ? PERM_HISTORY : PERM_NADAJ;
        if (args.length != 1 || !sender.hasPermission(perm)) {
            return out;
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        for (Player pl : Bukkit.getOnlinePlayers()) {
            if (!pl.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) continue;
            out.add(pl.getName());
        }
        for (OfflinePlayer off : Bukkit.getOfflinePlayers()) {
            String n = off.getName();
            if (n == null || out.size() >= 30 || out.contains(n) || !n.toLowerCase(Locale.ROOT).startsWith(prefix)) continue;
            out.add(n);
        }
        return out;
    }

    private record Target(UUID id, String name) {
    }
}

