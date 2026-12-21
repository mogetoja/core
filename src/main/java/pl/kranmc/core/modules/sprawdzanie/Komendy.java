package pl.kranmc.core.modules.sprawdzanie;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import pl.kranmc.core.modules.sprawdzanie.SprawdzaniePlugin;

final class Komendy
implements CommandExecutor,
TabCompleter {
    private static final List<String> WERDYKTY = Arrays.asList("cheaty", "czysty", "brakwspolpracy");
    private static final List<String> RODZAJE = Arrays.asList("cheaty", "brakwspolpracy", "przyznanie");
    private static final List<String> CZASY = Arrays.asList("1d", "3d", "7d", "14d", "30d", "perm");
    private final SprawdzaniePlugin plugin;

    Komendy(SprawdzaniePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean onCommand(CommandSender kto, Command komenda, String alias, String[] args) {
        String nazwa = komenda.getName().toLowerCase(Locale.ROOT);
        if (nazwa.equals("ustawczasbana")) {
            return this.czasBana(kto, args);
        }
        if (!nazwa.equals("sprawdz")) {
            this.ustaw(kto, nazwa.equals("ustawmiejsceczystego") ? "czysty" : "sprawdzanie");
            return true;
        }
        if (kto instanceof Player && this.plugin.sprawdzani.containsKey(((Player)kto).getUniqueId())) {
            this.plugin.blad(kto, "Nie mo\u017cesz tego u\u017cy\u0107, gdy jeste\u015b sprawdzany.");
            return true;
        }
        if (args.length == 0 || args.length > 2) {
            return false;
        }
        String pierwszy = args[0].toLowerCase(Locale.ROOT);
        if (WERDYKTY.contains(pierwszy)) {
            this.werdykt(kto, pierwszy, args.length == 2 ? args[1] : null);
        } else if (args.length == 2) {
            String drugi = args[1].toLowerCase(Locale.ROOT);
            if (!WERDYKTY.contains(drugi)) {
                return false;
            }
            this.werdykt(kto, drugi, args[0]);
        } else {
            this.start(kto, args[0]);
        }
        return true;
    }

    private boolean czasBana(CommandSender kto, String[] args) {
        if (args.length == 0) {
            for (String rodzaj : RODZAJE) {
                kto.sendMessage(String.valueOf(ChatColor.GREEN) + rodzaj + ": " + this.plugin.czasBana(rodzaj));
            }
            kto.sendMessage(String.valueOf(ChatColor.GREEN) + "Zmiana: /ustawczasbana <rodzaj> <czas|perm>");
            return true;
        }
        String rodzaj = args[0].toLowerCase(Locale.ROOT);
        if (args.length > 2 || !RODZAJE.contains(rodzaj)) {
            return false;
        }
        if (args.length == 1) {
            kto.sendMessage(String.valueOf(ChatColor.GREEN) + "Czas bana za " + rodzaj + ": " + this.plugin.czasBana(rodzaj));
            return true;
        }
        String czas = args[1].toLowerCase(Locale.ROOT);
        if (!czas.equals("perm") && !czas.matches("[1-9][0-9]{0,5}(s|m|h|d|w|mo|y)")) {
            this.plugin.blad(kto, "Z\u0142y czas. Przyk\u0142ady: 30m, 12h, 7d, 2w, 1mo, 1y, perm");
            return true;
        }
        this.plugin.ustawCzasBana(rodzaj, czas);
        kto.sendMessage(String.valueOf(ChatColor.GREEN) + "Ustawiono czas bana za " + rodzaj + ": " + czas);
        this.plugin.log(kto.getName() + " ustawi\u0142 czas bana za " + rodzaj + ": " + czas, 15844367);
        return true;
    }

    private void ustaw(CommandSender kto, String miejsce) {
        if (!(kto instanceof Player)) {
            this.plugin.blad(kto, "Tej komendy mo\u017cna u\u017cy\u0107 tylko w grze.");
            return;
        }
        this.plugin.ustawMiejsce(miejsce, ((Player)kto).getLocation());
        kto.sendMessage(String.valueOf(ChatColor.GREEN) + (miejsce.equals("czysty") ? "Ustawiono miejsce czystego." : "Ustawiono miejsce sprawdzania."));
    }

    private void start(CommandSender kto, String nick) {
        if (!(kto instanceof Player)) {
            this.plugin.blad(kto, "Sprawdzanie mo\u017cna rozpocz\u0105\u0107 tylko w grze.");
            return;
        }
        Player gracz = Bukkit.getPlayerExact((String)nick);
        if (gracz == null) {
            this.plugin.blad(kto, "Gracz " + nick + " nie jest online.");
        } else if (gracz.getUniqueId().equals(((Player)kto).getUniqueId())) {
            this.plugin.blad(kto, "Nie mo\u017cesz sprawdzi\u0107 samego siebie.");
        } else if (this.plugin.sprawdzani.containsKey(gracz.getUniqueId())) {
            this.plugin.blad(kto, "Ten gracz jest ju\u017c sprawdzany.");
        } else {
            this.plugin.rozpocznij((Player)kto, gracz);
        }
    }

    private void werdykt(CommandSender kto, String werdykt, String nick) {
        String powod;
        SprawdzaniePlugin.Sprawdzanie s = null;
        if (nick != null) {
            s = this.plugin.znajdz(nick);
        } else if (this.plugin.sprawdzani.size() == 1) {
            s = this.plugin.sprawdzani.values().iterator().next();
        }
        if (s == null) {
            this.plugin.blad(kto, nick == null ? "Podaj nick: /sprawdz " + werdykt + " <gracz>" : "Gracz " + nick + " nie jest sprawdzany.");
            return;
        }
        if (werdykt.equals("czysty")) {
            this.plugin.czysty(s, kto.getName());
            return;
        }
        String string = powod = werdykt.equals("cheaty") ? "cheaty" : "brak wsp\u00f3\u0142pracy";
        if (!this.plugin.zbanuj(s, kto.getName(), werdykt, powod)) {
            this.plugin.blad(kto, "Nie uda\u0142o si\u0119 wykona\u0107 komendy bana - popraw config.yml (szczeg\u00f3\u0142y w konsoli).");
        }
    }

    public List<String> onTabComplete(CommandSender kto, Command komenda, String alias, String[] args) {
        ArrayList<String> podpowiedzi = new ArrayList<String>();
        boolean czas = komenda.getName().equalsIgnoreCase("ustawczasbana");
        if (!czas && !komenda.getName().equalsIgnoreCase("sprawdz")) {
            return podpowiedzi;
        }
        if (czas) {
            if (args.length == 1) {
                podpowiedzi.addAll(RODZAJE);
            } else if (args.length == 2) {
                podpowiedzi.addAll(CZASY);
            }
        } else if (args.length == 1) {
            podpowiedzi.addAll(WERDYKTY);
            for (Player p2 : Bukkit.getOnlinePlayers()) {
                if (kto instanceof Player && !((Player)kto).canSee(p2)) continue;
                podpowiedzi.add(p2.getName());
            }
        } else if (args.length == 2) {
            if (WERDYKTY.contains(args[0].toLowerCase(Locale.ROOT))) {
                for (SprawdzaniePlugin.Sprawdzanie s : this.plugin.sprawdzani.values()) {
                    podpowiedzi.add(s.nick);
                }
            } else {
                podpowiedzi.addAll(WERDYKTY);
            }
        }
        if (args.length > 0) {
            String wpisane = args[args.length - 1].toLowerCase(Locale.ROOT);
            podpowiedzi.removeIf(p -> !p.toLowerCase(Locale.ROOT).startsWith(wpisane));
        }
        return podpowiedzi;
    }
}

