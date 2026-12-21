package pl.kranmc.core.modules.komendy;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import pl.kranmc.core.ModuleBase;
import pl.kranmc.core.modules.komendy.ModeNotice;
import pl.kranmc.core.modules.komendy.Vanish;

public class God
implements CommandExecutor,
TabCompleter,
Listener {
    private static final String MODE = "tryb nie\u015bmiertelno\u015bci";
    private final ModuleBase plugin;
    private final Vanish vanish;
    private final File file;
    private final Set<UUID> gods = ConcurrentHashMap.newKeySet();
    private final Map<UUID, BossBar> bars = new ConcurrentHashMap<UUID, BossBar>();

    public God(ModuleBase plugin, Vanish vanish) {
        this.plugin = plugin;
        this.vanish = vanish;
        this.file = new File(plugin.getDataFolder(), "gods.yml");
        this.load();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!this.isGod(p)) continue;
            this.showBar(p);
        }
    }

    private void showBar(Player p) {
        if (this.bars.containsKey(p.getUniqueId())) {
            return;
        }
        BossBar bar = Bukkit.createBossBar((String)(String.valueOf(ChatColor.GOLD) + String.valueOf(ChatColor.BOLD) + "\u2726 " + String.valueOf(ChatColor.YELLOW) + String.valueOf(ChatColor.BOLD) + "Jeste\u015b nie\u015bmiertelny" + String.valueOf(ChatColor.GOLD) + String.valueOf(ChatColor.BOLD) + " \u2726"), (BarColor)BarColor.YELLOW, (BarStyle)BarStyle.SOLID, (BarFlag[])new BarFlag[0]);
        bar.setProgress(1.0);
        bar.addPlayer(p);
        this.bars.put(p.getUniqueId(), bar);
    }

    private void hideBar(UUID id) {
        BossBar bar = this.bars.remove(id);
        if (bar != null) {
            bar.removeAll();
        }
    }

    private void load() {
        if (!this.file.exists()) {
            return;
        }
        for (String s : YamlConfiguration.loadConfiguration((File)this.file).getStringList("gods")) {
            try {
                this.gods.add(UUID.fromString(s));
            }
            catch (IllegalArgumentException illegalArgumentException) {}
        }
    }

    private synchronized void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        ArrayList<String> ids = new ArrayList<String>();
        for (UUID id : this.gods) {
            ids.add(id.toString());
        }
        cfg.set("gods", ids);
        try {
            this.plugin.getDataFolder().mkdirs();
            cfg.save(this.file);
        }
        catch (IOException ex) {
            this.plugin.getLogger().warning("Nie uda\u0142o si\u0119 zapisa\u0107 gods.yml: " + ex.getMessage());
        }
    }

    private boolean isGod(Player p) {
        return this.gods.contains(p.getUniqueId());
    }

    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        boolean on;
        Player target;
        if (args.length > 1) {
            ModeNotice.usage(sender, "/god [nick]");
            return true;
        }
        if (args.length == 1) {
            if (!sender.hasPermission("krancore.komendy.god.others")) {
                ModeNotice.err(sender, "Nie masz uprawnie\u0144 do zmiany trybu nie\u015bmiertelno\u015bci innym graczom.");
                return true;
            }
            target = this.vanish.find(sender, args[0]);
            if (target == null) {
                ModeNotice.err(sender, "Gracz " + args[0] + " nie jest online.");
                return true;
            }
        } else {
            if (!(sender instanceof Player)) {
                ModeNotice.err(sender, "Podaj nick gracza: /god <nick>");
                return true;
            }
            Player p = (Player)sender;
            target = p;
        }
        if (this.gods.remove(target.getUniqueId())) {
            on = false;
        } else {
            this.gods.add(target.getUniqueId());
            on = true;
            target.setFireTicks(0);
        }
        this.save();
        if (on) {
            this.showBar(target);
        } else {
            this.hideBar(target.getUniqueId());
        }
        if (sender.equals((Object)target)) {
            ModeNotice.self(target, MODE, on);
        } else {
            ModeNotice.other(sender, target, MODE, on);
        }
        return true;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent ev) {
        if (this.isGod(ev.getPlayer())) {
            this.showBar(ev.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent ev) {
        this.hideBar(ev.getPlayer().getUniqueId());
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void onDamage(EntityDamageEvent ev) {
        Player p;
        Entity entity = ev.getEntity();
        if (!(entity instanceof Player) || !this.isGod(p = (Player)entity)) {
            return;
        }
        EntityDamageEvent.DamageCause cause = ev.getCause();
        if (cause == EntityDamageEvent.DamageCause.VOID || cause == EntityDamageEvent.DamageCause.KILL) {
            return;
        }
        ev.setCancelled(true);
        p.setFireTicks(0);
    }

    @EventHandler(priority=EventPriority.HIGHEST, ignoreCancelled=true)
    public void onHunger(FoodLevelChangeEvent ev) {
        Player p;
        HumanEntity humanEntity = ev.getEntity();
        if (humanEntity instanceof Player && this.isGod(p = (Player)humanEntity) && ev.getFoodLevel() < p.getFoodLevel()) {
            ev.setCancelled(true);
        }
    }

    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        ArrayList<String> out = new ArrayList<String>();
        if (args.length == 1 && sender.hasPermission("krancore.komendy.god.others")) {
            String last = args[0].toLowerCase(Locale.ROOT);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!this.vanish.canSee(sender, p) || !p.getName().toLowerCase(Locale.ROOT).startsWith(last)) continue;
                out.add(p.getName());
            }
        }
        return out;
    }
}

