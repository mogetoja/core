package pl.kranmc.core.modules.deathbackup;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import pl.kranmc.core.modules.deathbackup.BackupEntry;
import pl.kranmc.core.modules.deathbackup.BackupManager;
import pl.kranmc.core.modules.deathbackup.DeathBackupPlugin;
import pl.kranmc.core.modules.deathbackup.XpUtil;

public final class Menus {
    public static final int SLOT_BACK = 45;
    public static final int SLOT_ACTION = 53;
    public static final int SLOT_REJECT = 52;

    private Menus() {
    }

    public static void openList(DeathBackupPlugin plugin, Player viewer, UUID target, String targetName, Mode mode) {
        Inventory inv;
        ArrayList<BackupEntry> shown = new ArrayList<BackupEntry>();
        for (BackupEntry e : plugin.manager().get(target)) {
            if (mode != Mode.ADMIN && (!e.granted || e.claimed)) continue;
            shown.add(e);
        }
        String title = mode == Mode.ADMIN ? "\u00a78Backupy: \u00a7c" + targetName + " \u00a78(" + shown.size() + "/50)" : "\u00a78Twoje backupy do odbioru";
        ListHolder holder = new ListHolder(target, targetName, mode);
        holder.inv = inv = Bukkit.createInventory((InventoryHolder)holder, (int)54, (String)title);
        for (int i = 0; i < shown.size() && i < 50; ++i) {
            BackupEntry e = (BackupEntry)shown.get(i);
            holder.ids[i] = e.id;
            inv.setItem(i, Menus.icon(e, mode, viewer));
        }
        if (shown.isEmpty()) {
            inv.setItem(22, Menus.named(Material.BARRIER, "\u00a7cBrak backupow", mode == Mode.ADMIN ? "\u00a77Ten gracz nie ma zapisanych smierci." : "\u00a77Administrator nie nadal Ci jeszcze zadnego backupu."));
        }
        ItemStack filler = Menus.named(Material.BLACK_STAINED_GLASS_PANE, " ", new String[0]);
        for (int s = 50; s <= 52; ++s) {
            inv.setItem(s, filler);
        }
        inv.setItem(53, Menus.named(Material.BOOK, "\u00a7eInformacje", "\u00a77Zapisujemy ostatnie \u00a7f50 \u00a77smierci.", "\u00a77Najnowsza smierc jest na poczatku.", " ", mode == Mode.ADMIN ? "\u00a7aZielone \u00a77= nadane graczowi" : "\u00a7aKliknij \u00a77aby odebrac backup", mode == Mode.ADMIN ? "\u00a78Szare \u00a77= juz odebrane" : "\u00a77Najpierw zrob miejsce w ekwipunku", mode == Mode.ADMIN ? "\u00a7eZolte \u00a77= czeka na weryfikacje" : " "));
        viewer.openInventory(inv);
    }

