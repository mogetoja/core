package pl.kranmc.core.modules.deathbackup;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import pl.kranmc.core.modules.deathbackup.BackupEntry;
import pl.kranmc.core.modules.deathbackup.DeathBackupPlugin;
import pl.kranmc.core.modules.deathbackup.XpUtil;

public class BackupManager {
    public static final int MAX = 50;
    private final DeathBackupPlugin plugin;
    private final File dir;
    private final Map<UUID, List<BackupEntry>> cache = new HashMap<UUID, List<BackupEntry>>();

    public BackupManager(DeathBackupPlugin plugin) {
        this.plugin = plugin;
        this.dir = new File(plugin.getDataFolder(), "data");
        if (!this.dir.exists() && !this.dir.mkdirs()) {
            plugin.getLogger().warning("Nie udalo sie utworzyc folderu data/");
        }
    }

    private File file(UUID id) {
        return new File(this.dir, String.valueOf(id) + ".yml");
    }

    private Set<UUID> knownPlayers() {
        HashSet<UUID> ids = new HashSet<UUID>(this.cache.keySet());
        File[] files = this.dir.listFiles((d, n) -> n.endsWith(".yml"));
        if (files != null) {
            for (File f : files) {
                String n2 = f.getName();
                try {
                    ids.add(UUID.fromString(n2.substring(0, n2.length() - 4)));
                }
                catch (IllegalArgumentException illegalArgumentException) {
                    // empty catch block
                }
            }
        }
        return ids;
    }

    public List<PendingRef> allPending() {
        ArrayList<PendingRef> out = new ArrayList<PendingRef>();
        for (UUID id : this.knownPlayers()) {
            for (BackupEntry e : this.get(id)) {
                if (!e.pendingVerify) continue;
                String n = Bukkit.getOfflinePlayer((UUID)id).getName();
                out.add(new PendingRef(id, n != null ? n : id.toString(), e));
            }
        }
        out.sort((a, b) -> Long.compare(a.entry().time, b.entry().time));
        return out;
    }

    public boolean hasData(UUID id) {
        return this.cache.containsKey(id) || this.file(id).exists();
    }

    public List<BackupEntry> get(UUID id) {
        return this.cache.computeIfAbsent(id, this::load);
    }

    public BackupEntry find(UUID id, long entryId) {
        for (BackupEntry e : this.get(id)) {
            if (e.id != entryId) continue;
            return e;
        }
        return null;
    }

    public void add(UUID id, BackupEntry entry) {
        List<BackupEntry> list = this.get(id);
        list.add(0, entry);
        while (list.size() > 50) {
            list.remove(list.size() - 1);
        }
        this.save(id);
    }

