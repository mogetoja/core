package pl.kranmc.core.modules.komendy;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import pl.kranmc.core.ModuleBase;
import pl.kranmc.core.modules.komendy.Vanish;

public class Punishments
implements CommandExecutor,
TabCompleter,
Listener {
    private static final String PREFIX = "";
    private static final String DEFAULT_REASON = "Brak powodu";
    private static final Pattern IPV4 = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");
    private static final Pattern DURATION_PART = Pattern.compile("(\\d{1,9})([smhdw])");
    private static final long MAX_DURATION_MS = 315360000000L;
    private static final Set<String> MUTED_COMMANDS = Set.of("msg", "tell", "w", "whisper", "m", "t", "r", "reply", "me", "say", "pm", "emsg", "minecraft:msg", "minecraft:tell", "minecraft:w", "minecraft:me", "minecraft:say", "komendy:msg", "komendy:r", "etell", "ewhisper", "er", "ereply", "essentials:msg", "essentials:tell", "essentials:w", "essentials:whisper", "essentials:m", "essentials:t", "essentials:pm", "essentials:emsg", "essentials:etell", "essentials:ewhisper", "essentials:r", "essentials:reply", "essentials:er", "essentials:ereply");
    private final ModuleBase plugin;
    private final File file;
    private final List<Entry> entries = new CopyOnWriteArrayList<Entry>();
    private final Vanish vanish;

    public Punishments(ModuleBase plugin, Vanish vanish) {
        this.plugin = plugin;
        this.vanish = vanish;
        this.file = new File(plugin.getDataFolder(), "punishments.yml");
        this.load();
    }

    private void load() {
        this.entries.clear();
        if (!this.file.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration((File)this.file);
        ConfigurationSection sec = cfg.getConfigurationSection("entries");
        if (sec == null) {
            return;
        }
        for (String key : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(key);
            if (s == null) continue;
            try {
                Entry e = new Entry();
                e.type = Type.valueOf(s.getString("type", "BAN"));
                e.ip = s.getBoolean("ip");
                e.target = s.getString("target", PREFIX);
                e.display = s.getString("display", e.target);
                e.uuid = s.getString("uuid");
                e.expires = s.getLong("expires");
                e.reason = s.getString("reason", DEFAULT_REASON);
                e.by = s.getString("by", "Konsola");
                if (e.target.isEmpty() || !e.active()) continue;
                this.entries.add(e);
            }
            catch (IllegalArgumentException illegalArgumentException) {}
        }
    }

    private synchronized void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        int i = 0;
        for (Entry e : this.entries) {
            if (!e.active()) continue;
            String p = "entries." + i++ + ".";
            cfg.set(p + "type", (Object)e.type.name());
            cfg.set(p + "ip", (Object)e.ip);
            cfg.set(p + "target", (Object)e.target);
            cfg.set(p + "display", (Object)e.display);
            cfg.set(p + "uuid", (Object)e.uuid);
            cfg.set(p + "expires", (Object)e.expires);
            cfg.set(p + "reason", (Object)e.reason);
            cfg.set(p + "by", (Object)e.by);
        }
        try {
            this.plugin.getDataFolder().mkdirs();
            cfg.save(this.file);
        }
        catch (IOException ex) {
            this.plugin.getLogger().warning("Nie uda\u0142o si\u0119 zapisa\u0107 punishments.yml: " + ex.getMessage());
        }
    }

    private void ok(CommandSender s, String msg) {
        s.sendMessage(String.valueOf(ChatColor.GREEN) + "\u2714 " + String.valueOf(ChatColor.GRAY) + msg);
    }

    private void err(CommandSender s, String msg) {
        s.sendMessage(String.valueOf(ChatColor.RED) + "\u2718 " + String.valueOf(ChatColor.GRAY) + msg);
    }

    private void usage(CommandSender s, String msg) {
        s.sendMessage(String.valueOf(ChatColor.YELLOW) + "\u27a4 " + String.valueOf(ChatColor.GRAY) + "U\u017cycie: " + String.valueOf(ChatColor.WHITE) + msg);
    }

    private String hl(String text) {
        return String.valueOf(ChatColor.AQUA) + text + String.valueOf(ChatColor.GRAY);
    }

    private String timeLeft(Entry e) {
        if (e.expires == 0L) {
            return "na sta\u0142e";
        }
        return "pozosta\u0142o " + this.formatDuration(e.expires - System.currentTimeMillis());
    }

    private String kickMessage(Entry e) {
        return String.valueOf(ChatColor.RED) + String.valueOf(ChatColor.BOLD) + "ZOSTA\u0141E\u015a ZBANOWANY" + (e.ip ? " (IP)" : PREFIX) + "\n\n" + String.valueOf(ChatColor.GRAY) + "Pow\u00f3d: " + String.valueOf(ChatColor.WHITE) + e.reason + "\n" + String.valueOf(ChatColor.GRAY) + "Czas: " + String.valueOf(ChatColor.WHITE) + this.timeLeft(e) + "\n" + String.valueOf(ChatColor.GRAY) + "Na\u0142o\u017cy\u0142: " + String.valueOf(ChatColor.WHITE) + e.by;
    }

    private String muteMessage(Entry e) {
        return String.valueOf(ChatColor.RED) + "\u2718 " + String.valueOf(ChatColor.GRAY) + "Jeste\u015b wyciszony. " + String.valueOf(ChatColor.DARK_GRAY) + "(" + String.valueOf(ChatColor.WHITE) + e.reason + String.valueOf(ChatColor.DARK_GRAY) + ", " + String.valueOf(ChatColor.WHITE) + this.timeLeft(e) + String.valueOf(ChatColor.DARK_GRAY) + ")";
    }

    private long parseDuration(String input) {
        String s = input.toLowerCase(Locale.ROOT);
        if (!s.matches("(\\d{1,9}[smhdw])+")) {
            return -1L;
        }
        long total = 0L;
        Matcher m = DURATION_PART.matcher(s);
        while (m.find()) {
            long unit;
            long n = Long.parseLong(m.group(1));
            if ((total += n * (unit = (switch (m.group(2)) {
                case "s" -> 1000L;
                case "m" -> 60000L;
                case "h" -> 3600000L;
                case "d" -> 86400000L;
                default -> 604800000L;
            }))) <= 315360000000L) continue;
            return 315360000000L;
        }
        return total;
    }

    private String formatDuration(long ms) {
        long secs = Math.max(0L, (ms + 999L) / 1000L);
        long d = secs / 86400L;
        long h = secs % 86400L / 3600L;
        long m = secs % 3600L / 60L;
        long s = secs % 60L;
        ArrayList<String> parts = new ArrayList<String>();
        if (d > 0L) {
            parts.add(d + "d");
        }
        if (h > 0L) {
            parts.add(h + "h");
        }
        if (m > 0L) {
            parts.add(m + "m");
        }
        if (s > 0L) {
            parts.add(s + "s");
        }
        return parts.isEmpty() ? "0s" : String.join((CharSequence)" ", parts);
    }

    private String ipOf(Player p) {
        if (p.getAddress() == null || p.getAddress().getAddress() == null) {
            return null;
        }
        return p.getAddress().getAddress().getHostAddress();
    }

    private String maskIp(String ip) {
        String[] parts = ip.split("\\.");
        if (parts.length != 4) {
            return "adres IP";
        }
        return parts[0] + "." + parts[1] + ".*.*";
    }

    private boolean matches(Entry e, Player p) {
        if (e.ip) {
            return e.target.equals(this.ipOf(p));
        }
        if (e.target.equals(p.getName().toLowerCase(Locale.ROOT))) {
            return true;
        }
        return e.uuid != null && e.uuid.equals(p.getUniqueId().toString());
    }

    private Entry find(Type type, String name, String uuid, String ip) {
        String lower = name == null ? PREFIX : name.toLowerCase(Locale.ROOT);
        for (Entry e : this.entries) {
            if (e.type != type || !e.active()) continue;
            if (e.ip) {
                if (ip == null || !e.target.equals(ip)) continue;
                return e;
            }
            if (e.target.equals(lower)) {
                return e;
            }
            if (uuid == null || !uuid.equals(e.uuid)) continue;
            return e;
        }
        return null;
    }

    private Entry findFor(Type type, Player p) {
        return this.find(type, p.getName(), p.getUniqueId().toString(), this.ipOf(p));
    }

    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        switch (cmd.getName().toLowerCase(Locale.ROOT)) {
            case "ban": {
                this.punish(sender, args, Type.BAN, false, false);
                break;
            }
            case "tempban": {
                this.punish(sender, args, Type.BAN, true, false);
                break;
            }
            case "tempbanip": {
                this.punish(sender, args, Type.BAN, true, true);
                break;
            }
            case "banip": {
                this.punish(sender, args, Type.BAN, false, true);
                break;
            }
            case "mute": {
                this.punish(sender, args, Type.MUTE, false, false);
                break;
            }
            case "tempmute": {
                this.punish(sender, args, Type.MUTE, true, false);
                break;
            }
            case "tempmuteip": {
                this.punish(sender, args, Type.MUTE, true, true);
                break;
            }
            case "unban": {
                this.revoke(sender, args, Type.BAN);
                break;
            }
            case "unmute": {
                this.revoke(sender, args, Type.MUTE);
                break;
            }
            default: {
                return false;
            }
        }
        return true;
    }

    private void punish(CommandSender sender, String[] args, Type type, boolean temp, boolean ipMode) {
        int minArgs;
        String cmdName = (temp ? "temp" : PREFIX) + (type == Type.BAN ? "ban" : "mute") + (ipMode ? "ip" : PREFIX);
        int n = minArgs = temp ? 2 : 1;
        if (args.length < minArgs) {
            this.usage(sender, "/" + cmdName + " <" + (ipMode ? "nick|ip" : "nick") + ">" + (temp ? " <czas>" : PREFIX) + " [pow\u00f3d]");
            if (temp) {
                sender.sendMessage(String.valueOf(ChatColor.DARK_GRAY) + "   Czas: " + String.valueOf(ChatColor.GRAY) + "np. 30m, 2h, 7d, 1d12h " + String.valueOf(ChatColor.DARK_GRAY) + "(s/m/h/d/w)");
            }
            return;
        }
        long expires = 0L;
        if (temp) {
            long ms = this.parseDuration(args[1]);
            if (ms <= 0L) {
                this.err(sender, "Z\u0142y czas " + this.hl(args[1]) + ". U\u017cyj np. " + this.hl("30m") + ", " + this.hl("2h") + ", " + this.hl("7d") + " albo " + this.hl("1d12h") + ".");
                return;
            }
            expires = System.currentTimeMillis() + ms;
        }
        int reasonStart = temp ? 2 : 1;
        String reason = args.length > reasonStart ? String.join((CharSequence)" ", Arrays.copyOfRange(args, reasonStart, args.length)) : DEFAULT_REASON;
        String input = args[0];
        Player online = Bukkit.getPlayerExact((String)input);
        Entry e = new Entry();
        e.type = type;
        e.expires = expires;
        e.reason = reason;
        e.by = sender.getName();
        if (ipMode) {
            Player self;
            String ip;
            if (IPV4.matcher(input).matches()) {
                ip = input;
            } else if (online != null && this.ipOf(online) != null) {
                ip = this.ipOf(online);
            } else {
                this.err(sender, "Podaj adres IP albo nick gracza, kt\u00f3ry jest teraz online.");
                return;
            }
            if (sender instanceof Player && ip.equals(this.ipOf(self = (Player)sender))) {
                this.err(sender, "To jest Tw\u00f3j w\u0142asny adres IP.");
                return;
            }
            e.ip = true;
            e.target = ip;
            e.display = online != null ? online.getName() : this.maskIp(ip);
            e.uuid = null;
        } else {
            Player self;
            if (sender instanceof Player && (self = (Player)sender).getName().equalsIgnoreCase(input)) {
                this.err(sender, "Nie mo\u017cesz ukara\u0107 samego siebie.");
                return;
            }
            e.ip = false;
            e.display = online != null ? online.getName() : input;
            e.target = e.display.toLowerCase(Locale.ROOT);
            e.uuid = online != null ? online.getUniqueId().toString() : null;
        }
        this.entries.removeIf(old -> old.type == e.type && old.ip == e.ip && old.target.equals(e.target));
        this.entries.add(e);
        this.save();
        this.announce(e);
        this.enforce(e);
    }

    private void announce(Entry e) {
        ChatColor color;
        String what;
        if (e.type == Type.BAN) {
            what = e.ip ? "zbanowany na IP" : "zbanowany";
            color = ChatColor.RED;
        } else {
            what = e.ip ? "wyciszony na IP" : "wyciszony";
            color = ChatColor.GOLD;
        }
        String duration = e.expires == 0L ? "na sta\u0142e" : "na " + this.hl(this.formatDuration(e.expires - System.currentTimeMillis()));
        Bukkit.broadcastMessage((String)(String.valueOf(color) + "\u2694 " + String.valueOf(ChatColor.GRAY) + "Gracz " + this.hl(e.display) + " zosta\u0142 " + String.valueOf(color) + what + String.valueOf(ChatColor.GRAY) + " " + duration + " przez " + this.hl(e.by) + "."));
        Bukkit.broadcastMessage((String)(String.valueOf(ChatColor.DARK_GRAY) + "   \u00bb " + String.valueOf(ChatColor.GRAY) + "Pow\u00f3d: " + String.valueOf(ChatColor.WHITE) + e.reason));
    }

    private void enforce(Entry e) {
        for (Player p : new ArrayList<Player>(Bukkit.getOnlinePlayers())) {
            if (!this.matches(e, p)) continue;
            if (e.type == Type.BAN) {
                p.kickPlayer(this.kickMessage(e));
                continue;
            }
            p.sendMessage(this.muteMessage(e));
        }
    }

    private void revoke(CommandSender sender, String[] args, Type type) {
        String cmdName;
        String string = cmdName = type == Type.BAN ? "unban" : "unmute";
        if (args.length != 1) {
            this.usage(sender, "/" + cmdName + " <nick|ip>");
            return;
        }
        String q = args[0];
        ArrayList<Entry> removed = new ArrayList<Entry>();
        for (Entry e : this.entries) {
            if (e.type != type || !e.active() || !e.target.equalsIgnoreCase(q) && !e.display.equalsIgnoreCase(q)) continue;
            removed.add(e);
        }
        if (removed.isEmpty()) {
            this.err(sender, this.hl(q) + " nie ma aktywnego " + (type == Type.BAN ? "bana" : "wyciszenia") + ".");
            return;
        }
        this.entries.removeAll(removed);
        this.save();
        String what = type == Type.BAN ? "Odbanowano" : "Zdj\u0119to wyciszenie z";
        String shown = ((Entry)removed.get((int)0)).display;
        Bukkit.broadcastMessage((String)(String.valueOf(ChatColor.GREEN) + "\u2714 " + String.valueOf(ChatColor.GRAY) + what + " " + this.hl(shown) + " (przez " + this.hl(sender.getName()) + ")."));
        if (type == Type.MUTE) {
            block1: for (Player p : new ArrayList<Player>(Bukkit.getOnlinePlayers())) {
                for (Entry e : removed) {
                    if (!this.matches(e, p)) continue;
                    p.sendMessage(String.valueOf(ChatColor.GREEN) + "\u2714 " + String.valueOf(ChatColor.GRAY) + "Twoje wyciszenie zosta\u0142o zdj\u0119te.");
                    continue block1;
                }
            }
        }
    }

    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent ev) {
        String ip = ev.getAddress() != null ? ev.getAddress().getHostAddress() : null;
        Entry e = this.find(Type.BAN, ev.getName(), ev.getUniqueId().toString(), ip);
        if (e != null) {
            ev.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, this.kickMessage(e));
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent ev) {
        Entry e = this.findFor(Type.MUTE, ev.getPlayer());
        if (e != null) {
            ev.setCancelled(true);
            ev.getPlayer().sendMessage(this.muteMessage(e));
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void onCommandUse(PlayerCommandPreprocessEvent ev) {
        String msg = ev.getMessage();
        if (msg.length() < 2) {
            return;
        }
        String label = msg.substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        if (!MUTED_COMMANDS.contains(label)) {
            return;
        }
        Entry e = this.findFor(Type.MUTE, ev.getPlayer());
        if (e != null) {
            ev.setCancelled(true);
            ev.getPlayer().sendMessage(this.muteMessage(e));
        }
    }

    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        String name = cmd.getName().toLowerCase(Locale.ROOT);
        ArrayList<String> out = new ArrayList<String>();
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            if (name.equals("unban") || name.equals("unmute")) {
                Type t = name.equals("unban") ? Type.BAN : Type.MUTE;
                for (Entry e : this.entries) {
                    if (e.type != t || !e.active()) continue;
                    out.add(e.display);
                }
            } else {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (!this.vanish.canSee(sender, p)) continue;
                    out.add(p.getName());
                }
            }
        } else if (args.length == 2 && name.startsWith("temp")) {
            out.addAll(Arrays.asList("30m", "1h", "12h", "1d", "7d", "30d"));
        }
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }

    private static final class Entry {
        Type type;
        boolean ip;
        String target;
        String display;
        String uuid;
        long expires;
        String reason;
        String by;

        private Entry() {
        }

        boolean active() {
            return this.expires == 0L || this.expires > System.currentTimeMillis();
        }
    }

    private static enum Type {
        BAN,
        MUTE;

    }
}

