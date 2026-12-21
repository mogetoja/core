package pl.kranmc.core.modules.deathbackup;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.modules.deathbackup.DeathBackupPlugin;

public final class Webhook {
    private Webhook() {
    }

    public static void sendEmbed(DeathBackupPlugin plugin, String url, String title, int color, String description) {
        if (url == null || url.isBlank()) {
            return;
        }
        String json = "{\"embeds\":[{\"title\":\"" + Webhook.escape(title) + "\",\"description\":\"" + Webhook.escape(description) + "\",\"color\":" + color + ",\"timestamp\":\"" + String.valueOf(Instant.now()) + "\",\"footer\":{\"text\":\"DeathBackup\"}}],\"allowed_mentions\":{\"parse\":[]}}";
        Bukkit.getScheduler().runTaskAsynchronously(plugin.core(), () -> {
            try {
                HttpURLConnection c = (HttpURLConnection)URI.create(url.trim()).toURL().openConnection();
                c.setRequestMethod("POST");
                c.setConnectTimeout(5000);
                c.setReadTimeout(10000);
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                c.setRequestProperty("User-Agent", "DeathBackup");
                try (OutputStream os = c.getOutputStream();){
                    os.write(json.getBytes(StandardCharsets.UTF_8));
                }
                int code = c.getResponseCode();
                if (code < 200 || code >= 300) {
                    plugin.getLogger().warning("Webhook Discorda zwrocil kod " + code);
                }
                c.disconnect();
            }
            catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Nie udalo sie wyslac webhooka: " + ex.getMessage());
            }
        });
    }

    private static String escape(String s) {
        StringBuilder sb = new StringBuilder();
        block7: for (char ch : s.toCharArray()) {
            switch (ch) {
                case '\"': {
                    sb.append("\\\"");
                    continue block7;
                }
                case '\\': {
                    sb.append("\\\\");
                    continue block7;
                }
                case '\n': {
                    sb.append("\\n");
                    continue block7;
                }
                case '\r': {
                    sb.append("\\r");
                    continue block7;
                }
                case '\t': {
                    sb.append("\\t");
                    continue block7;
                }
                default: {
                    if (ch < ' ') {
                        sb.append(String.format("\\u%04x", ch));
                        continue block7;
                    }
                    sb.append(ch);
                }
            }
        }
        return sb.toString();
    }
}

