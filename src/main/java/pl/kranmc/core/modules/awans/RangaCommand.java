package pl.kranmc.core.modules.awans;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.track.Track;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.modules.awans.AwansPlugin;
import pl.kranmc.core.modules.awans.RankLimit;

public class RangaCommand
implements CommandExecutor,
TabCompleter {
    private static final Pattern NICK = Pattern.compile("[A-Za-z0-9_.]{1,16}");
    private final AwansPlugin plugin;
    private final boolean demote;

    public RangaCommand(AwansPlugin plugin, boolean demote) {
        this.plugin = plugin;
        this.demote = demote;
    }

    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length != 2) {
            sender.sendMessage((Component)Component.text((String)("U\u017cycie: /" + label + " <nick> <ranga>"), (TextColor)NamedTextColor.RED));
            return true;
        }
        String nick = args[0];
        if (!NICK.matcher(nick).matches()) {
            sender.sendMessage((Component)Component.text((String)"Niepoprawny nick.", (TextColor)NamedTextColor.RED));
            return true;
        }
        LuckPerms lp = LuckPermsProvider.get();
        Group group = lp.getGroupManager().getGroup(args[1].toLowerCase());
        if (group == null) {
            sender.sendMessage((Component)Component.text((String)("Nie ma takiej rangi: " + args[1] + ". Dost\u0119pne: " + String.join((CharSequence)", ", this.groupNames())), (TextColor)NamedTextColor.RED));
            return true;
        }
        String groupName = group.getName();
        lp.getUserManager().lookupUniqueId(nick).whenComplete((uuid, error) -> Bukkit.getScheduler().runTask(this.plugin.core(), () -> {
            if (error != null) {
                this.plugin.getLogger().warning("Nie uda\u0142o si\u0119 sprawdzi\u0107 gracza " + nick + ": " + String.valueOf(error));
                sender.sendMessage((Component)Component.text((String)"B\u0142\u0105d LuckPerms, szczeg\u00f3\u0142y w konsoli.", (TextColor)NamedTextColor.RED));
            } else if (uuid == null) {
                sender.sendMessage((Component)Component.text((String)("LuckPerms nie zna gracza " + nick + "."), (TextColor)NamedTextColor.RED));
            } else {
                this.loadAndChange(sender, nick, (UUID)uuid, groupName);
            }
        }));
        return true;
    }

    private void loadAndChange(CommandSender sender, String nick, UUID uuid, String groupName) {
        LuckPermsProvider.get().getUserManager().loadUser(uuid).whenComplete((user, error) -> Bukkit.getScheduler().runTask(this.plugin.core(), () -> {
            if (error != null) {
                this.plugin.getLogger().warning("Nie uda\u0142o si\u0119 wczyta\u0107 gracza " + nick + ": " + String.valueOf(error));
                sender.sendMessage((Component)Component.text((String)"B\u0142\u0105d LuckPerms, szczeg\u00f3\u0142y w konsoli.", (TextColor)NamedTextColor.RED));
            } else {
                this.change(sender, nick, (User)user, groupName);
            }
        }));
    }

    private void change(CommandSender sender, String nick, User user, String groupName) {
        Player actor;
        String error;
        if (sender instanceof Player && (error = RankLimit.check(this.plugin, actor = (Player)sender, groupName)) != null) {
            sender.sendMessage((Component)Component.text((String)error, (TextColor)NamedTextColor.RED));
            return;
        }
        Set<String> owned = RankLimit.ownedGroups(user);
        boolean onTrack = false;
        boolean changed = false;
        String current = null;
        for (Track track : LuckPermsProvider.get().getTrackManager().getLoadedTracks()) {
            List<String> groups = track.getGroups();
            int target = groups.indexOf(groupName);
            if (target < 0) continue;
            onTrack = true;
            int highest = RankLimit.highest(groups, owned);
            if (highest >= 0) {
                current = (String)groups.get(highest);
            }
            boolean bl = this.demote ? target < highest : target > highest;
            boolean allowed = bl;
            if (!allowed) continue;
            this.lp("user " + nick + " parent settrack " + track.getName() + " " + groupName);
            changed = true;
        }
        if (!(onTrack || this.demote || owned.contains(groupName))) {
            this.lp("user " + nick + " parent add " + groupName);
            changed = true;
        }
        if (changed) {
            if (this.demote) {
                this.plugin.announceDemotion(nick, groupName);
            } else {
                this.plugin.announcePromotion(nick, groupName);
            }
            String done = this.demote ? "Zdegradowano gracza " : "Awansowano gracza ";
            sender.sendMessage((Component)Component.text((String)(done + nick + " na rang\u0119 " + groupName + "."), (TextColor)NamedTextColor.GRAY));
            return;
        }
        String reason = !onTrack && !this.demote ? "Gracz " + nick + " ma ju\u017c rang\u0119 " + groupName + "." : (!onTrack ? "Ranga " + groupName + " nie jest na \u017cadnej \u015bcie\u017cce, wi\u0119c nie wiadomo, czy jest ni\u017csza." : (this.demote && current == null ? "Gracz " + nick + " nie ma \u017cadnej rangi na \u015bcie\u017cce z rang\u0105 " + groupName + "." : "Ranga " + groupName + " nie jest " + (this.demote ? "ni\u017csza" : "wy\u017csza") + " ni\u017c aktualna (" + current + ")."));
        sender.sendMessage((Component)Component.text((String)reason, (TextColor)NamedTextColor.RED));
    }

    private void lp(String command) {
        Bukkit.dispatchCommand((CommandSender)Bukkit.getConsoleSender(), (String)("lp " + command));
    }

    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        ArrayList<String> out;
        block3: {
            block2: {
                out = new ArrayList<String>();
                if (args.length != 1) break block2;
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (!p.getName().toLowerCase().startsWith(args[0].toLowerCase())) continue;
                    out.add(p.getName());
                }
                break block3;
            }
            if (args.length != 2) break block3;
            for (String g : this.groupNames()) {
                if (!g.startsWith(args[1].toLowerCase())) continue;
                out.add(g);
            }
        }
        return out;
    }

    private List<String> groupNames() {
        ArrayList<String> names = new ArrayList<String>();
        for (Group g : LuckPermsProvider.get().getGroupManager().getLoadedGroups()) {
            names.add(g.getName());
        }
        names.sort(null);
        return names;
    }
}

