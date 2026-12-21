package pl.kranmc.core.modules.deathbackup;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.modules.deathbackup.DeathBackupPlugin;

public class ItemCleaner {
    private static final long EXPIRE_MS = 2592000000L;
    private final DeathBackupPlugin plugin;
    private final NamespacedKey key;
    private final File file;
    private final Map<Long, Pending> pending = new HashMap<Long, Pending>();

    public ItemCleaner(DeathBackupPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin.core(), "death");
        this.file = new File(plugin.getDataFolder(), "pending.yml");
        this.loadPending();
    }

    public ItemStack mark(ItemStack item, long deathId) {
        ItemStack copy = item.clone();
        ItemMeta meta = copy.getItemMeta();
        if (meta == null) {
            return copy;
        }
        meta.getPersistentDataContainer().set(this.key, PersistentDataType.LONG, (Object)deathId);
        copy.setItemMeta(meta);
        return copy;
    }

    public ItemStack strip(ItemStack item) {
        if (item == null) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.getPersistentDataContainer().has(this.key, PersistentDataType.LONG)) {
            return item;
        }
        meta.getPersistentDataContainer().remove(this.key);
        item.setItemMeta(meta);
        return item;
    }

    private Long markOf(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        return (Long)meta.getPersistentDataContainer().get(this.key, PersistentDataType.LONG);
    }

    private int cleanInventory(Inventory inv, Set<Long> ids, Map<Long, Integer> perDeath) {
        if (inv == null) {
            return 0;
        }
        int removed = 0;
        ItemStack[] contents = inv.getContents();
        for (int i = 0; i < contents.length; ++i) {
            Long m = this.markOf(contents[i]);
            if (m == null || !ids.contains(m)) continue;
            int amount = contents[i].getAmount();
            removed += amount;
            perDeath.merge(m, amount, Integer::sum);
            inv.setItem(i, null);
        }
        return removed;
    }

    private int cleanInventory(Inventory inv, Set<Long> ids) {
        return this.cleanInventory(inv, ids, new HashMap<Long, Integer>());
    }

    public int cleanPlayer(Player p, Set<Long> ids, boolean notify) {
        HashMap<Long, Integer> perDeath = new HashMap<Long, Integer>();
        int removed = this.cleanInventory((Inventory)p.getInventory(), ids, perDeath) + this.cleanInventory(p.getEnderChest(), ids, perDeath);
        ItemStack cursor = p.getItemOnCursor();
        Long m = this.markOf(cursor);
        if (m != null && ids.contains(m)) {
            removed += cursor.getAmount();
            perDeath.merge(m, cursor.getAmount(), Integer::sum);
            p.setItemOnCursor(null);
        }
        if (notify) {
            for (Map.Entry en : perDeath.entrySet()) {
                Pending pd = this.pending.get(en.getKey());
                this.notifyPlayer(p, (Integer)en.getValue(), pd == null ? "" : pd.owner());
            }
        }
        return removed;
    }

    public int cleanPlayer(Player p, Set<Long> ids) {
        return this.cleanPlayer(p, ids, true);
    }

    private void notifyPlayer(Player p, int amount, String owner) {
        String who = owner == null || owner.isBlank() ? "inny gracz" : "gracz \u00a7a" + owner + "\u00a77";
        p.sendMessage(" ");
        p.sendMessage("\u00a78\u00a7m                                                ");
        p.sendMessage("\u00a7c\u00a7l  BACKUP \u00a78\u00bb \u00a7fUsunieto \u00a7e" + amount + " \u00a7f" + ItemCleaner.plural(amount) + " z Twojego ekwipunku");
        p.sendMessage("\u00a77  Powod: " + who + " odebral backup swojej smierci,");
        p.sendMessage("\u00a77  a te przedmioty pochodzily wlasnie z niej.");
        p.sendMessage("\u00a78\u00a7m                                                ");
        p.sendMessage(" ");
    }

    private static String plural(int n) {
        if (n == 1) {
            return "przedmiot";
        }
        int last = n % 10;
        int last2 = n % 100;
        if (last >= 2 && last <= 4 && (last2 < 12 || last2 > 14)) {
            return "przedmioty";
        }
        return "przedmiotow";
    }

    public int cleanChunk(Chunk chunk, Set<Long> ids) {
        int removed = 0;
        for (BlockState state : chunk.getTileEntities()) {
            if (!(state instanceof Container)) continue;
            Container c = (Container)state;
            removed += this.cleanInventory(c.getInventory(), ids);
        }
        return removed;
    }

    public int cleanEntities(Collection<Entity> entities, Set<Long> ids) {
        int removed = 0;
        for (Entity en : entities) {
            if (!en.isValid() || en instanceof Player) continue;
            if (en instanceof Item) {
                Item it = (Item)en;
                Long m = this.markOf(it.getItemStack());
                if (m == null || !ids.contains(m)) continue;
                removed += it.getItemStack().getAmount();
                it.remove();
                continue;
            }
            if (!(en instanceof InventoryHolder)) continue;
            InventoryHolder holder = (InventoryHolder)en;
            removed += this.cleanInventory(holder.getInventory(), ids);
        }
        return removed;
    }

    public int removeDeathItems(long deathId, String owner, UUID claimant) {
        this.pending.put(deathId, new Pending(System.currentTimeMillis(), owner));
        this.savePending();
        Set<Long> ids = Set.of(Long.valueOf(deathId));
        int removed = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            removed += this.cleanPlayer(p, ids, !p.getUniqueId().equals(claimant));
        }
        for (World w : Bukkit.getWorlds()) {
            for (Chunk ch : w.getLoadedChunks()) {
                removed += this.cleanChunk(ch, ids);
                removed += this.cleanEntities(Arrays.asList(ch.getEntities()), ids);
            }
        }
        return removed;
    }

    public boolean hasPending() {
        return !this.pending.isEmpty();
    }

    public Set<Long> pendingIds() {
        long now = System.currentTimeMillis();
        if (this.pending.values().removeIf(pd -> now - pd.time() > 2592000000L)) {
            this.savePending();
        }
        return new HashSet<Long>(this.pending.keySet());
    }

    private void loadPending() {
        if (!this.file.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration((File)this.file);
        ConfigurationSection s = cfg.getConfigurationSection("pending");
        if (s == null) {
            return;
        }
        for (String k : s.getKeys(false)) {
            try {
                long id = Long.parseLong(k);
                if (s.isConfigurationSection(k)) {
                    this.pending.put(id, new Pending(s.getLong(k + ".time"), s.getString(k + ".owner", "")));
                    continue;
                }
                this.pending.put(id, new Pending(s.getLong(k), ""));
            }
            catch (NumberFormatException numberFormatException) {}
        }
    }

    private void savePending() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (Map.Entry<Long, Pending> e : this.pending.entrySet()) {
            cfg.set("pending." + String.valueOf(e.getKey()) + ".time", (Object)e.getValue().time());
            cfg.set("pending." + String.valueOf(e.getKey()) + ".owner", (Object)e.getValue().owner());
        }
        try {
            cfg.save(this.file);
        }
        catch (IOException ex) {
            this.plugin.getLogger().warning("Nie udalo sie zapisac pending.yml: " + ex.getMessage());
        }
    }

    private record Pending(long time, String owner) {
    }
}

