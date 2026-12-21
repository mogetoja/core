package pl.kranmc.core.modules.komendy;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerListPingEvent;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.ModuleBase;
import pl.kranmc.core.modules.komendy.ModeNotice;

public class Vanish
implements CommandExecutor,
TabCompleter,
Listener {
    public static final String BYPASS = "krancore.komendy.vanish.bypass";
    private final ModuleBase plugin;
    private final File file;
    private final Set<UUID> vanished = ConcurrentHashMap.newKeySet();
    private static final String ACTION_BAR_TEXT = String.valueOf(ChatColor.DARK_GRAY) + "\u25c6 " + String.valueOf(ChatColor.AQUA) + String.valueOf(ChatColor.BOLD) + "Jeste\u015b niewidzialny" + String.valueOf(ChatColor.RESET) + String.valueOf(ChatColor.GRAY) + " dla innych graczy" + String.valueOf(ChatColor.DARK_GRAY) + " \u25c6";
    private static final String MODE = "tryb niewidzialno\u015bci";

    public Vanish(ModuleBase plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "vanished.yml");
        this.load();
    }

    private void load() {
        if (!this.file.exists()) {
            return;
        }
        for (String s : YamlConfiguration.loadConfiguration((File)this.file).getStringList("vanished")) {
            try {
                this.vanished.add(UUID.fromString(s));
            }
            catch (IllegalArgumentException illegalArgumentException) {}
        }
    }

    private synchronized void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        ArrayList<String> ids = new ArrayList<String>();
        for (UUID id : this.vanished) {
            ids.add(id.toString());
        }
        cfg.set("vanished", ids);
        try {
            this.plugin.getDataFolder().mkdirs();
            cfg.save(this.file);
        }
        catch (IOException ex) {
            this.plugin.getLogger().warning("Nie uda\u0142o si\u0119 zapisa\u0107 vanished.yml: " + ex.getMessage());
        }
    }

    public boolean isVanished(Player p) {
        return this.vanished.contains(p.getUniqueId());
    }

    public boolean canSee(CommandSender viewer, Player target) {
        Player v;
        if (!this.isVanished(target)) {
            return true;
        }
        if (viewer instanceof Player && (v = (Player)viewer).getUniqueId().equals(target.getUniqueId())) {
            return true;
        }
        return viewer.hasPermission(BYPASS);
    }

    public Player find(CommandSender viewer, String name) {
        Player p = Bukkit.getPlayerExact((String)name);
        return p != null && this.canSee(viewer, p) ? p : null;
    }

    private void hideFromEveryone(Player target) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals((Object)target) || other.hasPermission(BYPASS)) continue;
            other.hidePlayer(this.plugin.core(), target);
        }
    }

    private void showToEveryone(Player target) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals((Object)target)) continue;
            other.showPlayer(this.plugin.core(), target);
        }
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(this.plugin.core(), this::refresh, 20L, 20L);
    }

    private void actionBar(Player p, String text) {
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText((String)text));
    }

    private void refresh() {
        if (this.vanished.isEmpty()) {
            return;
        }
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (!this.isVanished(target)) continue;
            this.actionBar(target, ACTION_BAR_TEXT);
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (viewer.equals((Object)target)) continue;
                boolean shouldSee = viewer.hasPermission(BYPASS);
                boolean sees = viewer.canSee(target);
                if (shouldSee && !sees) {
                    viewer.showPlayer(this.plugin.core(), target);
                    continue;
                }
                if (shouldSee || !sees) continue;
                viewer.hidePlayer(this.plugin.core(), target);
            }
        }
    }

    private boolean toggle(Player p) {
        if (this.vanished.remove(p.getUniqueId())) {
            this.save();
            this.showToEveryone(p);
            return false;
        }
        this.vanished.add(p.getUniqueId());
        this.save();
        this.hideFromEveryone(p);
        return true;
    }

    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        boolean on;
        Player target;
        if (args.length > 1) {
            ModeNotice.usage(sender, "/vanish [nick]");
            return true;
        }
        if (args.length == 1) {
            if (!sender.hasPermission("krancore.komendy.vanish.others")) {
                ModeNotice.err(sender, "Nie masz uprawnie\u0144 do zmiany trybu niewidzialno\u015bci innym graczom.");
                return true;
            }
            target = this.find(sender, args[0]);
            if (target == null) {
                ModeNotice.err(sender, "Gracz " + args[0] + " nie jest online.");
                return true;
            }
        } else {
            if (!(sender instanceof Player)) {
                ModeNotice.err(sender, "Podaj nick gracza: /vanish <nick>");
                return true;
            }
            Player p = (Player)sender;
            target = p;
        }
        this.actionBar(target, (on = this.toggle(target)) ? ACTION_BAR_TEXT : "");
        if (sender.equals((Object)target)) {
            ModeNotice.self(target, MODE, on);
        } else {
            ModeNotice.other(sender, target, MODE, on);
        }
        return true;
    }

    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        ArrayList<String> out = new ArrayList<String>();
        if (args.length == 1 && sender.hasPermission("krancore.komendy.vanish.others")) {
            String last = args[0].toLowerCase(Locale.ROOT);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!this.canSee(sender, p) || !p.getName().toLowerCase(Locale.ROOT).startsWith(last)) continue;
                out.add(p.getName());
            }
        }
        return out;
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent ev) {
        Player p = ev.getPlayer();
        if (!p.hasPermission(BYPASS)) {
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (other.equals((Object)p) || !this.isVanished(other)) continue;
                p.hidePlayer(this.plugin.core(), other);
            }
        }
        if (this.isVanished(p)) {
            ev.setJoinMessage(null);
            this.hideFromEveryone(p);
            p.sendMessage(String.valueOf(ChatColor.GREEN) + "\u2714 " + String.valueOf(ChatColor.GRAY) + "Jeste\u015b w trybie " + String.valueOf(ChatColor.AQUA) + "vanish" + String.valueOf(ChatColor.GRAY) + ". Wpisz " + String.valueOf(ChatColor.WHITE) + "/vanish" + String.valueOf(ChatColor.GRAY) + ", \u017ceby si\u0119 pokaza\u0107.");
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent ev) {
        if (this.isVanished(ev.getPlayer())) {
            ev.setQuitMessage(null);
        }
    }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent ev) {
        if (this.isVanished(ev.getEntity())) {
            ev.setDeathMessage(null);
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void onTarget(EntityTargetLivingEntityEvent ev) {
        Player p;
        LivingEntity livingEntity = ev.getTarget();
        if (livingEntity instanceof Player && this.isVanished(p = (Player)livingEntity)) {
            ev.setCancelled(true);
        }
    }

    @EventHandler
    public void onPing(ServerListPingEvent ev) {
        try {
            Iterator it = ev.iterator();
            while (it.hasNext()) {
                if (!this.isVanished((Player)it.next())) continue;
                it.remove();
            }
        }
        catch (UnsupportedOperationException unsupportedOperationException) {
            // empty catch block
        }
    }
}