    private static ItemStack icon(BackupEntry e, Mode mode, Player viewer) {
        Object status;
        Material mat;
        if (e.claimed) {
            mat = Material.GRAY_SHULKER_BOX;
            status = "\u00a78Odebrany przez gracza";
        } else if (e.pendingVerify) {
            mat = Material.YELLOW_SHULKER_BOX;
            status = "\u00a7eCzeka na weryfikacje" + (String)(e.grantedBy.isBlank() ? "" : " \u00a77(wystawil: \u00a7f" + e.grantedBy + "\u00a77)");
        } else if (e.granted) {
            mat = Material.LIME_SHULKER_BOX;
            status = "\u00a7aNadany - czeka na odbior";
        } else {
            mat = Material.CHEST;
            status = "\u00a77Nie nadany";
        }
        if (mode == Mode.CLAIM) {
            mat = Material.LIME_SHULKER_BOX;
        }
        ArrayList<String> lore = new ArrayList<String>();
        lore.add("\u00a77Przyczyna: \u00a7f" + e.cause);
        lore.add("\u00a77Miejsce: \u00a7f" + e.world + " " + (int)e.x + ", " + (int)e.y + ", " + (int)e.z);
        lore.add("\u00a77Przedmioty: \u00a7f" + e.stackCount() + " slotow \u00a78(" + e.itemCount() + " szt.)");
        lore.add("\u00a77XP: \u00a7f" + XpUtil.levelFor(e.xp) + " lvl \u00a78(" + e.xp + " pkt)");
        if (mode == Mode.ADMIN) {
            lore.add("\u00a77Status: " + (String)status);
        }
        lore.add(" ");
        if (mode == Mode.ADMIN) {
            boolean bypass = viewer.hasPermission("krancore.backup.verify.bypass");
            if (viewer.hasPermission("krancore.backup.nadaj")) {
                lore.add(bypass ? "\u00a7eLPM \u00a77- nadaj graczowi" : "\u00a7eLPM \u00a77- wyslij do weryfikacji");
            }
            if (viewer.hasPermission("krancore.backup.nadaj")) {
                lore.add("\u00a7eShift+LPM \u00a77- cofnij nadanie");
            }
            if (viewer.hasPermission("krancore.backup.nadaj")) {
                lore.add("\u00a7ePPM \u00a77- podglad zawartosci");
            }
        } else {
            lore.add("\u00a7eLPM \u00a77- odbierz");
            if (viewer.hasPermission("krancore.backup.odbierz")) {
                lore.add("\u00a7ePPM \u00a77- podglad zawartosci");
            }
        }
        return Menus.named(mat, "\u00a76" + Menus.formatDate(e.time), lore.toArray(new String[0]));
    }

    public static void openHistory(DeathBackupPlugin plugin, Player viewer, UUID target, String targetName) {
        Inventory inv;
        List<BackupEntry> all = plugin.manager().get(target);
        ListHolder holder = new ListHolder(target, targetName, Mode.HISTORY);
        holder.inv = inv = Bukkit.createInventory((InventoryHolder)holder, (int)54, (String)("\u00a78Historia: \u00a7c" + targetName + " \u00a78(" + all.size() + "/50)"));
        for (int i = 0; i < all.size() && i < 50; ++i) {
            inv.setItem(i, Menus.historyIcon(all.get(i)));
        }
        if (all.isEmpty()) {
            inv.setItem(22, Menus.named(Material.BARRIER, "\u00a7cBrak historii", "\u00a77Ten gracz nie ma zapisanych smierci."));
        }
        ItemStack filler = Menus.named(Material.BLACK_STAINED_GLASS_PANE, " ", new String[0]);
        for (int s = 50; s <= 52; ++s) {
            inv.setItem(s, filler);
        }
        inv.setItem(53, Menus.named(Material.BOOK, "\u00a7eHistoria backupow", "\u00a77Ostatnie \u00a7f50 \u00a77smierci gracza.", "\u00a77Najnowsza jest na poczatku.", " ", "\u00a77Przy kazdym backupie widac, kto go", "\u00a77wyslal do weryfikacji, zweryfikowal,", "\u00a77nadal i czy gracz go odebral."));
        viewer.openInventory(inv);
    }

    private static ItemStack historyIcon(BackupEntry e) {
        String status;
        Material mat;
        if (e.claimed) {
            mat = Material.GRAY_SHULKER_BOX;
            status = "\u00a78Odebrany przez gracza";
        } else if (e.pendingVerify) {
            mat = Material.YELLOW_SHULKER_BOX;
            status = "\u00a7eCzeka na weryfikacje";
        } else if (e.granted) {
            mat = Material.LIME_SHULKER_BOX;
            status = "\u00a7aNadany - czeka na odbior";
        } else {
            mat = Material.CHEST;
            status = "\u00a77Nie nadany";
        }
        ArrayList<String> lore = new ArrayList<String>();
        lore.add("\u00a77Status: " + status);
        lore.add("\u00a77Przyczyna: \u00a7f" + e.cause);
        lore.add("\u00a77Przedmioty: \u00a7f" + e.stackCount() + " slotow \u00a78(" + e.itemCount() + " szt.)");
        lore.add("\u00a77XP: \u00a7f" + XpUtil.levelFor(e.xp) + " lvl \u00a78(" + e.xp + " pkt)");
        lore.add(" ");
        boolean any = false;
        any |= Menus.who(lore, "Wyslal do weryfikacji", e.last("SENT"));
        any |= Menus.who(lore, "Zweryfikowal", e.last("VERIFIED"));
        any |= Menus.who(lore, "Odrzucil", e.last("REJECTED"));
        any |= Menus.who(lore, "Nadal", e.last("GRANTED"));
        any |= Menus.who(lore, "Cofnal nadanie", e.last("REVOKED"));
        if (!(any |= Menus.who(lore, "Odebral", e.last("CLAIMED")))) {
            lore.add("\u00a78Brak akcji - backup nie byl nadawany.");
        }
        return Menus.named(mat, "\u00a76" + Menus.formatDate(e.time), lore.toArray(new String[0]));
    }