    private List<BackupEntry> load(UUID id) {
        ArrayList<BackupEntry> list = new ArrayList<BackupEntry>();
        File f = this.file(id);
        if (!f.exists()) {
            return list;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration((File)f);
        ConfigurationSection deaths = cfg.getConfigurationSection("deaths");
        if (deaths == null) {
            return list;
        }
        for (String key : deaths.getKeys(false)) {
            ConfigurationSection s = deaths.getConfigurationSection(key);
            if (s == null) continue;
            try {
                LinkedHashMap<Integer, ItemStack> items = new LinkedHashMap<Integer, ItemStack>();
                ConfigurationSection is = s.getConfigurationSection("items");
                if (is != null) {
                    for (String slot : is.getKeys(false)) {
                        ItemStack it = is.getItemStack(slot);
                        if (it == null) continue;
                        items.put(Integer.parseInt(slot), it);
                    }
                }
                BackupEntry entry = new BackupEntry(Long.parseLong(key), s.getLong("time"), s.getString("world", "?"), s.getDouble("x"), s.getDouble("y"), s.getDouble("z"), s.getString("cause", "Nieznana"), s.getInt("xp"), items, s.getBoolean("granted"), s.getBoolean("claimed"));
                entry.grantedBy = s.getString("grantedBy", "");
                entry.pendingVerify = s.getBoolean("pendingVerify");
                entry.verifiedBy = s.getString("verifiedBy", "");
                entry.history.addAll(s.getStringList("history"));
                list.add(entry);
            }
            catch (NumberFormatException ex) {
                this.plugin.getLogger().warning("Pominieto uszkodzony wpis " + key + " w " + f.getName());
            }
        }
        list.sort((a, b) -> Long.compare(b.time, a.time));
        while (list.size() > 50) {
            list.remove(list.size() - 1);
        }
        return list;
    }

    public void save(UUID id) {
        List<BackupEntry> list = this.get(id);
        YamlConfiguration cfg = new YamlConfiguration();
        for (BackupEntry e : list) {
            String p = "deaths." + e.id + ".";
            cfg.set(p + "time", (Object)e.time);
            cfg.set(p + "world", (Object)e.world);
            cfg.set(p + "x", (Object)e.x);
            cfg.set(p + "y", (Object)e.y);
            cfg.set(p + "z", (Object)e.z);
            cfg.set(p + "cause", (Object)e.cause);
            cfg.set(p + "xp", (Object)e.xp);
            cfg.set(p + "granted", (Object)e.granted);
            cfg.set(p + "claimed", (Object)e.claimed);
            cfg.set(p + "grantedBy", (Object)e.grantedBy);
            cfg.set(p + "pendingVerify", (Object)e.pendingVerify);
            cfg.set(p + "verifiedBy", (Object)e.verifiedBy);
            cfg.set(p + "history", e.history);
            for (Map.Entry<Integer, ItemStack> it : e.items.entrySet()) {
                cfg.set(p + "items." + String.valueOf(it.getKey()), (Object)it.getValue());
            }
        }
        try {
            cfg.save(this.file(id));
        }
        catch (IOException ex) {
            this.plugin.getLogger().log(Level.SEVERE, "Nie udalo sie zapisac backupow gracza " + String.valueOf(id), ex);
        }
    }

    public boolean claim(Player p, BackupEntry e) {
        int n;
        if (!e.granted || e.claimed) {
            p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cTen backup nie jest juz dostepny do odbioru.");
            return false;
        }
        PlayerInventory inv = p.getInventory();
        Inventory sim = Bukkit.createInventory(null, (int)36);
        ItemStack[] storage = inv.getStorageContents();
        for (int i = 0; i < 36; ++i) {
            sim.setItem(i, storage[i] == null ? null : storage[i].clone());
        }
        LinkedHashMap<Integer, ItemStack> direct = new LinkedHashMap<Integer, ItemStack>();
        ArrayList<ItemStack> rest = new ArrayList<ItemStack>();
        for (Map.Entry<Integer, ItemStack> entry : e.items.entrySet()) {
            int n2 = entry.getKey();
            ItemStack item = entry.getValue().clone();
            if (n2 >= 36 && n2 <= 40) {
                if (inv.getItem(n2) == null) {
                    direct.put(n2, item);
                    continue;
                }
                rest.add(item);
                continue;
            }
            if (n2 >= 0 && n2 < 36 && sim.getItem(n2) == null) {
                sim.setItem(n2, item);
                continue;
            }
            rest.add(item);
        }
        HashMap<Integer, ItemStack> leftovers = sim.addItem(rest.toArray(new ItemStack[0]));
        if (!leftovers.isEmpty()) {
            p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cBrak miejsca w ekwipunku! Zrob miejsce i sprobuj ponownie.");
            return false;
        }
        inv.setStorageContents(sim.getContents());
        for (Map.Entry entry : direct.entrySet()) {
            inv.setItem(((Integer)entry.getKey()).intValue(), (ItemStack)entry.getValue());
        }
        if (e.xp > 0) {
            p.giveExp(e.xp);
        }
        e.claimed = true;
        e.log("CLAIMED", p.getName());
        this.save(p.getUniqueId());
        this.plugin.bars().refresh(p.getUniqueId());
        this.plugin.announceClaim(p.getName(), e.grantedBy, e);
        if (this.plugin.getConfig().getBoolean("remove-original-items", true) && (n = this.plugin.cleaner().removeDeathItems(e.id, p.getName(), p.getUniqueId())) > 0) {
            this.plugin.getLogger().info("Usunieto " + n + " oryginalnych przedmiotow ze smierci " + e.id + " gracza " + p.getName() + " (backup odebrany).");
        }
        p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7aOdebrano backup! \u00a77(" + e.itemCount() + " przedmiotow, " + XpUtil.levelFor(e.xp) + " lvl)");
        return true;
    }

    public record PendingRef(UUID owner, String ownerName, BackupEntry entry) {
    }
}

