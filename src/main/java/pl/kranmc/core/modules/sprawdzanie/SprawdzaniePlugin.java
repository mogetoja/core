package pl.kranmc.core.modules.sprawdzanie;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.ModuleBase;
import pl.kranmc.core.modules.sprawdzanie.Komendy;
import pl.kranmc.core.modules.sprawdzanie.Logi;
import pl.kranmc.core.modules.sprawdzanie.Zdarzenia;

public final class SprawdzaniePlugin
extends ModuleBase {
    final Map<UUID, Sprawdzanie> sprawdzani = new LinkedHashMap<UUID, Sprawdzanie>();
    final List<String> doTeleportu = new ArrayList<String>();
    private File plikDanych;
    private YamlConfiguration dane;
    private Logi logi;

    public void onEnable() {
        this.saveDefaultConfig();
        this.logi = new Logi(this);
        this.wczytajDane();
        Komendy komendy = new Komendy(this);
        for (String nazwa : new String[]{"sprawdz", "ustawczasbana", "ustawmiejscesprawdzania", "ustawmiejsceczystego"}) {
            PluginCommand komenda = this.getCommand(nazwa);
            komenda.setExecutor((CommandExecutor)komendy);
            komenda.setTabCompleter((TabCompleter)komendy);
        }
        Bukkit.getPluginManager().registerEvents((Listener)new Zdarzenia(this), this.core());
        Bukkit.getScheduler().runTaskTimer(this.core(), this::odswiez, 20L, 20L);
    }

    void rozpocznij(Player admin, Player gracz) {
        Location miejsce = this.miejsce("sprawdzanie");
        if (miejsce == null || this.miejsce("czysty") == null) {
            this.blad((CommandSender)admin, "Najpierw ustaw /ustawmiejscesprawdzania i /ustawmiejsceczystego (\u015bwiat musi by\u0107 za\u0142adowany).");
            return;
        }
        if (!gracz.teleport(miejsce)) {
            this.blad((CommandSender)admin, "Nie uda\u0142o si\u0119 przeteleportowa\u0107 gracza (np. siedzi w poje\u017adzie).");
            return;
        }
        admin.teleport(miejsce);
        Sprawdzanie s = new Sprawdzanie(gracz.getUniqueId(), gracz.getName(), admin.getName());
        this.sprawdzani.put(s.uuid, s);
        this.doTeleportu.remove(s.uuid.toString());
        this.zapiszDane();
        this.pokazEkran(gracz);
        this.wiadomoscNaChat(gracz);
        this.oglos(ChatColor.RED, "sprawdzany", s.nick, s.admin, "", "");
        this.logi.zapisz(s.admin + " rozpocz\u0105\u0142 sprawdzanie gracza " + s.nick, 15844367);
    }

    void czysty(Sprawdzanie s, String admin) {
        this.sprawdzani.remove(s.uuid);
        Player gracz = Bukkit.getPlayer((UUID)s.uuid);
        Location miejsce = this.miejsce("czysty");
        if (gracz != null) {
            gracz.resetTitle();
        }
        if (gracz == null || miejsce == null || !gracz.teleport(miejsce)) {
            this.doTeleportu.add(s.uuid.toString());
        }
        this.zapiszDane();
        this.oglos(ChatColor.GREEN, "czysty", s.nick, admin, "", "");
        this.logi.zapisz(s.nick + " jest czysty. Sprawdza\u0142: " + s.admin + ", werdykt: " + admin, 3066993);
    }

    boolean zbanuj(Sprawdzanie s, String admin, String rodzaj, String powod) {
        String czas = this.czasBana(rodzaj);
        boolean perm = czas.equals("perm");
        String sekcja = (perm ? "komendy." : "komendy-czasowe.") + rodzaj;
        List<String> komendy = this.getConfig().getStringList(sekcja);
        if (komendy.isEmpty()) {
            this.getLogger().warning("Brak komend w config.yml: " + sekcja);
            return false;
        }
        if (!perm && komendy.stream().noneMatch(k -> k.contains("{czas}"))) {
            this.getLogger().warning("Brak {czas} w komendzie w config.yml: " + sekcja);
            return false;
        }
        String czasOpis = perm ? "zawsze" : czas;
        this.sprawdzani.remove(s.uuid);
        boolean udane = true;
        for (String wzor : komendy) {
            String komenda = wzor.replace("{gracz}", s.nick).replace("{admin}", admin).replace("{czas}", czas);
            if (komenda.startsWith("/")) {
                komenda = komenda.substring(1);
            }
            try {
                udane = Bukkit.dispatchCommand((CommandSender)Bukkit.getConsoleSender(), (String)komenda);
            }
            catch (RuntimeException e) {
                this.getLogger().warning("Blad komendy: " + e.getMessage());
                udane = false;
            }
            if (udane) continue;
            this.getLogger().warning("Nie udalo sie wykonac komendy: " + komenda);
            break;
        }
        if (!udane) {
            this.sprawdzani.put(s.uuid, s);
            this.logi.zapisz("B\u0141\u0104D: ban dla " + s.nick + " nie zosta\u0142 wykonany (" + rodzaj + ")", 15844367);
            return false;
        }
        this.zapiszDane();
        Player gracz = Bukkit.getPlayer((UUID)s.uuid);
        if (gracz != null) {
            gracz.resetTitle();
        }
        this.oglos(ChatColor.RED, "zbanowany", s.nick, admin, powod, czasOpis);
        this.logi.zapisz(s.nick + " zosta\u0142 zbanowany za " + powod + " (czas: " + czasOpis + "). Sprawdza\u0142: " + s.admin + ", werdykt: " + admin, 15158332);
        return true;
    }

    void log(String tekst, int kolor) {
        this.logi.zapisz(tekst, kolor);
    }

    Sprawdzanie znajdz(String nick) {
        for (Sprawdzanie s : this.sprawdzani.values()) {
            if (!s.nick.equalsIgnoreCase(nick)) continue;
            return s;
        }
        return null;
    }

    String czasBana(String rodzaj) {
        String czas = this.dane.getString("czasy." + rodzaj);
        return czas == null ? "perm" : czas;
    }

    void ustawCzasBana(String rodzaj, String czas) {
        this.dane.set("czasy." + rodzaj, (Object)czas);
        this.zapiszDane();
    }

    static String kolor(String tekst) {
        return ChatColor.translateAlternateColorCodes((char)'&', (String)tekst);
    }

    void blad(CommandSender kto, String tekst) {
        kto.sendMessage(String.valueOf(ChatColor.RED) + tekst);
    }

    private void oglos(ChatColor kolor, String klucz, String gracz, String admin, String powod, String czas) {
        String linia = String.valueOf(kolor) + this.getConfig().getString("ogloszenia.linia", "================================");
        String tresc = String.valueOf(kolor) + this.getConfig().getString("ogloszenia." + klucz, "{gracz}").replace("{gracz}", gracz).replace("{admin}", admin).replace("{powod}", powod).replace("{czas}", czas);
        Bukkit.broadcastMessage((String)linia);
        Bukkit.broadcastMessage((String)tresc);
        Bukkit.broadcastMessage((String)linia);
    }

    void pokazEkran(Player gracz) {
        gracz.sendTitle(SprawdzaniePlugin.kolor(this.getConfig().getString("ekran.tytul", "")), SprawdzaniePlugin.kolor(this.getConfig().getString("ekran.podtytul", "")), 0, 40, 10);
    }

    void wiadomoscNaChat(Player gracz) {
        for (String linia : this.getConfig().getStringList("ekran.chat")) {
            gracz.sendMessage(SprawdzaniePlugin.kolor(linia));
        }
    }

    private void odswiez() {
        int co = this.getConfig().getInt("przypomnienie-co-sekund", 20);
        for (Sprawdzanie s : this.sprawdzani.values()) {
            Player gracz = Bukkit.getPlayer((UUID)s.uuid);
            if (gracz == null) continue;
            this.pokazEkran(gracz);
            ++s.sekundy;
            if (co <= 0 || s.sekundy % co != 0) continue;
            this.wiadomoscNaChat(gracz);
        }
    }

    void ustawMiejsce(String nazwa, Location l) {
        String p = "miejsca." + nazwa + ".";
        this.dane.set(p + "swiat", (Object)l.getWorld().getName());
        this.dane.set(p + "x", (Object)l.getX());
        this.dane.set(p + "y", (Object)l.getY());
        this.dane.set(p + "z", (Object)l.getZ());
        this.dane.set(p + "yaw", (Object)l.getYaw());
        this.dane.set(p + "pitch", (Object)l.getPitch());
        this.zapiszDane();
    }

    Location miejsce(String nazwa) {
        World w;
        String p = "miejsca." + nazwa + ".";
        String swiat = this.dane.getString(p + "swiat");
        World world = w = swiat == null ? null : Bukkit.getWorld((String)swiat);
        if (w == null) {
            return null;
        }
        return new Location(w, this.dane.getDouble(p + "x"), this.dane.getDouble(p + "y"), this.dane.getDouble(p + "z"), (float)this.dane.getDouble(p + "yaw"), (float)this.dane.getDouble(p + "pitch"));
    }

    private void wczytajDane() {
        this.plikDanych = new File(this.getDataFolder(), "dane.yml");
        this.dane = YamlConfiguration.loadConfiguration((File)this.plikDanych);
        ConfigurationSection sekcja = this.dane.getConfigurationSection("sprawdzani");
        if (sekcja != null) {
            for (String id : sekcja.getKeys(false)) {
                UUID uuid = UUID.fromString(id);
                this.sprawdzani.put(uuid, new Sprawdzanie(uuid, sekcja.getString(id + ".nick"), sekcja.getString(id + ".admin")));
            }
        }
        this.doTeleportu.addAll(this.dane.getStringList("do-teleportu"));
    }

    void zapiszDane() {
        this.dane.set("sprawdzani", null);
        for (Sprawdzanie s : this.sprawdzani.values()) {
            this.dane.set("sprawdzani." + String.valueOf(s.uuid) + ".nick", (Object)s.nick);
            this.dane.set("sprawdzani." + String.valueOf(s.uuid) + ".admin", (Object)s.admin);
        }
        this.dane.set("do-teleportu", new ArrayList<String>(this.doTeleportu));
        try {
            this.dane.save(this.plikDanych);
        }
        catch (IOException e) {
            this.getLogger().warning("Nie mozna zapisac dane.yml: " + e.getMessage());
        }
    }

    static final class Sprawdzanie {
        final UUID uuid;
        final String nick;
        final String admin;
        int sekundy;

        Sprawdzanie(UUID uuid, String nick, String admin) {
            this.uuid = uuid;
            this.nick = nick;
            this.admin = admin;
        }
    }
}