    private static boolean who(List<String> lore, String label, String[] ev) {
        String when;
        if (ev == null) {
            return false;
        }
        String nick = ev[0].isBlank() ? "?" : ev[0];
        try {
            when = Menus.formatDate(Long.parseLong(ev[1]));
        }
        catch (NumberFormatException ex) {
            when = "?";
        }
        lore.add("\u00a77" + label + ": \u00a7f" + nick + " \u00a78(" + when + ")");
        return true;
    }

    public static void openVerify(DeathBackupPlugin plugin, Player viewer) {
        Inventory inv;
        List<BackupManager.PendingRef> list = plugin.manager().allPending();
        ListHolder holder = new ListHolder(null, "", Mode.VERIFY);
        holder.inv = inv = Bukkit.createInventory((InventoryHolder)holder, (int)27, (String)("\u00a78Do weryfikacji \u00a77(" + list.size() + ")"));
        for (int i = 0; i < list.size() && i < 27; ++i) {
            BackupManager.PendingRef r = list.get(i);
            BackupEntry e = r.entry();
            holder.ids[i] = e.id;
            holder.owners[i] = r.owner();
            holder.ownerNames[i] = r.ownerName();
            ArrayList<String> lore = new ArrayList<String>();
            lore.add("\u00a77Gracz: \u00a7f" + r.ownerName());
            lore.add("\u00a77Wystawil: \u00a7f" + (e.grantedBy.isBlank() ? "?" : e.grantedBy));
            lore.add("\u00a77Przyczyna: \u00a7f" + e.cause);
            lore.add("\u00a77Miejsce: \u00a7f" + e.world + " " + (int)e.x + ", " + (int)e.y + ", " + (int)e.z);
            lore.add("\u00a77Przedmioty: \u00a7f" + e.stackCount() + " slotow \u00a78(" + e.itemCount() + " szt.)");
            lore.add("\u00a77XP: \u00a7f" + XpUtil.levelFor(e.xp) + " lvl \u00a78(" + e.xp + " pkt)");
            lore.add(" ");
            if (viewer.hasPermission("krancore.backup.verify")) {
                lore.add("\u00a7aLPM \u00a77- potwierdz");
            }
            if (viewer.hasPermission("krancore.backup.verify")) {
                lore.add("\u00a7cPPM \u00a77- odrzuc");
            }
            if (viewer.hasPermission("krancore.backup.verify")) {
                lore.add("\u00a7eShift+LPM \u00a77- podglad zawartosci");
            }
            inv.setItem(i, Menus.named(Material.YELLOW_SHULKER_BOX, "\u00a76" + r.ownerName() + " \u00a78- \u00a77" + Menus.formatDate(e.time), lore.toArray(new String[0])));
        }
        if (list.isEmpty()) {
            inv.setItem(13, Menus.named(Material.BARRIER, "\u00a7cBrak backupow do weryfikacji", new String[0]));
        }
        viewer.openInventory(inv);
    }

