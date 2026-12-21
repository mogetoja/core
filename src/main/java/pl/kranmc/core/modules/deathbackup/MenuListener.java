package pl.kranmc.core.modules.deathbackup;

import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.modules.deathbackup.BackupEntry;
import pl.kranmc.core.modules.deathbackup.DeathBackupPlugin;
import pl.kranmc.core.modules.deathbackup.Menus;

public class MenuListener
implements Listener {
    private final DeathBackupPlugin plugin;

    public MenuListener(DeathBackupPlugin plugin) {
        this.plugin = plugin;
    }

    private static boolean isOurs(InventoryHolder h) {
        return h instanceof Menus.ListHolder || h instanceof Menus.PreviewHolder;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (MenuListener.isOurs(e.getView().getTopInventory().getHolder())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        InventoryHolder holder = top.getHolder();
        if (!MenuListener.isOurs(holder)) {
            return;
        }
        e.setCancelled(true);
        HumanEntity humanEntity = e.getWhoClicked();
        if (!(humanEntity instanceof Player)) {
            return;
        }
        Player p = (Player)humanEntity;
        if (e.getClickedInventory() != top) {
            return;
        }
        if (holder instanceof Menus.ListHolder) {
            Menus.ListHolder lh = (Menus.ListHolder)holder;
            if (!this.allowed(p, lh.mode, lh.target)) {
                return;
            }
            if (lh.mode == Menus.Mode.HISTORY) {
                return;
            }
            if (lh.mode == Menus.Mode.VERIFY) {
                this.handleVerifyList(p, lh, e.getSlot(), e.getClick());
            } else {
                this.handleList(p, lh, e.getSlot(), e.getClick());
            }
        } else if (holder instanceof Menus.PreviewHolder) {
            Menus.PreviewHolder ph = (Menus.PreviewHolder)holder;
            if (!this.allowed(p, ph.mode, ph.target)) {
                return;
            }
            this.handlePreview(p, ph, e.getSlot());
        }
    }

    private boolean allowed(Player p, Menus.Mode mode, UUID target) {
        boolean ok = switch (mode) {
            case ADMIN -> p.hasPermission("krancore.backup.nadaj");
            case VERIFY -> p.hasPermission("krancore.backup.verify");
            case CLAIM -> p.getUniqueId().equals(target) && p.hasPermission("krancore.backup.odbierz");
            case HISTORY -> p.hasPermission("krancore.backup.history");
        };
        if (!ok) {
            Bukkit.getScheduler().runTask(this.plugin.core(), () -> ((Player)p).closeInventory());
        }
        return ok;
    }

    private boolean has(Player p, String perm) {
        if (p.hasPermission(perm)) {
            return true;
        }
        p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cBrak uprawnien do tej akcji.");
        return false;
    }

    private void handleList(Player p, Menus.ListHolder h, int slot, ClickType click) {
        if (slot < 0 || slot >= 50) {
            return;
        }
        long id = h.ids[slot];
        if (id == 0L) {
            return;
        }
        BackupEntry entry = this.plugin.manager().find(h.target, id);
        if (entry == null) {
            this.reopenList(p, h);
            return;
        }
        if (click == ClickType.RIGHT || click == ClickType.SHIFT_RIGHT) {
            String perm;
            String string = perm = h.mode == Menus.Mode.ADMIN ? "krancore.backup.nadaj" : "krancore.backup.odbierz";
            if (!this.has(p, perm)) {
                return;
            }
            Bukkit.getScheduler().runTask(this.plugin.core(), () -> Menus.openPreview(this.plugin, p, h.target, h.targetName, h.mode, entry));
            return;
        }
        if (h.mode == Menus.Mode.ADMIN) {
            if (click == ClickType.SHIFT_LEFT) {
                if (!this.has(p, "krancore.backup.nadaj")) {
                    return;
                }
                this.revoke(p, h.target, h.targetName, entry);
            } else if (click == ClickType.LEFT) {
                if (!this.has(p, "krancore.backup.nadaj")) {
                    return;
                }
                this.grantOrRequest(p, h.target, h.targetName, entry);
            } else {
                return;
            }
            this.reopenList(p, h);
        } else if (click == ClickType.LEFT || click == ClickType.SHIFT_LEFT) {
            this.plugin.manager().claim(p, entry);
            this.reopenList(p, h);
        }
    }

    private void reopenList(Player p, Menus.ListHolder h) {
        Bukkit.getScheduler().runTask(this.plugin.core(), () -> Menus.openList(this.plugin, p, h.target, h.targetName, h.mode));
    }

    private void grantOrRequest(Player admin, UUID target, String name, BackupEntry entry) {
        if (admin.hasPermission("krancore.backup.verify.bypass")) {
            this.plugin.grantNow(target, name, entry, admin.getName(), "");
        } else if (entry.pendingVerify) {
            admin.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7eTen backup juz czeka na weryfikacje.");
        } else {
            this.plugin.requestVerification(target, name, entry, admin.getName());
            admin.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7aBackup wyslany do weryfikacji. \u00a77Gracz \u00a7f" + name + " \u00a77odbierze go dopiero po potwierdzeniu przez administracje.");
        }
    }

    private void revoke(Player admin, UUID target, String name, BackupEntry entry) {
        entry.granted = false;
        entry.claimed = false;
        entry.pendingVerify = false;
        entry.grantedBy = "";
        entry.verifiedBy = "";
        entry.log("REVOKED", admin.getName());
        this.plugin.manager().save(target);
        admin.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7eCofnieto nadanie backupu dla \u00a7f" + name + "\u00a7e.");
        this.plugin.bars().refresh(target);
    }

    private void handleVerifyList(Player p, Menus.ListHolder h, int slot, ClickType click) {
        if (slot < 0 || slot >= 27) {
            return;
        }
        long id = h.ids[slot];
        UUID owner = h.owners[slot];
        if (id == 0L || owner == null) {
            return;
        }
        String ownerName = h.ownerNames[slot];
        BackupEntry entry = this.plugin.manager().find(owner, id);
        if (entry == null || !entry.pendingVerify) {
            p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7eTen backup zostal juz obsluzony.");
            this.reopenVerify(p);
            return;
        }
        if (click == ClickType.SHIFT_LEFT) {
            if (!this.has(p, "krancore.backup.verify")) {
                return;
            }
            Bukkit.getScheduler().runTask(this.plugin.core(), () -> Menus.openPreview(this.plugin, p, owner, ownerName, Menus.Mode.VERIFY, entry));
        } else if (click == ClickType.LEFT) {
            if (!this.has(p, "krancore.backup.verify")) {
                return;
            }
            this.approve(p, owner, ownerName, entry);
            this.reopenVerify(p);
        } else if (click == ClickType.RIGHT || click == ClickType.SHIFT_RIGHT) {
            if (!this.has(p, "krancore.backup.verify")) {
                return;
            }
            this.reject(p, owner, ownerName, entry);
            this.reopenVerify(p);
        }
    }

    private void reopenVerify(Player p) {
        Bukkit.getScheduler().runTask(this.plugin.core(), () -> Menus.openVerify(this.plugin, p));
    }

    private void approve(Player p, UUID owner, String ownerName, BackupEntry entry) {
        if (!entry.pendingVerify) {
            p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7eTen backup zostal juz obsluzony.");
            return;
        }
        if (entry.grantedBy.equalsIgnoreCase(p.getName()) && !p.hasPermission("krancore.backup.verify.bypass")) {
            p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cNie mozesz potwierdzic backupu, ktory sam wystawiles.");
            return;
        }
        this.plugin.grantNow(owner, ownerName, entry, entry.grantedBy, p.getName());
        p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7aPotwierdzono backup gracza \u00a7f" + ownerName + "\u00a7a.");
    }

    private void reject(Player p, UUID owner, String ownerName, BackupEntry entry) {
        if (!entry.pendingVerify) {
            p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7eTen backup zostal juz obsluzony.");
            return;
        }
        this.plugin.rejectRequest(owner, ownerName, entry, p.getName());
        p.sendMessage("\u00a78[\u00a7cBackup\u00a78] \u00a7r\u00a7cOdrzucono backup gracza \u00a7f" + ownerName + "\u00a7c.");
    }

    private void handlePreview(Player p, Menus.PreviewHolder h, int slot) {
        boolean rejectBtn;
        if (slot == 45) {
            Bukkit.getScheduler().runTask(this.plugin.core(), () -> {
                if (h.mode == Menus.Mode.VERIFY) {
                    Menus.openVerify(this.plugin, p);
                } else {
                    Menus.openList(this.plugin, p, h.target, h.targetName, h.mode);
                }
            });
            return;
        }
        boolean confirm = slot == 53;
        boolean bl = rejectBtn = slot == 52 && h.mode == Menus.Mode.VERIFY;
        if (!confirm && !rejectBtn) {
            return;
        }
        BackupEntry entry = this.plugin.manager().find(h.target, h.entryId);
        if (entry == null) {
            return;
        }
        switch (h.mode) {
            case VERIFY: {
                if (!this.has(p, confirm ? "krancore.backup.verify" : "krancore.backup.verify")) {
                    return;
                }
                if (confirm) {
                    this.approve(p, h.target, h.targetName, entry);
                } else {
                    this.reject(p, h.target, h.targetName, entry);
                }
                this.reopenVerify(p);
                return;
            }
            case ADMIN: {
                if (!this.has(p, "krancore.backup.nadaj")) {
                    return;
                }
                this.grantOrRequest(p, h.target, h.targetName, entry);
                break;
            }
            case CLAIM: {
                this.plugin.manager().claim(p, entry);
            }
        }
        Bukkit.getScheduler().runTask(this.plugin.core(), () -> Menus.openList(this.plugin, p, h.target, h.targetName, h.mode));
    }
}

