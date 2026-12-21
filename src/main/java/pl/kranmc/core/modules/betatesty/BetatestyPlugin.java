package pl.kranmc.core.modules.betatesty;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.ModuleBase;

public class BetatestyPlugin
extends ModuleBase
implements Listener {
    private static final int ITEM_SLOTS = 45;
    private static final int COLLECT_ALL_SLOT = 49;
    private static final long COOLDOWN_MS = 60000L;
    private static final String TITLE = ChatColor.BLUE.toString() + String.valueOf(ChatColor.BOLD) + "Betatesty";
    private static final String EDIT_TITLE = ChatColor.BLUE.toString() + String.valueOf(ChatColor.BOLD) + "Betatesty " + String.valueOf(ChatColor.GRAY) + "(edytor)";
    private final ItemStack[] items = new ItemStack[45];
    private final Map<UUID, long[]> cooldowns = new HashMap<UUID, long[]>();
    private File dataFile;

    public void onEnable() {
        this.dataFile = new File(this.getDataFolder(), "items.yml");
        this.loadItems();
        Bukkit.getPluginManager().registerEvents((Listener)this, this.core());
        Bukkit.getScheduler().runTaskTimer(this.core(), () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                Inventory top = p.getOpenInventory().getTopInventory();
                if (!(top.getHolder() instanceof ViewHolder)) continue;
                this.render(top, p);
            }
        }, 20L, 20L);
    }

    public void onDisable() {
        this.saveItems();
    }

    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Tylko dla graczy.");
            return true;
        }
        Player p = (Player)sender;
        if (cmd.getName().equalsIgnoreCase("betatesty")) {
            Inventory inv = Bukkit.createInventory((InventoryHolder)new ViewHolder(), (int)54, (String)TITLE);
            this.render(inv, p);
            p.openInventory(inv);
            return true;
        }
        if (cmd.getName().equalsIgnoreCase("abetatesty")) {
            if (!p.hasPermission("krancore.betatesty.admin")) {
                p.sendMessage(String.valueOf(ChatColor.RED) + "Brak uprawnie\u0144.");
                return true;
            }
            Inventory inv = Bukkit.createInventory((InventoryHolder)new EditHolder(), (int)45, (String)EDIT_TITLE);
            for (int i = 0; i < 45; ++i) {
                if (this.items[i] == null) continue;
                inv.setItem(i, this.items[i].clone());
            }
            p.openInventory(inv);
            p.sendMessage(String.valueOf(ChatColor.GRAY) + "Wk\u0142adaj itemy do menu. Zamkni\u0119cie okna zapisuje zmiany.");
            return true;
        }
        return false;
    }

    private long[] cd(Player p) {
        return this.cooldowns.computeIfAbsent(p.getUniqueId(), k -> new long[45]);
    }

    private void render(Inventory inv, Player p) {
        ArrayList<String> lore;
        long now = System.currentTimeMillis();
        long[] c = this.cd(p);
        for (int i = 0; i < 45; ++i) {
            ItemStack it = this.items[i];
            if (it == null || it.getType() == Material.AIR) {
                inv.setItem(i, null);
                continue;
            }
            if (c[i] <= now) {
                ItemStack shown = it.clone();
                ItemMeta m = shown.getItemMeta();
                if (m != null) {
                    lore = m.hasLore() ? new ArrayList<String>(m.getLore()) : new ArrayList<String>();
                    lore.add("");
                    lore.add(String.valueOf(ChatColor.GREEN) + "Kliknij, aby odebra\u0107");
                    m.setLore(lore);
                    shown.setItemMeta(m);
                }
                inv.setItem(i, shown);
                continue;
            }
            long sec = (c[i] - now + 999L) / 1000L;
            ItemStack wait = new ItemStack(Material.RED_STAINED_GLASS_PANE);
            ItemMeta m = wait.getItemMeta();
            if (m != null) {
                m.setDisplayName(String.valueOf(ChatColor.RED) + "Odnawia si\u0119 za " + sec + "s");
                wait.setItemMeta(m);
            }
            inv.setItem(i, wait);
        }
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fm = filler.getItemMeta();
        if (fm != null) {
            fm.setDisplayName(" ");
            filler.setItemMeta(fm);
        }
        for (int i = 45; i < 54; ++i) {
            inv.setItem(i, filler);
        }
        ItemStack all = new ItemStack(Material.EMERALD);
        ItemMeta am = all.getItemMeta();
        if (am != null) {
            am.setDisplayName(ChatColor.GREEN.toString() + String.valueOf(ChatColor.BOLD) + "Odbierz wszystko");
            lore = new ArrayList<String>();
            lore.add(String.valueOf(ChatColor.GRAY) + "Odbiera wszystkie dost\u0119pne itemy.");
            lore.add(String.valueOf(ChatColor.GRAY) + "Itemy odnawiaj\u0105 si\u0119 co minut\u0119.");
            am.setLore(lore);
            all.setItemMeta(am);
        }
        inv.setItem(49, all);
    }

    private boolean claim(Player p, int slot) {
        ItemStack it = this.items[slot];
        if (it == null || it.getType() == Material.AIR) {
            return false;
        }
        long now = System.currentTimeMillis();
        long[] c = this.cd(p);
        if (c[slot] > now) {
            return false;
        }
        HashMap<Integer, ItemStack> left = p.getInventory().addItem(new ItemStack[]{it.clone()});
        for (ItemStack rest : left.values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), rest);
        }
        c[slot] = now + 60000L;
        return true;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof ViewHolder)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player)) {
            return;
        }
        Player p = (Player)e.getWhoClicked();
        if (e.getClickedInventory() == null || e.getClickedInventory() != top) {
            return;
        }
        int slot = e.getSlot();
        if (slot < 45) {
            if (this.claim(p, slot)) {
                p.sendMessage(String.valueOf(ChatColor.GREEN) + "Odebrano item!");
            } else if (this.items[slot] != null) {
                p.sendMessage(String.valueOf(ChatColor.RED) + "Ten item jeszcze si\u0119 odnawia.");
            }
            this.render(top, p);
        } else if (slot == 49) {
            int got = 0;
            for (int i = 0; i < 45; ++i) {
                if (!this.claim(p, i)) continue;
                ++got;
            }
            if (got > 0) {
                p.sendMessage(String.valueOf(ChatColor.GREEN) + "Odebrano itemy: " + got);
            } else {
                p.sendMessage(String.valueOf(ChatColor.RED) + "Brak dost\u0119pnych item\u00f3w \u2014 poczekaj na odnowienie.");
            }
            this.render(top, p);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof ViewHolder) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        Inventory inv = e.getInventory();
        if (!(inv.getHolder() instanceof EditHolder)) {
            return;
        }
        for (int i = 0; i < 45; ++i) {
            ItemStack it = inv.getItem(i);
            this.items[i] = it == null || it.getType() == Material.AIR ? null : it.clone();
        }
        this.cooldowns.clear();
        this.saveItems();
        e.getPlayer().sendMessage(String.valueOf(ChatColor.GREEN) + "Zapisano itemy do /betatesty.");
    }

    private void loadItems() {
        if (!this.dataFile.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration((File)this.dataFile);
        for (int i = 0; i < 45; ++i) {
            this.items[i] = cfg.getItemStack("items." + i);
        }
    }

    private void saveItems() {
        this.getDataFolder().mkdirs();
        YamlConfiguration cfg = new YamlConfiguration();
        for (int i = 0; i < 45; ++i) {
            if (this.items[i] == null) continue;
            cfg.set("items." + i, (Object)this.items[i]);
        }
        try {
            cfg.save(this.dataFile);
        }
        catch (IOException ex) {
            this.getLogger().severe("Nie uda\u0142o si\u0119 zapisa\u0107 items.yml: " + ex.getMessage());
        }
    }

    private static class ViewHolder
    implements InventoryHolder {
        private ViewHolder() {
        }

        public Inventory getInventory() {
            return null;
        }
    }

    private static class EditHolder
    implements InventoryHolder {
        private EditHolder() {
        }

        public Inventory getInventory() {
            return null;
        }
    }
}

