package pl.kranmc.core.modules.komendy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import pl.kranmc.core.modules.komendy.Vanish;

public class Messages
implements CommandExecutor,
TabCompleter,
Listener {
    private static final String CONSOLE = "Konsola";
    private final Map<UUID, UUID> lastPartner = new ConcurrentHashMap<UUID, UUID>();
    private final Vanish vanish;

    public Messages(Vanish vanish) {
        this.vanish = vanish;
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

    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (cmd.getName().equalsIgnoreCase("r")) {
            this.handleReply(sender, args);
        } else {
            this.handleMsg(sender, args);
        }
        return true;
    }

    private void handleMsg(CommandSender sender, String[] args) {
        Player p;
        if (args.length < 2) {
            this.usage(sender, "/msg <nick> <wiadomo\u015b\u0107>");
            return;
        }
        Player target = this.vanish.find(sender, args[0]);
        if (target == null) {
            this.err(sender, "Gracz " + this.hl(args[0]) + " nie jest online.");
            return;
        }
        if (sender instanceof Player && (p = (Player)sender).getUniqueId().equals(target.getUniqueId())) {
            this.err(sender, "Nie mo\u017cesz napisa\u0107 sam do siebie.");
            return;
        }
        this.deliver(sender, target, String.join((CharSequence)" ", Arrays.copyOfRange(args, 1, args.length)));
    }

    private void handleReply(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            this.err(sender, "T\u0119 komend\u0119 mo\u017ce u\u017cy\u0107 tylko gracz.");
            return;
        }
        Player p = (Player)sender;
        if (args.length < 1) {
            this.usage(sender, "/r <wiadomo\u015b\u0107>");
            return;
        }
        UUID id = this.lastPartner.get(p.getUniqueId());
        if (id == null) {
            this.err(sender, "Nie masz komu odpisa\u0107.");
            return;
        }
        Player target = Bukkit.getPlayer((UUID)id);
        if (target != null && !this.vanish.canSee(sender, target)) {
            target = null;
        }
        if (target == null) {
            this.lastPartner.remove(p.getUniqueId());
            this.err(sender, "Ten gracz nie jest ju\u017c online.");
            return;
        }
        this.deliver(sender, target, String.join((CharSequence)" ", args));
    }

    private void deliver(CommandSender sender, Player target, String text) {
        String string;
        Player p;
        if (sender instanceof Player) {
            p = (Player)sender;
            string = p.getName();
        } else {
            string = CONSOLE;
        }
        String from = string;
        sender.sendMessage(String.valueOf(ChatColor.DARK_GRAY) + "[" + String.valueOf(ChatColor.GRAY) + "Ty" + String.valueOf(ChatColor.DARK_GRAY) + " \u279c " + String.valueOf(ChatColor.AQUA) + target.getName() + String.valueOf(ChatColor.DARK_GRAY) + "] " + String.valueOf(ChatColor.WHITE) + text);
        target.sendMessage(String.valueOf(ChatColor.DARK_GRAY) + "[" + String.valueOf(ChatColor.GREEN) + from + String.valueOf(ChatColor.DARK_GRAY) + " \u279c " + String.valueOf(ChatColor.GRAY) + "Ty" + String.valueOf(ChatColor.DARK_GRAY) + "] " + String.valueOf(ChatColor.WHITE) + text);
        target.playSound(target.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.6f);
        if (sender instanceof Player) {
            p = (Player)sender;
            this.lastPartner.put(p.getUniqueId(), target.getUniqueId());
            this.lastPartner.put(target.getUniqueId(), p.getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent ev) {
        UUID id = ev.getPlayer().getUniqueId();
        this.lastPartner.remove(id);
        this.lastPartner.values().removeIf(id::equals);
    }

    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        ArrayList<String> out = new ArrayList<String>();
        if (cmd.getName().equalsIgnoreCase("msg") && args.length == 1) {
            String last = args[0].toLowerCase(Locale.ROOT);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!this.vanish.canSee(sender, p) || !p.getName().toLowerCase(Locale.ROOT).startsWith(last)) continue;
                out.add(p.getName());
            }
        }
        return out;
    }
}

