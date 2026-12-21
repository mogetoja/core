package pl.kranmc.core.modules.awans;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.track.Track;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.modules.awans.AwansPlugin;
import pl.kranmc.core.modules.awans.RankLimit;

public class CommandGuard
implements Listener {
    private static final Set<String> LP_LABELS = Set.of("lp", "luckperms", "perm", "perms", "permission", "permissions");
    private final AwansPlugin plugin;

    public CommandGuard(AwansPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority=EventPriority.LOWEST, ignoreCancelled=true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (RankLimit.bypasses(player)) {
            return;
        }
        String line = event.getMessage().trim();
        String[] a = line.substring(1).trim().split("\\s+");
        String label = a[0].toLowerCase();
        int colon = label.indexOf(58);
        if (colon >= 0) {
            label = label.substring(colon + 1);
        }
        if (!LP_LABELS.contains(label) || a.length < 5) {
            return;
        }
        boolean user = a[1].equalsIgnoreCase("user");
        if (!user && !a[1].equalsIgnoreCase("group")) {
            return;
        }
        String sub = a[3].toLowerCase();
        String action = a[4].toLowerCase();
        if (user && sub.equals("promote")) {
            event.setCancelled(true);
            this.checkPromote(player, a[2], a[4], line.substring(1));
            return;
        }
        String group = null;
        if (sub.equals("parent")) {
            switch (action) {
                case "set": 
                case "add": 
                case "addtemp": 
                case "switchprimarygroup": {
                    group = a.length > 5 ? a[5] : null;
                    break;
                }
                case "settrack": {
                    group = a.length > 6 ? a[6] : null;
                    break;
                }
            }
        } else if ((sub.equals("permission") || sub.equals("perm") || sub.equals("p")) && (action.equals("set") || action.equals("settemp")) && a.length > 5 && a[5].toLowerCase().startsWith("group.")) {
            group = a[5].substring("group.".length());
        }
        if (group == null) {
            return;
        }
        String error = RankLimit.check(this.plugin, player, group);
        if (error != null) {
            event.setCancelled(true);
            this.deny(player, error, line);
        }
    }

    private void checkPromote(Player player, String targetName, String trackName, String command) {
        UUID id = player.getUniqueId();
        LuckPerms lp = LuckPermsProvider.get();
        lp.getUserManager().lookupUniqueId(targetName).thenCompose(uuid -> uuid == null ? CompletableFuture.<User>completedFuture(null) : lp.getUserManager().loadUser(uuid)).whenComplete((target, error) -> Bukkit.getScheduler().runTask(this.plugin.core(), () -> {
            String problem;
            List<String> groups;
            int next;
            Player actor = Bukkit.getPlayer((UUID)id);
            if (actor == null) {
                return;
            }
            String nextGroup = null;
            Track track = lp.getTrackManager().getTrack(trackName.toLowerCase());
            if (error == null && target != null && track != null && (next = RankLimit.highest(groups = track.getGroups(), RankLimit.ownedGroups(target)) + 1) < groups.size()) {
                nextGroup = (String)groups.get(next);
            }
            String string = problem = nextGroup == null ? null : RankLimit.check(this.plugin, actor, nextGroup);
            if (problem != null) {
                this.deny(actor, problem, "/" + command);
            } else {
                Bukkit.dispatchCommand((CommandSender)actor, (String)command);
            }
        }));
    }

    private void deny(Player player, String message, String command) {
        player.sendMessage((Component)Component.text((String)message, (TextColor)NamedTextColor.RED));
        this.plugin.getLogger().warning("Zablokowano komend\u0119 gracza " + player.getName() + ": " + command);
    }
}

