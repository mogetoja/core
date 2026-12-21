package pl.kranmc.core.modules.sprawdzanie;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.modules.sprawdzanie.SprawdzaniePlugin;

final class Zdarzenia
implements Listener {
    private final SprawdzaniePlugin plugin;
    private final Set<UUID> wyrzuceni = new HashSet<UUID>();

    Zdarzenia(SprawdzaniePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void naChat(AsyncPlayerChatEvent e) {
        if (!Zdarzenia.czyPrzyznanie(e.getMessage())) {
            return;
        }
        UUID uuid = e.getPlayer().getUniqueId();
        Bukkit.getScheduler().runTask(this.plugin.core(), () -> {
            SprawdzaniePlugin.Sprawdzanie s = this.plugin.sprawdzani.get(uuid);
            if (s == null) {
                return;
            }
            this.plugin.log(s.nick + " przyzna\u0142 si\u0119 (sprawdza\u0142: " + s.admin + ")", 15158332);
            if (this.plugin.getConfig().getBoolean("ban-po-przyznaniu", true)) {
                this.plugin.zbanuj(s, s.admin, "przyznanie", "cheaty");
            }
        });
    }

    static boolean czyPrzyznanie(String wiadomosc) {
        String t = wiadomosc.toLowerCase(Locale.ROOT).replace('\u0119', 'e').replaceAll("[\"'.!]", "").trim().replaceAll("\\s+", " ");
        return t.equals("przyznaje sie");
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void naWyrzucenie(PlayerKickEvent e) {
        this.wyrzuceni.add(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void naWyjscie(PlayerQuitEvent e) {
        UUID uuid = e.getPlayer().getUniqueId();
        boolean wyrzucony = this.wyrzuceni.remove(uuid);
        SprawdzaniePlugin.Sprawdzanie s = this.plugin.sprawdzani.get(uuid);
        if (s == null) {
            return;
        }
        this.plugin.log(s.nick + (wyrzucony ? " zosta\u0142 wyrzucony" : " wyszed\u0142 z serwera") + " podczas sprawdzania (sprawdza\u0142: " + s.admin + ")", 15844367);
        if (!wyrzucony && this.plugin.getConfig().getBoolean("ban-za-wyjscie", false)) {
            Bukkit.getScheduler().runTask(this.plugin.core(), () -> {
                if (this.plugin.sprawdzani.get(uuid) == s) {
                    this.plugin.zbanuj(s, s.admin, "brakwspolpracy", "brak wsp\u00f3\u0142pracy");
                }
            });
        }
    }

    @EventHandler
    public void naWejscie(PlayerJoinEvent e) {
        Player gracz = e.getPlayer();
        UUID uuid = gracz.getUniqueId();
        Bukkit.getScheduler().runTaskLater(this.plugin.core(), () -> {
            Location miejsce;
            if (!gracz.isOnline()) {
                return;
            }
            if (this.plugin.sprawdzani.containsKey(uuid)) {
                Location miejsce2 = this.plugin.miejsce("sprawdzanie");
                if (miejsce2 != null) {
                    gracz.teleport(miejsce2);
                }
                this.plugin.pokazEkran(gracz);
                this.plugin.wiadomoscNaChat(gracz);
                this.plugin.log(gracz.getName() + " wr\u00f3ci\u0142 na serwer w trakcie sprawdzania", 15844367);
            } else if (this.plugin.doTeleportu.contains(uuid.toString()) && (miejsce = this.plugin.miejsce("czysty")) != null && gracz.teleport(miejsce)) {
                this.plugin.doTeleportu.remove(uuid.toString());
                this.plugin.zapiszDane();
            }
        }, 10L);
    }
}

