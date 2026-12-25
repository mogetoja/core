package pl.kranmc.core.modules.eventowki;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import pl.kranmc.core.ModuleBase;

/**
 * Eventowki w stylu BoxPvP: Excalibur (rosnie z zabojstwami), Lizak (Speed II),
 * Rog jednorozca (tylko drewno i pajeczyny), Wiertlo (blok wraca po 10 minutach).
 */
public final class EventowkiModule extends ModuleBase implements TabExecutor, Listener {

    private static final List<String> IDS = Arrays.asList("excalibur", "lizak", "rog", "wiertlo");

    private NamespacedKey itemKey;
    private NamespacedKey killsKey;
    private final Map<UUID, Long> lizakCooldown = new HashMap<UUID, Long>();
    private final List<Pending> pending = new ArrayList<Pending>();
    private File wiertloFile;
    private BukkitTask saveTask;
    private boolean dirty;

    /** Zniszczony wiertlem blok czekajacy na powrot. */
    private static final class Pending {
        final UUID world;
        final int x;
        final int y;
        final int z;
        final String data;
        final long restoreAt;
        BukkitTask task;

        Pending(UUID world, int x, int y, int z, String data, long restoreAt) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.data = data;
            this.restoreAt = restoreAt;
        }
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        itemKey = new NamespacedKey(core(), "event_item");
        killsKey = new NamespacedKey(core(), "exca_kills");
        wiertloFile = new File(getDataFolder(), "wiertlo-do-przywrocenia.yml");
        loadPending();
        getCommand("eventowka").setExecutor(this);
        getCommand("ustawexca").setExecutor(this);
        Bukkit.getPluginManager().registerEvents(this, core());
        saveTask = Bukkit.getScheduler().runTaskTimer(core(), () -> {
            if (dirty) {
                savePending();
            }
        }, 100L, 100L);
    }

    @Override
    public void onDisable() {
        if (saveTask != null) {
            saveTask.cancel();
        }
        // Przywroc od razu wszystkie bloki, zeby swiat nie zostal z dziurami po wylaczeniu pluginu.
        for (Pending p : new ArrayList<Pending>(pending)) {
            if (p.task != null) {
                p.task.cancel();
            }
            restore(p);
        }
        savePending();
    }

    // ---------------- komendy ----------------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("ustawexca")) {
            return cmdSetExca(sender, args);
        }
        return cmdGive(sender, args);
    }

    private boolean cmdGive(CommandSender sender, String[] args) {
        String list = String.join("|", IDS);
        if (args.length < 1) {
            sender.sendMessage(msg("uzycie-daj").replace("%lista%", list));
            return true;
        }
        String id = args[0].toLowerCase(Locale.ROOT);
        if (!IDS.contains(id)) {
            sender.sendMessage(msg("nie-ma-itemu").replace("%lista%", String.join(", ", IDS)));
            return true;
        }
        Player target;
        if (args.length >= 2) {
            target = Bukkit.getPlayerExact(args[1]);
        } else if (sender instanceof Player) {
            target = (Player) sender;
        } else {
            sender.sendMessage(msg("uzycie-daj").replace("%lista%", list));
            return true;
        }
        if (target == null) {
            sender.sendMessage(msg("nie-ma-gracza"));
            return true;
        }
        int amount = 1;
        if (args.length >= 3) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[2])));
            } catch (NumberFormatException ex) {
                amount = 1;
            }
        }
        int given = amount;
        if (id.equals("lizak")) {
            ItemStack item = create(id, 0);
            item.setAmount(amount);
            give(target, item);
        } else {
            given = 1;
            give(target, create(id, 0));
        }
        String name = getConfig().getString("itemy." + id + ".nazwa", id);
        target.sendMessage(msg("dostales").replace("%item%", color(name)));
        if (!target.equals(sender)) {
            sender.sendMessage(msg("dano").replace("%ilosc%", String.valueOf(given))
                .replace("%item%", color(name)).replace("%gracz%", target.getName()));
        }
        return true;
    }

    private void give(Player target, ItemStack item) {
        for (ItemStack left : target.getInventory().addItem(item).values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), left);
        }
    }

    private boolean cmdSetExca(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(msg("tylko-gracz"));
            return true;
        }
        Player p = (Player) sender;
        if (args.length < 1) {
            p.sendMessage(msg("uzycie-exca"));
            return true;
        }
        int kills;
        try {
            kills = Integer.parseInt(args[0]);
        } catch (NumberFormatException ex) {
            p.sendMessage(msg("uzycie-exca"));
            return true;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!"excalibur".equals(idOf(hand))) {
            p.sendMessage(msg("nie-exca"));
            return true;
        }
        kills = Math.max(0, kills);
        p.getInventory().setItemInMainHand(updateExcalibur(hand, kills));
        p.sendMessage(msg("exca-ustawiono").replace("%kille%", String.valueOf(kills)));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<String>();
        if (command.getName().equalsIgnoreCase("eventowka")) {
            if (args.length == 1) {
                for (String id : IDS) {
                    if (id.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                        out.add(id);
                    }
                }
            } else if (args.length == 2) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) {
                        out.add(p.getName());
                    }
                }
            }
        }
        return out;
    }

    // ---------------- tworzenie itemow ----------------

    private ItemStack create(String id, int kills) {
        ConfigurationSection s = getConfig().getConfigurationSection("itemy." + id);
        Material mat = Material.matchMaterial(s == null ? "STICK" : s.getString("material", "STICK"));
        if (mat == null) {
            mat = Material.STICK;
        }
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(legacy(s == null ? id : s.getString("nazwa", id)));
        int cmd = s == null ? 0 : s.getInt("custom-model-data", 0);
        if (cmd > 0) {
            meta.setCustomModelData(cmd);
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(itemKey, PersistentDataType.STRING, id);
        if (!id.equals("lizak")) {
            meta.setUnbreakable(true);
        }
        item.setItemMeta(meta);
        if (id.equals("excalibur")) {
            return updateExcalibur(item, kills);
        }
        ItemMeta m2 = item.getItemMeta();
        m2.lore(loreFor(id));
        item.setItemMeta(m2);
        return item;
    }

    private List<Component> loreFor(String id) {
        List<Component> l = new ArrayList<Component>();
        switch (id) {
            case "lizak" -> {
                l.add(legacy("&7Kliknij PPM, aby zjesc."));
                l.add(legacy("&dSpeed " + getConfig().getInt("itemy.lizak.poziom-speed", 2)
                    + " &7na &d" + getConfig().getInt("itemy.lizak.czas-sekund", 30) + "s"));
            }
            case "rog" -> {
                l.add(legacy("&7Niszczy tylko &fdrewno &7i &fpajeczyny&7."));
                l.add(legacy("&7Reszty blokow nie ruszy."));
            }
            case "wiertlo" -> {
                l.add(legacy("&7Niszczy blok na &b" + getConfig().getInt("itemy.wiertlo.czas-minut", 10) + " minut&7."));
                l.add(legacy("&7Potem blok wraca na swoje miejsce."));
                l.add(legacy("&7Nie niszczy bedrocka."));
            }
            default -> {
            }
        }
        return l;
    }

    /** Excalibur: ustawia liczbe zabojstw, obrazenia, szybkosc ataku i opis. */
    private ItemStack updateExcalibur(ItemStack base, int kills) {
        int max = getConfig().getInt("itemy.excalibur.max-kille", 100);
        kills = Math.max(0, kills);
        double damage = getConfig().getDouble("itemy.excalibur.obrazenia", 67.0)
            + (kills >= max ? getConfig().getDouble("itemy.excalibur.bonus-obrazen", 1.0) : 0.0);
        double speed = getConfig().getDouble("itemy.excalibur.szybkosc-ataku", 2.0);
        ItemStack out = base.clone();
        ItemMeta meta = out.getItemMeta();
        meta.getPersistentDataContainer().set(killsKey, PersistentDataType.INTEGER, kills);
        meta.removeAttributeModifier(Attribute.ATTACK_DAMAGE);
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        // Gracz ma bazowo 1 obrazenia i 4 szybkosci ataku, wiec dodajemy roznice.
        meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(
            new NamespacedKey(core(), "exca_damage"), damage - 1.0,
            AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
            new NamespacedKey(core(), "exca_speed"), speed - 4.0,
            AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        List<Component> lore = new ArrayList<Component>();
        lore.add(legacy("&7Zab\u00f3jstwa: &e" + Math.min(kills, max) + "&7/&e" + max));
        lore.add(legacy("&7Obra\u017cenia: &c" + (int) damage));
        if (kills >= max) {
            lore.add(legacy("&6Maksymalny poziom!"));
        }
        meta.lore(lore);
        out.setItemMeta(meta);
        return out;
    }

    private String idOf(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
    }

    // ---------------- Excalibur: zliczanie zabojstw ----------------

    @EventHandler(ignoreCancelled = true)
    public void onKill(EntityDeathEvent e) {
        LivingEntity dead = e.getEntity();
        Player killer = dead.getKiller();
        if (killer == null || killer.equals(dead)) {
            return;
        }
        if (!(dead instanceof Player) && !getConfig().getBoolean("itemy.excalibur.liczy-moby", false)) {
            return;
        }
        ItemStack hand = killer.getInventory().getItemInMainHand();
        if (!"excalibur".equals(idOf(hand))) {
            return;
        }
        Integer kills = hand.getItemMeta().getPersistentDataContainer().get(killsKey, PersistentDataType.INTEGER);
        int max = getConfig().getInt("itemy.excalibur.max-kille", 100);
        int next = Math.min(max, (kills == null ? 0 : kills) + 1);
        killer.getInventory().setItemInMainHand(updateExcalibur(hand, next));
    }

    // ---------------- Lizak ----------------

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND
            || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        ItemStack hand = e.getItem();
        if (!"lizak".equals(idOf(hand))) {
            return;
        }
        e.setUseItemInHand(Event.Result.DENY);
        e.setUseInteractedBlock(Event.Result.DENY);
        Player p = e.getPlayer();
        int cd = getConfig().getInt("itemy.lizak.cooldown-sekund", 0);
        long now = System.currentTimeMillis();
        Long until = lizakCooldown.get(p.getUniqueId());
        if (cd > 0 && until != null && until > now) {
            p.sendMessage(msg("lizak-cooldown").replace("%sek%", String.valueOf((until - now) / 1000 + 1)));
            return;
        }
        int level = Math.max(1, getConfig().getInt("itemy.lizak.poziom-speed", 2));
        int seconds = getConfig().getInt("itemy.lizak.czas-sekund", 30);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, seconds * 20, level - 1, false, true, true));
        hand.setAmount(hand.getAmount() - 1);
        if (cd > 0) {
            lizakCooldown.put(p.getUniqueId(), now + cd * 1000L);
        }
        p.sendMessage(msg("lizak").replace("%poziom%", String.valueOf(level)).replace("%czas%", String.valueOf(seconds)));
    }

    // ---------------- Rog jednorozca ----------------

    private boolean isWoodOrWeb(Material m) {
        return m == Material.COBWEB || Tag.LOGS.isTagged(m) || Tag.PLANKS.isTagged(m)
            || Tag.WOODEN_STAIRS.isTagged(m) || Tag.WOODEN_SLABS.isTagged(m) || Tag.WOODEN_FENCES.isTagged(m)
            || Tag.WOODEN_DOORS.isTagged(m) || Tag.WOODEN_TRAPDOORS.isTagged(m) || Tag.FENCE_GATES.isTagged(m);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamageBlock(BlockDamageEvent e) {
        String id = idOf(e.getItemInHand());
        if (id == null) {
            return;
        }
        Material type = e.getBlock().getType();
        if (id.equals("rog")) {
            if (!isWoodOrWeb(type)) {
                e.setCancelled(true);
            } else if (getConfig().getBoolean("itemy.rog.natychmiastowe-niszczenie", true)) {
                e.setInstaBreak(true);
            }
        } else if (id.equals("wiertlo")) {
            if (drillAllowed(e.getBlock())) {
                if (getConfig().getBoolean("itemy.wiertlo.natychmiastowe-niszczenie", true)) {
                    e.setInstaBreak(true);
                }
            } else {
                e.setCancelled(true);
            }
        }
    }

    // ---------------- Wiertlo ----------------

    private boolean drillAllowed(Block block) {
        Material type = block.getType();
        if (type.isAir() || type == Material.WATER || type == Material.LAVA) {
            return false;
        }
        for (String name : getConfig().getStringList("itemy.wiertlo.zablokowane")) {
            if (type.name().equalsIgnoreCase(name)) {
                return false;
            }
        }
        // Kontenery, tablice, spawnery itp. - zeby nie zgubic zawartosci.
        return !(block.getState() instanceof TileState);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        ItemStack hand = e.getPlayer().getInventory().getItemInMainHand();
        String id = idOf(hand);
        if (id == null) {
            return;
        }
        Block block = e.getBlock();
        if (id.equals("rog")) {
            if (!isWoodOrWeb(block.getType())) {
                e.setCancelled(true);
            }
            return;
        }
        if (!id.equals("wiertlo")) {
            return;
        }
        if (!drillAllowed(block)) {
            e.setCancelled(true);
            return;
        }
        e.setDropItems(false);
        e.setExpToDrop(0);
        long millis = Math.max(1, getConfig().getInt("itemy.wiertlo.czas-minut", 10)) * 60_000L;
        Pending p = new Pending(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ(),
            block.getBlockData().getAsString(), System.currentTimeMillis() + millis);
        pending.add(p);
        schedule(p);
        dirty = true;
    }

    private void schedule(Pending p) {
        long delay = Math.max(1L, (p.restoreAt - System.currentTimeMillis()) / 50L);
        p.task = Bukkit.getScheduler().runTaskLater(core(), () -> restore(p), delay);
    }

    private void restore(Pending p) {
        pending.remove(p);
        dirty = true;
        World w = Bukkit.getWorld(p.world);
        if (w == null) {
            return;
        }
        Block b = w.getBlockAt(p.x, p.y, p.z);
        // Nie nadpisujemy tego, co gracz mogl w miedzyczasie postawic.
        if (b.getType().isAir() || b.isLiquid()) {
            try {
                BlockData data = Bukkit.createBlockData(p.data);
                b.setBlockData(data, false);
            } catch (IllegalArgumentException ex) {
                getLogger().warning("[Eventowki] Nie udalo sie przywrocic bloku: " + p.data);
            }
        }
    }

    private void savePending() {
        dirty = false;
        YamlConfiguration y = new YamlConfiguration();
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        for (Pending p : pending) {
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            m.put("swiat", p.world.toString());
            m.put("x", p.x);
            m.put("y", p.y);
            m.put("z", p.z);
            m.put("blok", p.data);
            m.put("kiedy", p.restoreAt);
            list.add(m);
        }
        y.set("bloki", list);
        try {
            y.save(wiertloFile);
        } catch (IOException ex) {
            getLogger().warning("[Eventowki] Nie udalo sie zapisac " + wiertloFile.getName() + ": " + ex.getMessage());
        }
    }

    private void loadPending() {
        if (!wiertloFile.exists()) {
            return;
        }
        YamlConfiguration y = YamlConfiguration.loadConfiguration(wiertloFile);
        for (Map<?, ?> m : y.getMapList("bloki")) {
            try {
                Pending p = new Pending(UUID.fromString(String.valueOf(m.get("swiat"))),
                    ((Number) m.get("x")).intValue(), ((Number) m.get("y")).intValue(), ((Number) m.get("z")).intValue(),
                    String.valueOf(m.get("blok")), ((Number) m.get("kiedy")).longValue());
                pending.add(p);
                schedule(p);
            } catch (RuntimeException ex) {
                getLogger().warning("[Eventowki] Pominieto uszkodzony wpis wiertla.");
            }
        }
    }

    // ---------------- pomocnicze ----------------

    private String msg(String key) {
        return color(getConfig().getString("wiadomosci." + key, key));
    }

    private static String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    private static Component legacy(String text) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text).decoration(TextDecoration.ITALIC, false);
    }
}