    public static void openPreview(DeathBackupPlugin plugin, Player viewer, UUID target, String targetName, Mode mode, BackupEntry e) {
        Inventory inv;
        PreviewHolder holder = new PreviewHolder(target, targetName, mode, e.id);
        holder.inv = inv = Bukkit.createInventory((InventoryHolder)holder, (int)54, (String)("\u00a78Podglad: \u00a76" + Menus.formatDate(e.time)));
        ItemStack filler = Menus.named(Material.GRAY_STAINED_GLASS_PANE, " ", new String[0]);
        for (int s = 36; s < 54; ++s) {
            inv.setItem(s, filler);
        }
        for (Map.Entry<Integer, ItemStack> en : e.items.entrySet()) {
            int idx = en.getKey();
            ItemStack it = en.getValue().clone();
            if (idx >= 9 && idx <= 35) {
                inv.setItem(idx - 9, it);
                continue;
            }
            if (idx >= 0 && idx <= 8) {
                inv.setItem(27 + idx, it);
                continue;
            }
            if (idx == 39) {
                inv.setItem(36, it);
                continue;
            }
            if (idx == 38) {
                inv.setItem(37, it);
                continue;
            }
            if (idx == 37) {
                inv.setItem(38, it);
                continue;
            }
            if (idx == 36) {
                inv.setItem(39, it);
                continue;
            }
            if (idx != 40) continue;
            inv.setItem(41, it);
        }
        inv.setItem(45, Menus.named(Material.ARROW, "\u00a7eWroc do listy", new String[0]));
        inv.setItem(49, Menus.named(Material.EXPERIENCE_BOTTLE, "\u00a7aDoswiadczenie", "\u00a77Poziom: \u00a7f" + XpUtil.levelFor(e.xp), "\u00a77Punkty: \u00a7f" + e.xp));
        if (mode == Mode.VERIFY) {
            if (viewer.hasPermission("krancore.backup.verify")) {
                inv.setItem(53, Menus.named(Material.LIME_DYE, "\u00a7aPotwierdz backup", "\u00a77Gracz \u00a7f" + targetName + " \u00a77bedzie mogl go odebrac."));
            }
            if (viewer.hasPermission("krancore.backup.verify")) {
                inv.setItem(52, Menus.named(Material.RED_DYE, "\u00a7cOdrzuc backup", "\u00a77Backup nie zostanie nadany."));
            }
        } else if (mode == Mode.ADMIN) {
            if (viewer.hasPermission("krancore.backup.nadaj")) {
                boolean bypass = viewer.hasPermission("krancore.backup.verify.bypass");
                inv.setItem(53, Menus.named(Material.LIME_DYE, bypass ? "\u00a7aNadaj ten backup graczowi" : "\u00a7aWyslij backup do weryfikacji", new String[]{bypass ? "\u00a77Gracz \u00a7f" + targetName + " \u00a77odbierze go przez \u00a7e/backup-odbierz" : "\u00a77Gracz odbierze go dopiero po potwierdzeniu przez administracje."}));
            }
        } else {
            inv.setItem(53, Menus.named(Material.LIME_DYE, "\u00a7aOdbierz ten backup", "\u00a77Itemy i XP trafia do Twojego ekwipunku."));
        }
        viewer.openInventory(inv);
    }

    private static String formatDate(long t) {
        return new SimpleDateFormat("dd.MM.yyyy HH:mm:ss").format(new Date(t));
    }

    private static ItemStack named(Material m, String name, String ... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (lore.length > 0) {
                meta.setLore(List.of(lore));
            }
            it.setItemMeta(meta);
        }
        return it;
    }

    public static enum Mode {
        ADMIN,
        CLAIM,
        VERIFY,
        HISTORY;

    }

    public static final class ListHolder
    implements InventoryHolder {
        public final UUID target;
        public final String targetName;
        public final Mode mode;
        public final long[] ids = new long[54];
        public final UUID[] owners = new UUID[54];
        public final String[] ownerNames = new String[54];
        private Inventory inv;

        ListHolder(UUID target, String targetName, Mode mode) {
            this.target = target;
            this.targetName = targetName;
            this.mode = mode;
        }

        public Inventory getInventory() {
            return this.inv;
        }
    }

    public static final class PreviewHolder
    implements InventoryHolder {
        public final UUID target;
        public final String targetName;
        public final Mode mode;
        public final long entryId;
        private Inventory inv;

        PreviewHolder(UUID target, String targetName, Mode mode, long entryId) {
            this.target = target;
            this.targetName = targetName;
            this.mode = mode;
            this.entryId = entryId;
        }

        public Inventory getInventory() {
            return this.inv;
        }
    }
}

