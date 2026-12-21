package pl.kranmc.core.modules.awans;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import net.luckperms.api.track.Track;
import org.bukkit.entity.Player;
import pl.kranmc.core.ModuleBase;

final class RankLimit {
    private RankLimit() {
    }

    static Set<String> ownedGroups(User user) {
        HashSet<String> owned = new HashSet<String>();
        for (Node node : user.getNodes()) {
            if (!node.getValue() || !node.getKey().startsWith("group.") || !node.getContexts().isEmpty()) continue;
            owned.add(node.getKey().substring("group.".length()));
        }
        return owned;
    }

    static int highest(List<String> groups, Set<String> owned) {
        int highest = -1;
        for (int i = 0; i < groups.size(); ++i) {
            if (!owned.contains(groups.get(i))) continue;
            highest = i;
        }
        return highest;
    }

    private static List<Track> limitedTracks(ModuleBase plugin) {
        List<String> names = plugin.getConfig().getStringList("limit.sciezki");
        ArrayList<Track> out = new ArrayList<Track>();
        for (Track t : LuckPermsProvider.get().getTrackManager().getLoadedTracks()) {
            boolean listed = names.isEmpty();
            for (String n : names) {
                if (!n.equalsIgnoreCase(t.getName())) continue;
                listed = true;
            }
            if (!listed) continue;
            out.add(t);
        }
        return out;
    }

    static boolean bypasses(Player actor) {
        return actor.hasPermission("krancore.awansuj.bypass");
    }

    static String check(ModuleBase plugin, Player actor, String groupName) {
        if (RankLimit.bypasses(actor)) {
            return null;
        }
        User user = LuckPermsProvider.get().getUserManager().getUser(actor.getUniqueId());
        if (user == null) {
            return "Nie uda\u0142o si\u0119 sprawdzi\u0107 Twojej rangi, spr\u00f3buj za chwil\u0119.";
        }
        String group = groupName.toLowerCase();
        Set<String> owned = RankLimit.ownedGroups(user);
        for (Track track : RankLimit.limitedTracks(plugin)) {
            int mine;
            List<String> groups = track.getGroups();
            int target = groups.indexOf(group);
            if (target < 0 || target <= (mine = RankLimit.highest(groups, owned))) continue;
            return "Nie mo\u017cesz nada\u0107 rangi " + group + ", bo jest wy\u017csza ni\u017c Twoja (" + (String)(mine >= 0 ? (String)groups.get(mine) : "brak rangi na \u015bcie\u017cce " + track.getName()) + ").";
        }
        return null;
    }
}

