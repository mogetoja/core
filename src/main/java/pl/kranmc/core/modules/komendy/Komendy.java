package pl.kranmc.core.modules.komendy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.ModuleBase;
import pl.kranmc.core.modules.komendy.God;
import pl.kranmc.core.modules.komendy.Messages;
import pl.kranmc.core.modules.komendy.Punishments;
import pl.kranmc.core.modules.komendy.Vanish;

public class Komendy
extends ModuleBase
implements CommandExecutor,
TabCompleter,
Listener {
    private static final String PREFIX = "";
    private Vanish vanish;
    private static final Set<String> MSG_LABELS = Set.of("msg", "tell", "w", "m", "whisper", "pm", "t", "minecraft:msg", "minecraft:tell", "minecraft:w", "emsg", "etell", "ewhisper", "essentials:msg", "essentials:tell", "essentials:w", "essentials:whisper", "essentials:m", "essentials:t", "essentials:pm", "essentials:emsg", "essentials:etell", "essentials:ewhisper");
    private static final Map<String, String> PUNISH_REDIRECTS = Map.ofEntries(Map.entry("ban", "ban"), Map.entry("banip", "banip"), Map.entry("ban-ip", "banip"), Map.entry("tempban", "tempban"), Map.entry("tempbanip", "tempbanip"), Map.entry("unban", "unban"), Map.entry("unbanip", "unban"), Map.entry("pardon", "unban"), Map.entry("pardon-ip", "unban"), Map.entry("mute", "mute"), Map.entry("tempmute", "tempmute"), Map.entry("tempmuteip", "tempmuteip"), Map.entry("unmute", "unmute"), Map.entry("vanish", "vanish"), Map.entry("v", "vanish"), Map.entry("evanish", "vanish"), Map.entry("ev", "vanish"), Map.entry("god", "god"), Map.entry("godmode", "god"), Map.entry("egod", "god"), Map.entry("egodmode", "god"));
    private static final Set<String> REPLY_LABELS = Set.of("r", "reply", "er", "ereply", "essentials:r", "essentials:reply", "essentials:er", "essentials:ereply");

    public void onEnable() {
        this.vanish = new Vanish(this);
        if (this.getCommand("vanish") != null) {
            this.getCommand("vanish").setExecutor((CommandExecutor)this.vanish);
            this.getCommand("vanish").setTabCompleter((TabCompleter)this.vanish);
        }
        God god = new God(this, this.vanish);
        if (this.getCommand("god") != null) {
            this.getCommand("god").setExecutor((CommandExecutor)god);
            this.getCommand("god").setTabCompleter((TabCompleter)god);
        }
        this.getServer().getPluginManager().registerEvents((Listener)god, this.core());
        this.getServer().getPluginManager().registerEvents((Listener)this.vanish, this.core());
        this.vanish.start();
        for (String name : new String[]{"tp", "gm", "fly", "flyspeed", "repair"}) {
            if (this.getCommand(name) == null) continue;
            this.getCommand(name).setExecutor((CommandExecutor)this);
            this.getCommand(name).setTabCompleter((TabCompleter)this);
        }
        Punishments punishments = new Punishments(this, this.vanish);
        for (String name : new String[]{"ban", "banip", "tempban", "tempbanip", "mute", "tempmute", "tempmuteip", "unban", "unmute"}) {
            if (this.getCommand(name) == null) continue;
            this.getCommand(name).setExecutor((CommandExecutor)punishments);
            this.getCommand(name).setTabCompleter((TabCompleter)punishments);
        }
        Messages messages = new Messages(this.vanish);
        for (String name : new String[]{"msg", "r"}) {
            if (this.getCommand(name) == null) continue;
            this.getCommand(name).setExecutor((CommandExecutor)messages);
            this.getCommand(name).setTabCompleter((TabCompleter)messages);
        }
        this.getServer().getPluginManager().registerEvents((Listener)messages, this.core());
        this.getServer().getPluginManager().registerEvents((Listener)punishments, this.core());
        this.getServer().getPluginManager().registerEvents((Listener)this, this.core());
        this.getLogger().info("Plugin wlaczony!");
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

    private void ding(Player p) {
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.4f);
    }

    private Double parseCoord(String input, double base) {
        try {
            if (input.startsWith("~")) {
                if (input.length() == 1) {
                    return base;
                }
                return base + Double.parseDouble(input.substring(1));
            }
            return Double.parseDouble(input);
        }
        catch (NumberFormatException e) {
            return null;
        }
    }

    private boolean looksLikeCoord(String s) {
        return s.startsWith("~") || s.matches("-?\\d+(\\.\\d+)?");
    }

    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        switch (cmd.getName().toLowerCase(Locale.ROOT)) {
            case "tp": {
                this.handleTp(sender, args);
                break;
            }
            case "gm": {
                this.handleGm(sender, args);
                break;
            }
            case "fly": {
                this.handleFly(sender, args);
                break;
            }
            case "flyspeed": {
                this.handleFlySpeed(sender, args);
                break;
            }
            case "repair": {
                this.handleRepair(sender, args);
                break;
            }
            default: {
                return false;
            }
        }
        return true;
    }

    private void handleTp(CommandSender sender, String[] args) {
        if (args.length == 1) {
            if (!(sender instanceof Player)) {
                this.err(sender, "T\u0119 komend\u0119 mo\u017ce u\u017cy\u0107 tylko gracz.");
                return;
            }
            Player self = (Player)sender;
            Player target = this.vanish.find(sender, args[0]);
            if (target == null) {
                this.err(sender, "Gracz " + this.hl(args[0]) + " nie jest online.");
                return;
            }
            self.teleport(target.getLocation());
            this.ok((CommandSender)self, "Teleportowano do gracza " + this.hl(target.getName()) + ".");
            this.ding(self);
            return;
        }
        if (args.length == 2) {
            Player who = this.vanish.find(sender, args[0]);
            Player target = this.vanish.find(sender, args[1]);
            if (who == null) {
                this.err(sender, "Gracz " + this.hl(args[0]) + " nie jest online.");
                return;
            }
            if (target == null) {
                this.err(sender, "Gracz " + this.hl(args[1]) + " nie jest online.");
                return;
            }
            who.teleport(target.getLocation());
            this.ok(sender, "Teleportowano " + this.hl(who.getName()) + " do " + this.hl(target.getName()) + ".");
            if (sender != who) {
                this.ok((CommandSender)who, "Zosta\u0142e\u015b teleportowany do " + this.hl(target.getName()) + ".");
            }
            this.ding(who);
            return;
        }
        if (args.length == 3) {
            if (!(sender instanceof Player)) {
                this.err(sender, "T\u0119 komend\u0119 mo\u017ce u\u017cy\u0107 tylko gracz.");
                return;
            }
            Player self = (Player)sender;
            this.teleportToCoords(sender, self, args[0], args[1], args[2]);
            return;
        }
        if (args.length == 4) {
            Player who = this.vanish.find(sender, args[0]);
            if (who == null) {
                this.err(sender, "Gracz " + this.hl(args[0]) + " nie jest online.");
                return;
            }
            this.teleportToCoords(sender, who, args[1], args[2], args[3]);
            return;
        }
        this.usage(sender, "/tp <nick> " + String.valueOf(ChatColor.GRAY) + "|" + String.valueOf(ChatColor.WHITE) + " /tp <nick> <nick2> " + String.valueOf(ChatColor.GRAY) + "|" + String.valueOf(ChatColor.WHITE) + " /tp <x> <y> <z> " + String.valueOf(ChatColor.GRAY) + "|" + String.valueOf(ChatColor.WHITE) + " /tp <nick> <x> <y> <z>");
    }

    private void teleportToCoords(CommandSender sender, Player who, String xs, String ys, String zs) {
        Location base = who.getLocation();
        Double x = this.parseCoord(xs, base.getX());
        Double y = this.parseCoord(ys, base.getY());
        Double z = this.parseCoord(zs, base.getZ());
        if (x == null || y == null || z == null) {
            this.err(sender, "Nieprawid\u0142owe koordynaty. U\u017cyj liczb lub " + this.hl("~") + ".");
            return;
        }
        Location dest = new Location(base.getWorld(), x.doubleValue(), y.doubleValue(), z.doubleValue(), base.getYaw(), base.getPitch());
        who.teleport(dest);
        String coords = this.hl(String.format(Locale.US, "%.1f, %.1f, %.1f", x, y, z));
        if (sender == who) {
            this.ok((CommandSender)who, "Teleportowano na koordynaty " + coords + ".");
        } else {
            this.ok(sender, "Teleportowano " + this.hl(who.getName()) + " na " + coords + ".");
            this.ok((CommandSender)who, "Zosta\u0142e\u015b teleportowany na " + coords + ".");
        }
        this.ding(who);
    }

    private void handleGm(CommandSender sender, String[] args) {
        Player target;
        ChatColor color;
        String modeName;
        GameMode mode;
        if (args.length < 1 || args.length > 2) {
            this.usage(sender, "/gm <0|1|2|3> [nick]");
            sender.sendMessage(String.valueOf(ChatColor.DARK_GRAY) + "   0 " + String.valueOf(ChatColor.GRAY) + "Survival  " + String.valueOf(ChatColor.DARK_GRAY) + "1 " + String.valueOf(ChatColor.GRAY) + "Creative  " + String.valueOf(ChatColor.DARK_GRAY) + "2 " + String.valueOf(ChatColor.GRAY) + "Adventure  " + String.valueOf(ChatColor.DARK_GRAY) + "3 " + String.valueOf(ChatColor.GRAY) + "Spectator");
            return;
        }
        switch (args[0]) {
            case "0": {
                mode = GameMode.SURVIVAL;
                modeName = "Survival";
                color = ChatColor.GREEN;
                break;
            }
            case "1": {
                mode = GameMode.CREATIVE;
                modeName = "Creative";
                color = ChatColor.GOLD;
                break;
            }
            case "2": {
                mode = GameMode.ADVENTURE;
                modeName = "Adventure";
                color = ChatColor.AQUA;
                break;
            }
            case "3": {
                mode = GameMode.SPECTATOR;
                modeName = "Spectator";
                color = ChatColor.LIGHT_PURPLE;
                break;
            }
            default: {
                this.err(sender, "Tryb musi by\u0107 liczb\u0105 od " + this.hl("0") + " do " + this.hl("3") + ".");
                return;
            }
        }
        if (args.length == 2) {
            if (!sender.hasPermission("krancore.komendy.gm.others")) {
                this.err(sender, "Nie masz uprawnie\u0144 do zmiany trybu innym graczom.");
                return;
            }
            target = this.vanish.find(sender, args[1]);
            if (target == null) {
                this.err(sender, "Gracz " + this.hl(args[1]) + " nie jest online.");
                return;
            }
        } else {
            if (!(sender instanceof Player)) {
                this.err(sender, "Podaj nick gracza: /gm <0-3> <nick>");
                return;
            }
            Player p = (Player)sender;
            target = p;
        }
        target.setGameMode(mode);
        String shown = String.valueOf(color) + String.valueOf(ChatColor.BOLD) + modeName + String.valueOf(ChatColor.RESET) + String.valueOf(ChatColor.GRAY);
        this.ok((CommandSender)target, "Tw\u00f3j tryb gry to teraz " + shown + ".");
        if (sender != target) {
            this.ok(sender, "Ustawiono tryb " + shown + " dla gracza " + this.hl(target.getName()) + ".");
        }
        this.ding(target);
    }

    private void handleFly(CommandSender sender, String[] args) {
        Player target;
        if (args.length >= 1) {
            if (!sender.hasPermission("krancore.komendy.fly.others")) {
                this.err(sender, "Nie masz uprawnie\u0144 do zmiany latania innym graczom.");
                return;
            }
            target = this.vanish.find(sender, args[0]);
            if (target == null) {
                this.err(sender, "Gracz " + this.hl(args[0]) + " nie jest online.");
                return;
            }
        } else {
            if (!(sender instanceof Player)) {
                this.err(sender, "Podaj nick gracza: /fly <nick>");
                return;
            }
            Player p = (Player)sender;
            target = p;
        }
        boolean enable = !target.getAllowFlight();
        target.setAllowFlight(enable);
        if (!enable) {
            target.setFlying(false);
        }
        String state = enable ? String.valueOf(ChatColor.GREEN) + String.valueOf(ChatColor.BOLD) + "W\u0141\u0104CZONE" + String.valueOf(ChatColor.RESET) + String.valueOf(ChatColor.GRAY) : String.valueOf(ChatColor.RED) + String.valueOf(ChatColor.BOLD) + "WY\u0141\u0104CZONE" + String.valueOf(ChatColor.RESET) + String.valueOf(ChatColor.GRAY);
        this.ok((CommandSender)target, "Latanie jest teraz " + state + ".");
        if (sender != target) {
            this.ok(sender, "Latanie dla gracza " + this.hl(target.getName()) + ": " + state + ".");
        }
        this.ding(target);
    }

    private void handleFlySpeed(CommandSender sender, String[] args) {
        int level;
        Player p;
        if (args.length < 1 || args.length > 2) {
            this.usage(sender, "/flyspeed <1-10> [nick]");
            return;
        }
        if (args.length == 2) {
            if (!sender.hasPermission("krancore.komendy.flyspeed.others")) {
                this.err(sender, "Nie masz uprawnie\u0144 do zmiany pr\u0119dko\u015bci innym graczom.");
                return;
            }
            p = this.vanish.find(sender, args[1]);
            if (p == null) {
                this.err(sender, "Gracz " + this.hl(args[1]) + " nie jest online.");
                return;
            }
        } else {
            if (!(sender instanceof Player)) {
                this.err(sender, "Podaj nick gracza: /flyspeed <1-10> <nick>");
                return;
            }
            Player self = (Player)sender;
            p = self;
        }
        try {
            level = Integer.parseInt(args[0]);
        }
        catch (NumberFormatException e) {
            this.err(sender, "Pr\u0119dko\u015b\u0107 musi by\u0107 liczb\u0105 ca\u0142kowit\u0105 od " + this.hl("1") + " do " + this.hl("10") + ".");
            return;
        }
        if (level < 1 || level > 10) {
            this.err(sender, "Pr\u0119dko\u015b\u0107 musi by\u0107 w zakresie od " + this.hl("1") + " do " + this.hl("10") + ".");
            return;
        }
        p.setFlySpeed((float)level / 10.0f);
        StringBuilder bar = new StringBuilder();
        for (int i = 1; i <= 10; ++i) {
            bar.append(i <= level ? ChatColor.AQUA : ChatColor.DARK_GRAY).append("\u258c");
        }
        this.ok((CommandSender)p, "Pr\u0119dko\u015b\u0107 latania ustawiona na " + this.hl(String.valueOf(level)) + String.valueOf(ChatColor.DARK_GRAY) + "/" + String.valueOf(ChatColor.GRAY) + "10 " + String.valueOf(bar));
        if (sender != p) {
            this.ok(sender, "Ustawiono pr\u0119dko\u015b\u0107 latania " + this.hl(String.valueOf(level)) + String.valueOf(ChatColor.DARK_GRAY) + "/" + String.valueOf(ChatColor.GRAY) + "10 dla gracza " + this.hl(p.getName()) + ".");
        }
        this.ding(p);
    }

    private boolean repairItem(ItemStack item) {
        Damageable dmg;
        if (item == null || item.getType().isAir()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (!(meta instanceof Damageable) || (dmg = (Damageable)meta).getDamage() <= 0) {
            return false;
        }
        dmg.setDamage(0);
        item.setItemMeta((ItemMeta)dmg);
        return true;
    }

    private String itemsWord(int n) {
        if (n == 1) {
            return "przedmiot";
        }
        int last = n % 10;
        int lastTwo = n % 100;
        if (last >= 2 && last <= 4 && (lastTwo < 12 || lastTwo > 14)) {
            return "przedmioty";
        }
        return "przedmiot\u00f3w";
    }

    private void handleRepair(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            this.err(sender, "T\u0119 komend\u0119 mo\u017ce u\u017cy\u0107 tylko gracz.");
            return;
        }
        Player p = (Player)sender;
        if (args.length == 0) {
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (hand.getType().isAir()) {
                this.err((CommandSender)p, "Musisz trzyma\u0107 przedmiot w r\u0119ce.");
                return;
            }
            if (!this.repairItem(hand)) {
                this.err((CommandSender)p, "Ten przedmiot nie wymaga naprawy.");
                return;
            }
            p.getInventory().setItemInMainHand(hand);
            this.ok((CommandSender)p, "Pomy\u015blnie naprawiono przedmiot");
            this.ding(p);
            return;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("all")) {
            if (!p.hasPermission("krancore.komendy.repair.all")) {
                this.err((CommandSender)p, "Nie masz uprawnie\u0144 do naprawiania wszystkich przedmiot\u00f3w.");
                return;
            }
            ItemStack[] contents = p.getInventory().getContents();
            int count = 0;
            for (ItemStack item : contents) {
                if (!this.repairItem(item)) continue;
                ++count;
            }
            if (count == 0) {
                this.err((CommandSender)p, "Nie masz \u017cadnych przedmiot\u00f3w do naprawy.");
                return;
            }
            p.getInventory().setContents(contents);
            this.ok((CommandSender)p, "Pomy\u015blnie naprawiono " + this.hl(String.valueOf(count)) + " " + this.itemsWord(count));
            this.ding(p);
            return;
        }
        this.usage(sender, "/repair " + String.valueOf(ChatColor.GRAY) + "|" + String.valueOf(ChatColor.WHITE) + " /repair all");
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void onPlayerCommand(PlayerCommandPreprocessEvent ev) {
        String fixed = this.redirect(ev.getMessage(), "/");
        if (fixed != null) {
            ev.setMessage(fixed);
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void onServerCommand(ServerCommandEvent ev) {
        String fixed = this.redirect(ev.getCommand(), PREFIX);
        if (fixed != null) {
            ev.setCommand(fixed);
        }
    }

    private String redirect(String message, String slash) {
        String punish;
        String prefix;
        if (!message.startsWith(slash)) {
            return null;
        }
        String body = message.substring(slash.length());
        String[] parts = body.split(" ", 2);
        String label = parts[0].toLowerCase(Locale.ROOT);
        String rest = parts.length > 1 ? parts[1] : PREFIX;
        Object tail = rest.isEmpty() ? PREFIX : " " + rest;
        String base = label;
        int colon = label.indexOf(58);
        if (colon > 0 && ((prefix = label.substring(0, colon)).equals("minecraft") || prefix.equals("essentials") || prefix.equals("bukkit"))) {
            base = label.substring(colon + 1);
        }
        if ((punish = PUNISH_REDIRECTS.get(base)) != null) {
            return slash + "kranmccore:" + punish + (String)tail;
        }
        if (label.equals("gm")) {
            return slash + "kranmccore:gm" + (String)tail;
        }
        if (MSG_LABELS.contains(label)) {
            return slash + "kranmccore:msg" + (String)tail;
        }
        if (REPLY_LABELS.contains(label)) {
            return slash + "kranmccore:r" + (String)tail;
        }
        if (slash.equals("/") && (label.equals("gamemode") || label.equals("minecraft:gamemode"))) {
            String[] a = rest.split(" ", 2);
            String number = switch (a[0].toLowerCase(Locale.ROOT)) {
                case "survival", "0" -> "0";
                case "creative", "1" -> "1";
                case "adventure", "2" -> "2";
                case "spectator", "3" -> "3";
                default -> null;
            };
            if (number == null) {
                return null;
            }
            if (a.length > 1 && a[1].startsWith("@")) {
                return null;
            }
            return "/kranmccore:gm " + number + (String)(a.length > 1 ? " " + a[1] : PREFIX);
        }
        return null;
    }

    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        String name;
        ArrayList<String> out = new ArrayList<String>();
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        switch (name = cmd.getName().toLowerCase(Locale.ROOT)) {
            case "tp": {
                if (args.length == 1 || args.length == 2 && !this.looksLikeCoord(args[0])) {
                    this.addPlayers(sender, out, last);
                }
                if (args.length != 1) break;
                out.add("~");
                break;
            }
            case "gm": {
                if (args.length == 1) {
                    out.addAll(Arrays.asList("0", "1", "2", "3"));
                    break;
                }
                if (args.length != 2) break;
                this.addPlayers(sender, out, last);
                break;
            }
            case "fly": {
                if (args.length != 1) break;
                this.addPlayers(sender, out, last);
                break;
            }
            case "repair": {
                if (args.length != 1 || !sender.hasPermission("krancore.komendy.repair.all")) break;
                out.add("all");
                break;
            }
            case "flyspeed": {
                if (args.length == 1) {
                    for (int i = 1; i <= 10; ++i) {
                        out.add(String.valueOf(i));
                    }
                    break;
                }
                if (args.length != 2) break;
                this.addPlayers(sender, out, last);
                break;
            }
        }
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }

    private void addPlayers(CommandSender sender, List<String> out, String prefix) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!this.vanish.canSee(sender, p)) continue;
            out.add(p.getName());
        }
    }
}

