package pl.kranmc.core.modules.komendy;

import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

final class ModeNotice {
    private ModeNotice() {
    }

    static void err(CommandSender s, String msg) {
        s.sendMessage(String.valueOf(ChatColor.RED) + "\u2718 " + String.valueOf(ChatColor.GRAY) + msg);
    }

    static void usage(CommandSender s, String msg) {
        s.sendMessage(String.valueOf(ChatColor.YELLOW) + "\u27a4 " + String.valueOf(ChatColor.GRAY) + "U\u017cycie: " + String.valueOf(ChatColor.WHITE) + msg);
    }

    private static String text(String mode, boolean on) {
        return (on ? "W\u0142\u0105czono " : "Wy\u0142\u0105czono ") + mode;
    }

    private static ChatColor color(boolean on) {
        return on ? ChatColor.GREEN : ChatColor.RED;
    }

    private static void title(Player p, ChatColor c, String title, String subtitle) {
        p.sendTitle(String.valueOf(c) + String.valueOf(ChatColor.BOLD) + title, (String)(subtitle.isEmpty() ? "" : String.valueOf(c) + String.valueOf(ChatColor.BOLD) + subtitle), 10, 50, 10);
    }

    static void self(Player p, String mode, boolean on) {
        ChatColor c = ModeNotice.color(on);
        String t = ModeNotice.text(mode, on);
        p.sendMessage(String.valueOf(c) + t);
        ModeNotice.title(p, c, t, "");
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, on ? 1.4f : 0.8f);
    }

    static void other(CommandSender admin, Player target, String mode, boolean on) {
        ModeNotice.self(target, mode, on);
        ChatColor c = ModeNotice.color(on);
        String t = ModeNotice.text(mode, on);
        admin.sendMessage(String.valueOf(c) + t + " dla gracza " + target.getName());
        if (admin instanceof Player) {
            Player a = (Player)admin;
            ModeNotice.title(a, c, t, "dla gracza " + target.getName());
        }
    }
}

