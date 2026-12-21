package pl.kranmc.core.modules.deathbackup;

import pl.kranmc.core.modules.deathbackup.DeathBackupPlugin;
import pl.kranmc.core.modules.deathbackup.Webhook;

public final class DiscordLog {
    private static final int COLOR_PENDING = 15844367;
    private static final int COLOR_VERIFIED = 3447003;
    private static final int COLOR_GRANT = 15965202;
    private static final int COLOR_CLAIM = 3066993;
    private static final int COLOR_REJECT = 15158332;

    private DiscordLog() {
    }

    private static void post(DeathBackupPlugin plugin, String title, int color, String description) {
        String url = plugin.getConfig().getString("discord-webhook", "");
        if (url == null || url.isBlank()) {
            return;
        }
        Webhook.sendEmbed(plugin, url, title, color, description);
    }

    private static String nick(String n) {
        return n == null || n.isBlank() ? "?" : n;
    }

    public static void grant(DeathBackupPlugin plugin, String owner, String admin) {
        DiscordLog.post(plugin, "Nadano", 15965202, "Administrator **" + DiscordLog.nick(admin) + "** nadal backupa dla gracza **" + DiscordLog.nick(owner) + "**.");
    }

    public static void verified(DeathBackupPlugin plugin, String owner, String requester, String verifier) {
        DiscordLog.post(plugin, "Zweryfikowano", 3447003, "Administrator **" + DiscordLog.nick(verifier) + "** zweryfikowal backup gracza **" + DiscordLog.nick(owner) + "** (wystawil: **" + DiscordLog.nick(requester) + "**). Backup zostal nadany.");
    }

    public static void claim(DeathBackupPlugin plugin, String owner, String admin, String verifier) {
        String ver = verifier == null || verifier.isBlank() ? "" : ", zweryfikowal: **" + verifier + "**";
        DiscordLog.post(plugin, "Odebrano", 3066993, "Gracz **" + DiscordLog.nick(owner) + "** odebral backup nadany przez administratora **" + DiscordLog.nick(admin) + "**" + ver + ".");
    }

    public static void pending(DeathBackupPlugin plugin, String owner, String requester) {
        DiscordLog.post(plugin, "Wyslano do weryfikacji", 15844367, "Administrator **" + DiscordLog.nick(requester) + "** wyslal backup gracza **" + DiscordLog.nick(owner) + "** do weryfikacji.");
    }

    public static void rejected(DeathBackupPlugin plugin, String owner, String requester, String verifier) {
        DiscordLog.post(plugin, "Odrzucono", 15158332, "Administrator **" + DiscordLog.nick(verifier) + "** odrzucil backup gracza **" + DiscordLog.nick(owner) + "** (wystawil: **" + DiscordLog.nick(requester) + "**).");
    }
}

