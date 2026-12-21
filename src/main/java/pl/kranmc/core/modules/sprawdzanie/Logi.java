package pl.kranmc.core.modules.sprawdzanie;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import pl.kranmc.core.modules.sprawdzanie.SprawdzaniePlugin;

final class Logi {
    static final int CZERWONY = 15158332;
    static final int ZIELONY = 3066993;
    static final int ZOLTY = 15844367;
    private static final DateTimeFormatter CZAS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final SprawdzaniePlugin plugin;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();

    Logi(SprawdzaniePlugin plugin) {
        this.plugin = plugin;
    }

    void zapisz(String tekst, int kolor) {
        String linia = "[" + LocalDateTime.now().format(CZAS) + "] " + tekst + System.lineSeparator();
        try {
            Files.createDirectories(this.plugin.getDataFolder().toPath(), new FileAttribute[0]);
            Files.write(this.plugin.getDataFolder().toPath().resolve("logi.txt"), linia.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
        catch (IOException e) {
            this.plugin.getLogger().warning("Nie mozna zapisac logu: " + e.getMessage());
        }
        this.webhook(tekst, kolor);
    }

    private void webhook(String tekst, int kolor) {
        String url = this.plugin.getConfig().getString("webhook-url", "").trim();
        if (url.isEmpty()) {
            return;
        }
        String opis = tekst.replace("_", "\\_");
        String json = "{\"allowed_mentions\":{\"parse\":[]},\"embeds\":[{\"title\":\"Sprawdzanie\",\"description\":\"" + Logi.json(opis) + "\",\"color\":" + kolor + "}]}";
        try {
            HttpRequest zapytanie = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10L)).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8)).build();
            this.http.sendAsync(zapytanie, HttpResponse.BodyHandlers.discarding()).whenComplete((odp, blad) -> {
                if (blad != null) {
                    this.plugin.getLogger().warning("Webhook nie dziala: " + blad.getClass().getSimpleName());
                } else if (odp.statusCode() >= 300) {
                    this.plugin.getLogger().warning("Webhook zwrocil kod " + odp.statusCode());
                }
            });
        }
        catch (IllegalArgumentException e) {
            this.plugin.getLogger().warning("Zly link webhooka w config.yml");
        }
    }

    static String json(String s) {
        StringBuilder out = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '\"' || c == '\\') {
                out.append('\\').append(c);
                continue;
            }
            if (c < ' ') {
                out.append(String.format("\\u%04x", c));
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }
}

