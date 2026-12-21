package pl.kranmc.core.modules.deathbackup;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.projectiles.ProjectileSource;
import pl.kranmc.core.modules.deathbackup.BackupEntry;
import pl.kranmc.core.modules.deathbackup.DeathBackupPlugin;
import pl.kranmc.core.modules.deathbackup.XpUtil;

public class DeathListener
implements Listener {
    private static final long SNAPSHOT_MAX_AGE = 10000L;
    private final DeathBackupPlugin plugin;
    private final Map<UUID, Snapshot> snapshots = new HashMap<UUID, Snapshot>();

    public DeathListener(DeathBackupPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void onFatalDamage(EntityDamageEvent e) {
        Entity entity = e.getEntity();
        if (!(entity instanceof Player)) {
            return;
        }
        Player p = (Player)entity;
        if (p.getHealth() - e.getFinalDamage() > 0.0) {
            return;
        }
        this.snapshots.put(p.getUniqueId(), new Snapshot(System.currentTimeMillis(), this.copyInventory(p), XpUtil.getTotal(p)));
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        int xp;
        Map<Integer, ItemStack> items;
        Player p = e.getEntity();
        Snapshot snap = this.snapshots.remove(p.getUniqueId());
        if (snap != null && System.currentTimeMillis() - snap.time() <= 10000L) {
            items = snap.items();
            xp = snap.xp();
        } else {
            items = this.copyInventory(p);
            xp = XpUtil.getTotal(p);
            if (items.isEmpty()) {
                int n = 0;
                for (ItemStack drop : e.getDrops()) {
                    if (drop == null || drop.getType() == Material.AIR) continue;
                    items.put(n < 36 ? n : 100 + n, this.plugin.cleaner().strip(drop.clone()));
                    ++n;
                }
            }
            if (xp <= 0) {
                xp = e.getDroppedExp();
            }
        }
        if (items.isEmpty() && xp <= 0) {
            return;
        }
        Location loc = p.getLocation();
        long now = System.currentTimeMillis();
        BackupEntry entry = new BackupEntry(now, now, loc.getWorld() == null ? "?" : loc.getWorld().getName(), loc.getX(), loc.getY(), loc.getZ(), this.describeCause(p), xp, items, false, false);
        this.plugin.manager().add(p.getUniqueId(), entry);
        List drops = e.getDrops();
        for (int i = 0; i < drops.size(); ++i) {
            ItemStack d = (ItemStack)drops.get(i);
            if (d == null || d.getType() == Material.AIR) continue;
            drops.set(i, this.plugin.cleaner().mark(d, now));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        this.snapshots.remove(e.getPlayer().getUniqueId());
    }

    private Map<Integer, ItemStack> copyInventory(Player p) {
        LinkedHashMap<Integer, ItemStack> items = new LinkedHashMap<Integer, ItemStack>();
        ItemStack[] contents = p.getInventory().getContents();
        for (int i = 0; i < contents.length; ++i) {
            ItemStack it = contents[i];
            if (it == null || it.getType() == Material.AIR) continue;
            items.put(i, this.plugin.cleaner().strip(it.clone()));
        }
        return items;
    }

    private String describeCause(Player p) {
        EntityDamageEvent last = p.getLastDamageCause();
        if (last == null) {
            return "Nieznana";
        }
        if (last instanceof EntityDamageByEntityEvent) {
            Projectile proj;
            ProjectileSource projectileSource;
            EntityDamageByEntityEvent by = (EntityDamageByEntityEvent)last;
            Entity d = by.getDamager();
            if (d instanceof Projectile && (projectileSource = (proj = (Projectile)d).getShooter()) instanceof Entity) {
                Entity shooter;
                d = shooter = (Entity)projectileSource;
            }
            String name = d.getName();
            return d instanceof Player ? "Gracz " + name : "Mob " + name;
        }
        return switch (last.getCause()) {
            case EntityDamageEvent.DamageCause.FALL -> "Upadek";
            case EntityDamageEvent.DamageCause.FIRE, EntityDamageEvent.DamageCause.FIRE_TICK -> "Ogien";
            case EntityDamageEvent.DamageCause.LAVA -> "Lawa";
            case EntityDamageEvent.DamageCause.DROWNING -> "Utoniecie";
            case EntityDamageEvent.DamageCause.VOID -> "Pustka";
            case EntityDamageEvent.DamageCause.STARVATION -> "Glod";
            case EntityDamageEvent.DamageCause.SUFFOCATION -> "Uduszenie";
            case EntityDamageEvent.DamageCause.BLOCK_EXPLOSION, EntityDamageEvent.DamageCause.ENTITY_EXPLOSION -> "Eksplozja";
            case EntityDamageEvent.DamageCause.LIGHTNING -> "Piorun";
            case EntityDamageEvent.DamageCause.POISON -> "Trucizna";
            case EntityDamageEvent.DamageCause.WITHER -> "Wither";
            case EntityDamageEvent.DamageCause.MAGIC -> "Magia";
            case EntityDamageEvent.DamageCause.CONTACT -> "Kaktus / jagody";
            case EntityDamageEvent.DamageCause.SUICIDE -> "Samobojstwo";
            case EntityDamageEvent.DamageCause.FREEZE -> "Zamarzni\u0119cie";
            default -> last.getCause().name();
        };
    }

    private record Snapshot(long time, Map<Integer, ItemStack> items, int xp) {
    }
}

