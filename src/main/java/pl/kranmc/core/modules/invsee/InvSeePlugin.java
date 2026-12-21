package pl.kranmc.core.modules.invsee;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.ModuleBase;

public class InvSeePlugin
extends ModuleBase
implements Listener,
CommandExecutor {
    private static final int SIZE = 54;
    private static final int[] CRAFT_SLOTS = new int[]{45, 46, 47, 48};
    private final Map<UUID, Session> sessions = new HashMap<UUID, Session>();

    public void onEnable() {
        this.getCommand("invsee").setExecutor((CommandExecutor)this);
        this.getServer().getPluginManager().registerEvents((Listener)this, this.core());
        Bukkit.getScheduler().runTaskTimer(this.core(), () -> {
            for (Session s : new ArrayList<Session>(this.sessions.values())) {
                if (!s.target.isOnline()) {
                    s.viewer.closeInventory();
                    continue;
                }
                if (s.dirty || s.viewer.getItemOnCursor().getType() != Material.AIR) continue;
                this.fill(s);
            }
        }, 5L, 5L);
    }

    public void onDisable() {
        for (Session s : new ArrayList<Session>(this.sessions.values())) {
            this.write(s);
            s.viewer.closeInventory();
        }
        this.sessions.clear();
    }

    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Tylko dla graczy.");
            return true;
        }
        Player viewer = (Player)sender;
        if (!viewer.hasPermission("krancore.invsee.use")) {
            viewer.sendMessage((Component)Component.text((String)"Brak uprawnien.", (TextColor)NamedTextColor.RED));
            return true;
        }
        if (args.length != 1) {
            viewer.sendMessage((Component)Component.text((String)"Uzycie: /invsee <gracz>", (TextColor)NamedTextColor.RED));
            return true;
        }
        Player target = Bukkit.getPlayerExact((String)args[0]);
        if (target == null) {
            viewer.sendMessage((Component)Component.text((String)"Gracz nie jest online.", (TextColor)NamedTextColor.RED));
            return true;
        }
        Inventory gui = Bukkit.createInventory(null, (int)54, (Component)Component.text((String)("InvSee: " + target.getName())));
        Session s = new Session(viewer, target, gui);
        this.sessions.put(viewer.getUniqueId(), s);
        this.fill(s);
        viewer.openInventory(gui);
        return true;
    }

    private boolean isEditable(Session s, int slot) {
        if (slot >= 0 && slot <= 40) {
            return true;
        }
        for (int c : CRAFT_SLOTS) {
            if (c != slot) continue;
            return s.craftingAvailable;
        }
        return false;
    }

    private ItemStack filler() {
        ItemStack it = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta m = it.getItemMeta();
        m.displayName(Component.text((String)"Wype\u0142niacz", (TextColor)NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false));
        m.lore(List.of((TextComponent)Component.text((String)"To tylko wype\u0142niacz \u2013 nie mo\u017cna go edytowa\u0107.", (TextColor)NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        it.setItemMeta(m);
        return it;
    }

    private CraftingInventory craftingOf(Player target) {
        Inventory top = target.getOpenInventory().getTopInventory();
        if (top instanceof CraftingInventory) {
            CraftingInventory ci = (CraftingInventory)top;
            if (top.getType() == InventoryType.CRAFTING) {
                return ci;
            }
        }
        return null;
    }

    private void setIfDiff(Inventory inv, int slot, ItemStack item) {
        ItemStack cur = inv.getItem(slot);
        if (cur == null && item == null) {
            return;
        }
        if (cur != null && cur.equals((Object)item)) {
            return;
        }
        inv.setItem(slot, item);
    }

    private void fill(Session s) {
        int i;
        PlayerInventory inv = s.target.getInventory();
        Inventory gui = s.gui;
        for (i = 0; i < 27; ++i) {
            this.setIfDiff(gui, i, inv.getItem(i + 9));
        }
        for (i = 0; i < 9; ++i) {
            this.setIfDiff(gui, 27 + i, inv.getItem(i));
        }
        this.setIfDiff(gui, 36, inv.getHelmet());
        this.setIfDiff(gui, 37, inv.getChestplate());
        this.setIfDiff(gui, 38, inv.getLeggings());
        this.setIfDiff(gui, 39, inv.getBoots());
        this.setIfDiff(gui, 40, inv.getItemInOffHand());
        CraftingInventory ci = this.craftingOf(s.target);
        s.craftingAvailable = ci != null;
        for (int i2 = 0; i2 < 4; ++i2) {
            if (ci != null) {
                ItemStack[] matrix = ci.getMatrix();
                this.setIfDiff(gui, CRAFT_SLOTS[i2], i2 < matrix.length ? matrix[i2] : null);
                continue;
            }
            gui.setItem(CRAFT_SLOTS[i2], this.filler());
        }
        for (int slot = 0; slot < 54; ++slot) {
            if (this.isEditable(s, slot)) continue;
            boolean isCraft = false;
            for (int c : CRAFT_SLOTS) {
                if (c != slot) continue;
                isCraft = true;
            }
            if (isCraft) continue;
            this.setIfDiff(gui, slot, this.filler());
        }
    }

    private void write(Session s) {
        CraftingInventory ci;
        int i;
        if (!s.target.isOnline()) {
            return;
        }
        PlayerInventory inv = s.target.getInventory();
        Inventory gui = s.gui;
        for (i = 0; i < 27; ++i) {
            inv.setItem(i + 9, gui.getItem(i));
        }
        for (i = 0; i < 9; ++i) {
            inv.setItem(i, gui.getItem(27 + i));
        }
        inv.setHelmet(gui.getItem(36));
        inv.setChestplate(gui.getItem(37));
        inv.setLeggings(gui.getItem(38));
        inv.setBoots(gui.getItem(39));
        inv.setItemInOffHand(gui.getItem(40));
        if (s.craftingAvailable && (ci = this.craftingOf(s.target)) != null) {
            ItemStack[] matrix = new ItemStack[ci.getMatrix().length];
            for (int i2 = 0; i2 < matrix.length && i2 < 4; ++i2) {
                matrix[i2] = gui.getItem(CRAFT_SLOTS[i2]);
            }
            ci.setMatrix(matrix);
        }
        s.target.updateInventory();
        s.dirty = false;
    }

    private void scheduleWrite(Session s) {
        s.dirty = true;
        Bukkit.getScheduler().runTask(this.core(), () -> {
            if (this.sessions.get(s.viewer.getUniqueId()) == s) {
                this.write(s);
            }
        });
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        boolean inTop;
        HumanEntity humanEntity = e.getWhoClicked();
        if (!(humanEntity instanceof Player)) {
            return;
        }
        Player viewer = (Player)humanEntity;
        Session s = this.sessions.get(viewer.getUniqueId());
        if (s == null || e.getView().getTopInventory() != s.gui) {
            return;
        }
        if (!viewer.hasPermission("krancore.invsee.edit")) {
            e.setCancelled(true);
            return;
        }
        boolean bl = inTop = e.getClickedInventory() == s.gui;
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            e.setCancelled(true);
            return;
        }
        if (inTop && !this.isEditable(s, e.getRawSlot())) {
            e.setCancelled(true);
            return;
        }
        this.scheduleWrite(s);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        HumanEntity humanEntity = e.getWhoClicked();
        if (!(humanEntity instanceof Player)) {
            return;
        }
        Player viewer = (Player)humanEntity;
        Session s = this.sessions.get(viewer.getUniqueId());
        if (s == null || e.getView().getTopInventory() != s.gui) {
            return;
        }
        if (!viewer.hasPermission("krancore.invsee.edit")) {
            e.setCancelled(true);
            return;
        }
        Iterator iterator = e.getRawSlots().iterator();
        while (iterator.hasNext()) {
            int raw = (Integer)iterator.next();
            if (raw >= 54 || this.isEditable(s, raw)) continue;
            e.setCancelled(true);
            return;
        }
        this.scheduleWrite(s);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        HumanEntity humanEntity = e.getPlayer();
        if (!(humanEntity instanceof Player)) {
            return;
        }
        Player viewer = (Player)humanEntity;
        Session s = this.sessions.get(viewer.getUniqueId());
        if (s == null || e.getInventory() != s.gui) {
            return;
        }
        if (viewer.hasPermission("krancore.invsee.edit")) {
            this.write(s);
        }
        this.sessions.remove(viewer.getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        this.sessions.remove(p.getUniqueId());
        for (Session s : new ArrayList<Session>(this.sessions.values())) {
            if (!s.target.getUniqueId().equals(p.getUniqueId())) continue;
            s.viewer.closeInventory();
        }
    }

    private static class Session {
        final Player viewer;
        final Player target;
        final Inventory gui;
        boolean dirty;
        boolean craftingAvailable;

        Session(Player viewer, Player target, Inventory gui) {
            this.viewer = viewer;
            this.target = target;
            this.gui = gui;
        }
    }
}

