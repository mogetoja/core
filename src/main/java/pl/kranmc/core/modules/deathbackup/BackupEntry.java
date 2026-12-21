package pl.kranmc.core.modules.deathbackup;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.inventory.ItemStack;

public class BackupEntry {
    public final long id;
    public final long time;
    public final String world;
    public final double x;
    public final double y;
    public final double z;
    public final String cause;
    public final int xp;
    public final Map<Integer, ItemStack> items;
    public boolean granted;
    public boolean claimed;
    public String grantedBy = "";
    public boolean pendingVerify;
    public static final String SENT = "SENT";
    public static final String VERIFIED = "VERIFIED";
    public static final String REJECTED = "REJECTED";
    public static final String GRANTED = "GRANTED";
    public static final String REVOKED = "REVOKED";
    public static final String CLAIMED = "CLAIMED";
    public final List<String> history = new ArrayList<String>();
    public String verifiedBy = "";

    public void log(String type, String actor) {
        this.history.add(type + "|" + (actor == null ? "" : actor) + "|" + System.currentTimeMillis());
        while (this.history.size() > 40) {
            this.history.remove(0);
        }
    }

    public String[] last(String type) {
        for (int i = this.history.size() - 1; i >= 0; --i) {
            String[] part = this.history.get(i).split("\\|", 3);
            if (part.length != 3 || !part[0].equals(type)) continue;
            return new String[]{part[1], part[2]};
        }
        return null;
    }

    public BackupEntry(long id, long time, String world, double x, double y, double z, String cause, int xp, Map<Integer, ItemStack> items, boolean granted, boolean claimed) {
        this.id = id;
        this.time = time;
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        this.cause = cause;
        this.xp = xp;
        this.items = items;
        this.granted = granted;
        this.claimed = claimed;
    }

    public int stackCount() {
        return this.items.size();
    }

    public int itemCount() {
        int sum = 0;
        for (ItemStack it : this.items.values()) {
            sum += it.getAmount();
        }
        return sum;
    }
}

