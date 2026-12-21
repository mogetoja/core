package pl.kranmc.core.modules.dajitemy;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.ModuleBase;

public class DajPlugin
extends ModuleBase
implements Listener,
TabExecutor {
    private static final String PREFIX = ChatColor.GOLD + "[Daj] " + ChatColor.RESET;
    private File dataFile;
    private YamlConfiguration data;
    private final Map<String, Kat> daj = new HashMap<String, Kat>();
    private final Map<String, Kat> admin = new HashMap<String, Kat>();
    private final Map<String, String> czesci = new HashMap<String, String>();

    public void onEnable() {
        if (!this.getDataFolder().exists()) {
            this.getDataFolder().mkdirs();
        }
        this.dataFile = new File(this.getDataFolder(), "data.yml");
        this.data = YamlConfiguration.loadConfiguration((File)this.dataFile);
        for (Kat k : Kat.values()) {
            this.daj.put(k.dajCmd, k);
            this.admin.put(k.adminCmd, k);
            this.getCommand(k.dajCmd).setExecutor((CommandExecutor)this);
            this.getCommand(k.dajCmd).setTabCompleter((TabCompleter)this);
            this.getCommand(k.adminCmd).setExecutor((CommandExecutor)this);
            this.getCommand(k.adminCmd).setTabCompleter((TabCompleter)this);
        }
        this.czesci.put("dajbanie", "BANIA");
        this.czesci.put("dajklate", "_CHESTPLATE");
        this.czesci.put("dajspodnie", "_LEGGINGS");
        this.czesci.put("dajbuty", "_BOOTS");
        for (String c : this.czesci.keySet()) {
            this.getCommand(c).setExecutor((CommandExecutor)this);
            this.getCommand(c).setTabCompleter((TabCompleter)this);
        }
        Bukkit.getPluginManager().registerEvents((Listener)this, this.core());
    }

    private void zapisz() {
        try {
            this.data.save(this.dataFile);
        }
        catch (IOException e) {
            this.getLogger().severe("Nie udalo sie zapisac data.yml: " + e.getMessage());
        }
    }

    private String sciezka(Kat k, String nazwa) {
        return k.klucz + "." + nazwa.toLowerCase(Locale.ROOT);
    }

    private List<ItemStack> pobierz(Kat k, String nazwa) {
        ArrayList<ItemStack> wynik = new ArrayList<ItemStack>();
        List lista = this.data.getList(this.sciezka(k, nazwa));
        if (lista == null) {
            return null;
        }
        for (Object o : lista) {
            if (!(o instanceof ItemStack)) continue;
            wynik.add((ItemStack)o);
        }
        return wynik;
    }

    private Set<String> nazwy(Kat k) {
        ConfigurationSection sec = this.data.getConfigurationSection(k.klucz);
        if (sec == null) {
            return new TreeSet<String>();
        }
        return new TreeSet<String>(sec.getKeys(false));
    }

    private static boolean pasuje(Material m, String koncowka) {
        String n = m.name();
        if (koncowka.equals("BANIA")) {
            if (n.contains("PATTERN") || n.contains("SHERD") || n.contains("BANNER")) {
                return false;
            }
            return n.contains("HEAD") || n.contains("SKULL");
        }
        return n.endsWith(koncowka);
    }

    private static boolean pusty(ItemStack i) {
        return i == null || i.getType() == Material.AIR || i.getAmount() <= 0;
    }

    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String name = cmd.getName().toLowerCase(Locale.ROOT);
        if (this.daj.containsKey(name)) {
            return this.komendaDaj(sender, this.daj.get(name), name, args, null);
        }
        if (this.czesci.containsKey(name)) {
            return this.komendaDaj(sender, Kat.SET, name, args, this.czesci.get(name));
        }
        if (this.admin.containsKey(name)) {
            return this.komendaAdmin(sender, this.admin.get(name), name, args);
        }
        return false;
    }

    private boolean komendaDaj(CommandSender sender, Kat k, String cmd, String[] args, String koncowka) {
        if (!sender.hasPermission("krancore.dajitemy.daj")) {
            sender.sendMessage(PREFIX + ChatColor.RED + "Brak uprawnien.");
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(PREFIX + ChatColor.RED + "Uzycie: /" + cmd + " <nick> <nazwa/liczba> [ilosc]");
            return true;
        }
        Player cel = Bukkit.getPlayerExact((String)args[0]);
        if (cel == null) {
            sender.sendMessage(PREFIX + ChatColor.RED + "Gracz " + args[0] + " nie jest online.");
            return true;
        }
        String nazwa = args[1];
        List<ItemStack> items = this.pobierz(k, nazwa);
        if (items == null || items.isEmpty()) {
            sender.sendMessage(PREFIX + ChatColor.RED + "Nie ma takiego (" + k.nazwa + "): " + nazwa + ". Dodaj przez /" + k.adminCmd + " dodaj " + nazwa);
            return true;
        }
        if (koncowka != null) {
            ArrayList<ItemStack> czesc = new ArrayList<ItemStack>();
            for (ItemStack i : items) {
                if (!DajPlugin.pasuje(i.getType(), koncowka)) continue;
                czesc.add(i);
            }
            if (czesc.isEmpty()) {
                sender.sendMessage(PREFIX + ChatColor.RED + "Set '" + nazwa + "' nie ma tej czesci.");
                return true;
            }
            items = czesc;
        }
        int ilosc = 1;
        if (args.length >= 3) {
            try {
                ilosc = Integer.parseInt(args[2]);
            }
            catch (NumberFormatException e) {
                sender.sendMessage(PREFIX + ChatColor.RED + "Ilosc musi byc liczba.");
                return true;
            }
            if (ilosc < 1 || ilosc > 10000) {
                sender.sendMessage(PREFIX + ChatColor.RED + "Ilosc musi byc od 1 do 10000.");
                return true;
            }
        }
        for (ItemStack wzor : items) {
            int porcja;
            int max = Math.max(1, wzor.getMaxStackSize());
            for (long lacznie = (long)wzor.getAmount() * (long)ilosc; lacznie > 0L; lacznie -= (long)porcja) {
                porcja = (int)Math.min((long)max, lacznie);
                ItemStack kopia = wzor.clone();
                kopia.setAmount(porcja);
                HashMap<Integer, ItemStack> reszta = cel.getInventory().addItem(new ItemStack[]{kopia});
                for (ItemStack nadmiar : reszta.values()) {
                    cel.getWorld().dropItemNaturally(cel.getLocation(), nadmiar);
                }
            }
        }
        sender.sendMessage(PREFIX + ChatColor.GREEN + "Dano " + cel.getName() + " " + k.nazwa + " '" + nazwa + "' x" + ilosc + ".");
        if (sender != cel) {
            cel.sendMessage(PREFIX + ChatColor.GREEN + "Otrzymales " + k.nazwa + " '" + nazwa + "' x" + ilosc + ".");
        }
        return true;
    }

    private boolean komendaAdmin(CommandSender sender, Kat k, String cmd, String[] args) {
        if (!sender.hasPermission("krancore.dajitemy.admin")) {
            sender.sendMessage(PREFIX + ChatColor.RED + "Brak uprawnien.");
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(PREFIX + ChatColor.RED + "Uzycie: /" + cmd + " <dodaj|usun|lista> [nazwa/liczba]");
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("lista")) {
            Set<String> n = this.nazwy(k);
            if (n.isEmpty()) {
                sender.sendMessage(PREFIX + ChatColor.YELLOW + "Brak zapisanych (" + k.nazwa + ").");
            } else {
                sender.sendMessage(PREFIX + ChatColor.YELLOW + k.nazwa + ": " + String.join((CharSequence)", ", n));
            }
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(PREFIX + ChatColor.RED + "Uzycie: /" + cmd + " " + sub + " <nazwa/liczba>");
            return true;
        }
        String nazwa = args[1];
        if (sub.equals("usun")) {
            if (this.pobierz(k, nazwa) == null) {
                sender.sendMessage(PREFIX + ChatColor.RED + "Nie ma takiego: " + nazwa);
                return true;
            }
            this.data.set(this.sciezka(k, nazwa), null);
            this.zapisz();
            sender.sendMessage(PREFIX + ChatColor.GREEN + "Usunieto " + k.nazwa + " '" + nazwa + "'.");
            return true;
        }
        if (sub.equals("dodaj")) {
            Inventory inv;
            if (!(sender instanceof Player)) {
                sender.sendMessage(PREFIX + ChatColor.RED + "Tylko gracz moze otworzyc GUI.");
                return true;
            }
            Player p = (Player)sender;
            GuiHolder holder = new GuiHolder(k, nazwa.toLowerCase(Locale.ROOT));
            String tytul = ChatColor.DARK_GRAY + "Ustaw " + k.nazwa + ": " + nazwa;
            if (tytul.length() > 32) {
                tytul = tytul.substring(0, 32);
            }
            holder.inv = inv = Bukkit.createInventory((InventoryHolder)holder, (int)54, (String)tytul);
            List<ItemStack> istniejace = this.pobierz(k, nazwa);
            if (istniejace != null) {
                for (ItemStack i : istniejace) {
                    inv.addItem(new ItemStack[]{i.clone()});
                }
            }
            p.openInventory(inv);
            p.sendMessage(PREFIX + ChatColor.YELLOW + "Wloz itemy do GUI i zamknij okno, zeby zapisac. Puste GUI = nic nie zapisze.");
            return true;
        }
        sender.sendMessage(PREFIX + ChatColor.RED + "Uzycie: /" + cmd + " <dodaj|usun|lista> [nazwa/liczba]");
        return true;
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof GuiHolder)) {
            return;
        }
        GuiHolder holder = (GuiHolder)e.getInventory().getHolder();
        ArrayList<ItemStack> lista = new ArrayList<ItemStack>();
        for (ItemStack i : e.getInventory().getContents()) {
            if (DajPlugin.pusty(i)) continue;
            lista.add(i.clone());
        }
        if (lista.isEmpty()) {
            e.getPlayer().sendMessage(PREFIX + ChatColor.RED + "GUI bylo puste - nic nie zapisano.");
            return;
        }
        this.data.set(this.sciezka(holder.kat, holder.nazwa), lista);
        this.zapisz();
        e.getPlayer().sendMessage(PREFIX + ChatColor.GREEN + "Zapisano " + holder.kat.nazwa + " '" + holder.nazwa + "' (" + lista.size() + " slotow). Daj: /" + holder.kat.dajCmd + " <nick> " + holder.nazwa + " [ilosc]");
    }

    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        String name = cmd.getName().toLowerCase(Locale.ROOT);
        ArrayList<String> out = new ArrayList<String>();
        if (this.daj.containsKey(name) || this.czesci.containsKey(name)) {
            Kat k;
            Kat kat = k = this.czesci.containsKey(name) ? Kat.SET : this.daj.get(name);
            if (args.length == 1) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (!p.getName().toLowerCase(Locale.ROOT).startsWith(args[0].toLowerCase(Locale.ROOT))) continue;
                    out.add(p.getName());
                }
            } else if (args.length == 2) {
                this.filtruj(this.nazwy(k), args[1], out);
            }
        } else if (this.admin.containsKey(name)) {
            Kat k = this.admin.get(name);
            if (args.length == 1) {
                this.filtruj(Arrays.asList("dodaj", "usun", "lista"), args[0], out);
            } else if (args.length == 2 && !args[0].equalsIgnoreCase("lista")) {
                this.filtruj(this.nazwy(k), args[1], out);
            }
        }
        return out;
    }

    private void filtruj(Collection<String> zrodlo, String prefix, List<String> out) {
        for (String s : zrodlo) {
            if (!s.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))) continue;
            out.add(s);
        }
    }

    private static enum Kat {
        EVE("eve", "dajeve", "adajeve", "eve"),
        MIECZ("miecz", "dajmiecz", "adajmiecz", "miecz"),
        TOOLSY("toolsy", "dajtoolsy", "adajtoolsy", "toolsy"),
        SET("set", "dajseta", "adajseta", "set");

        final String klucz;
        final String dajCmd;
        final String adminCmd;
        final String nazwa;

        private Kat(String klucz, String dajCmd, String adminCmd, String nazwa) {
            this.klucz = klucz;
            this.dajCmd = dajCmd;
            this.adminCmd = adminCmd;
            this.nazwa = nazwa;
        }
    }

    private static class GuiHolder
    implements InventoryHolder {
        final Kat kat;
        final String nazwa;
        Inventory inv;

        GuiHolder(Kat kat, String nazwa) {
            this.kat = kat;
            this.nazwa = nazwa;
        }

        public Inventory getInventory() {
            return this.inv;
        }
    }
}

