package pl.kranmc.core.modules.sety;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import pl.kranmc.core.ModuleBase;

/**
 * Sety: ulepszanie ekwipunku gwiazdkami (/ulepsz) i set maksymalny (/ustawmaxseta).
 */
public final class SetyModule extends ModuleBase implements CommandExecutor, Listener {

    /** Holder menu /ulepsz - slot menu -> indeks slotu w ekwipunku gracza. */
    static final class UpgradeMenu implements InventoryHolder {
        final Map<Integer, Integer> slots = new HashMap<Integer, Integer>();
        Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final Random random = new Random();
    private final Eco eco = new Eco();
    private final Set<UUID> strengthGiven = new HashSet<UUID>();
    private SetItems items;
    private File maxFile;
    private YamlConfiguration maxSet;
    private BukkitTask bonusTask;
    private NamespacedKey heartsKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        items = new SetItems(core(), this);
        heartsKey = new NamespacedKey(core(), "set_bonus_hearts");
        maxFile = new File(getDataFolder(), "maxset.yml");
        maxSet = YamlConfiguration.loadConfiguration(maxFile);
        getCommand("ulepsz").setExecutor(this);
        getCommand("ustawmaxseta").setExecutor(this);
        Bukkit.getPluginManager().registerEvents(this, core());
        bonusTask = Bukkit.getScheduler().runTaskTimer(core(), this::tickBonuses, 20L, 20L);
    }

    @Override
    public void onDisable() {
        if (bonusTask != null) {
            bonusTask.cancel();
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            clearBonuses(p);
        }
    }

    // ---------------- komendy ----------------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(msg("tylko-gracz"));
            return true;
        }
        Player p = (Player) sender;
        if (command.getName().equalsIgnoreCase("ulepsz")) {
            openMenu(p);
        } else {
            saveMaxSet(p);
        }
        return true;
    }

    /** /ustawmaxseta - zapisuje zalozona zbroje oraz miecz/kilof/siekiere z ekwipunku jako set maksymalny. */
    private void saveMaxSet(Player p) {
        Map<Part, ItemStack> found = new EnumMap<Part, ItemStack>(Part.class);
        PlayerInventory inv = p.getInventory();
        for (int idx : new int[] {39, 38, 37, 36}) {
            ItemStack it = inv.getItem(idx);
            Part part = it == null ? null : Part.of(it.getType());
            if (part != null && part.isArmor()) {
                found.put(part, it);
            }
        }
        List<ItemStack> scan = new ArrayList<ItemStack>();
        scan.add(inv.getItemInMainHand());
        for (int i = 0; i < 36; i++) {
            scan.add(inv.getItem(i));
        }
        for (ItemStack it : scan) {
            Part part = it == null ? null : Part.of(it.getType());
            if (part != null && !part.isArmor() && !found.containsKey(part)) {
                found.put(part, it);
            }
        }
        if (found.isEmpty()) {
            p.sendMessage(msg("set-pusty"));
            return;
        }
        YamlConfiguration fresh = new YamlConfiguration();
        List<String> names = new ArrayList<String>();
        for (Map.Entry<Part, ItemStack> e : found.entrySet()) {
            fresh.set(e.getKey().name(), items.stripped(e.getValue()));
            names.add(e.getKey().label);
        }
        maxSet = fresh;
        try {
            maxSet.save(maxFile);
        } catch (IOException ex) {
            getLogger().severe("[Sety] Nie udalo sie zapisac maxset.yml: " + ex.getMessage());
        }
        p.sendMessage(msg("set-zapisany").replace("%czesci%", String.join(", ", names)));
    }

    // ---------------- menu /ulepsz ----------------

    private void openMenu(Player p) {
        UpgradeMenu menu = new UpgradeMenu();
        menu.inventory = Bukkit.createInventory(menu, 54, Component.text("Ulepszanie ekwipunku"));
        if (!fill(menu, p)) {
            p.sendMessage(msg("brak-itemow"));
            return;
        }
        p.openInventory(menu.inventory);
    }

    /** Wypelnia menu itemami gracza, ktore mozna ulepszyc. Zwraca false, gdy nie ma zadnych. */
    private boolean fill(UpgradeMenu menu, Player p) {
        menu.inventory.clear();
        menu.slots.clear();
        List<Integer> order = new ArrayList<Integer>();
        for (int i = 39; i >= 36; i--) {
            order.add(i);
        }
        for (int i = 0; i < 36; i++) {
            order.add(i);
        }
        order.add(40);
        int slot = 0;
        for (int idx : order) {
            ItemStack it = p.getInventory().getItem(idx);
            if (it == null || Part.of(it.getType()) == null || slot >= 54 || isEventItem(it)) {
                continue;
            }
            menu.inventory.setItem(slot, display(it));
            menu.slots.put(slot, idx);
            slot++;
        }
        return slot > 0;
    }

    /** Eventowki (Excalibur, rog, wiertlo) nie sa ulepszane gwiazdkami. */
    private boolean isEventItem(ItemStack it) {
        return it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer()
            .has(new NamespacedKey(core(), "event_item"), org.bukkit.persistence.PersistentDataType.STRING);
    }

    private ItemStack display(ItemStack real) {
        int level = items.level(real);
        ItemStack shown = items.isTagged(real) ? real.clone() : items.withLevel(real, level);
        ItemMeta meta = shown.getItemMeta();
        List<Component> lore = meta.lore() == null ? new ArrayList<Component>() : new ArrayList<Component>(meta.lore());
        lore.add(Component.empty());
        if (level >= items.maxLevel()) {
            lore.add(legacy("&6Maksymalny poziom"));
        } else {
            lore.add(legacy("&7Cena ulepszenia: &a" + formatPrice(items.price(level))));
            lore.add(legacy("&eKliknij, aby ulepszy\u0107"));
        }
        meta.lore(lore);
        shown.setItemMeta(meta);
        return shown;
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof UpgradeMenu) || !(e.getWhoClicked() instanceof Player)) {
            return;
        }
        e.setCancelled(true);
        if (e.getClickedInventory() != top) {
            return;
        }
        UpgradeMenu menu = (UpgradeMenu) top.getHolder();
        Player p = (Player) e.getWhoClicked();
        Integer idx = menu.slots.get(e.getSlot());
        if (idx == null) {
            return;
        }
        upgrade(p, idx);
        if (!fill(menu, p)) {
            p.closeInventory();
        }
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof UpgradeMenu) {
            e.setCancelled(true);
        }
    }

    private void upgrade(Player p, int invIndex) {
        ItemStack cur = p.getInventory().getItem(invIndex);
        Part part = cur == null ? null : Part.of(cur.getType());
        if (part == null) {
            return;
        }
        int level = items.level(cur);
        if (level >= items.maxLevel()) {
            p.sendMessage(msg("maks"));
            return;
        }
        double price = items.price(level);
        if (price > 0 && "vault".equalsIgnoreCase(getConfig().getString("ekonomia", "vault"))) {
            if (!eco.available()) {
                p.sendMessage(msg("brak-ekonomii"));
                return;
            }
            if (!eco.charge(p, price)) {
                p.sendMessage(msg("brak-pieniedzy").replace("%cena%", formatPrice(price)));
                return;
            }
        }
        int next = level + 1;
        ItemStack base = cur;
        if (next >= items.maxLevel()) {
            ItemStack template = loadTemplate(part);
            if (template != null) {
                base = template;
            }
        }
        p.getInventory().setItem(invIndex, items.withLevel(base, next));
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
        p.sendMessage(msg("ulepszono").replace("%poziom%", String.valueOf(next)).replace("%cena%", formatPrice(price)));
    }

    private ItemStack loadTemplate(Part part) {
        ItemStack t = maxSet.getItemStack(part.name());
        return t == null ? null : t.clone();
    }

    // ---------------- efekty statystyk ----------------

    private ItemStack tagged(ItemStack it) {
        return it != null && items.isTagged(it) ? it : null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        double dmg = e.getDamage();
        if (e instanceof EntityDamageByEntityEvent) {
            Entity damager = ((EntityDamageByEntityEvent) e).getDamager();
            if (damager instanceof Player) {
                ItemStack hand = tagged(((Player) damager).getInventory().getItemInMainHand());
                if (hand != null && Part.of(hand.getType()) == Part.SWORD) {
                    dmg *= 1.0 + items.swordBonusPercent(items.level(hand)) / 100.0;
                }
            }
        }
        if (e.getEntity() instanceof Player) {
            int points = 0;
            for (ItemStack a : ((Player) e.getEntity()).getInventory().getArmorContents()) {
                ItemStack t = tagged(a);
                Part part = t == null ? null : Part.of(t.getType());
                if (part != null && part.isArmor()) {
                    points += items.armorPoints(items.level(t));
                }
            }
            double red = points * getConfig().getDouble("statystyki.ochrona-redukcja-procent-na-punkt", 0.25);
            red = Math.min(red, getConfig().getDouble("statystyki.max-redukcja-procent", 60.0));
            dmg *= 1.0 - red / 100.0;
        }
        e.setDamage(dmg);
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent e) {
        ItemStack t = tagged(e.getItem());
        Part part = t == null ? null : Part.of(t.getType());
        if (part == null || !part.isArmor()) {
            return;
        }
        double chance = items.unbreakingPoints(items.level(t))
            * getConfig().getDouble("statystyki.niezniszczalnosc-szansa-procent-na-punkt", 3.0);
        if (random.nextDouble() * 100.0 < chance) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrops(BlockDropItemEvent e) {
        ItemStack tool = tagged(e.getPlayer().getInventory().getItemInMainHand());
        Part part = tool == null ? null : Part.of(tool.getType());
        if (part == null) {
            return;
        }
        Material type = e.getBlockState().getType();
        boolean ore = type.name().endsWith("_ORE") || type == Material.ANCIENT_DEBRIS;
        boolean log = Tag.LOGS.isTagged(type);
        if (!((part == Part.PICKAXE && ore) || (part == Part.AXE && log))) {
            return;
        }
        double mult = items.dropMultiplier(items.level(tool));
        for (Item drop : e.getItems()) {
            ItemStack stack = drop.getItemStack();
            double amount = stack.getAmount() * mult;
            int whole = (int) Math.floor(amount);
            if (random.nextDouble() < amount - whole) {
                whole++;
            }
            stack.setAmount(Math.max(1, Math.min(64, whole)));
            drop.setItemStack(stack);
        }
    }

    // ---------------- bonus za pelny set ----------------

    private boolean hasFullMaxSet(Player p) {
        ItemStack[] armor = p.getInventory().getArmorContents();
        if (armor.length < 4) {
            return false;
        }
        for (ItemStack a : armor) {
            ItemStack t = tagged(a);
            Part part = t == null ? null : Part.of(t.getType());
            if (part == null || !part.isArmor() || items.level(t) < items.maxLevel()) {
                return false;
            }
        }
        return true;
    }

    private void tickBonuses() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (hasFullMaxSet(p)) {
                applyBonuses(p);
            } else {
                clearBonuses(p);
            }
        }
    }

    private void applyBonuses(Player p) {
        int sila = getConfig().getInt("bonus-pelnego-setu.sila", 1);
        if (sila > 0) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 100, sila - 1, true, false, true));
            strengthGiven.add(p.getUniqueId());
        }
        int serca = getConfig().getInt("bonus-pelnego-setu.dodatkowe-serca", 2);
        AttributeInstance attr = p.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null && serca > 0 && findHearts(attr) == null) {
            attr.addModifier(new AttributeModifier(heartsKey, serca * 2.0,
                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        }
    }

    private void clearBonuses(Player p) {
        if (strengthGiven.remove(p.getUniqueId())) {
            p.removePotionEffect(PotionEffectType.STRENGTH);
        }
        AttributeInstance attr = p.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null) {
            AttributeModifier m = findHearts(attr);
            if (m != null) {
                attr.removeModifier(m);
                if (p.getHealth() > attr.getValue()) {
                    p.setHealth(attr.getValue());
                }
            }
        }
    }

    private AttributeModifier findHearts(AttributeInstance attr) {
        for (AttributeModifier m : attr.getModifiers()) {
            if (heartsKey.equals(m.getKey())) {
                return m;
            }
        }
        return null;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        clearBonuses(e.getPlayer());
    }

    // ---------------- pomocnicze ----------------

    private String msg(String key) {
        String raw = getConfig().getString("wiadomosci." + key, key);
        return ChatColor.translateAlternateColorCodes('&', raw);
    }

    private static Component legacy(String text) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text).decoration(TextDecoration.ITALIC, false);
    }

    static String formatPrice(double v) {
        Locale pl = Locale.forLanguageTag("pl-PL");
        if (v >= 1_000_000) {
            return String.format(pl, "%.1fMLN$", v / 1_000_000.0).replace(",0MLN", "MLN");
        }
        if (v >= 1000) {
            return String.format(pl, "%.1fk$", v / 1000.0).replace(",0k", "k");
        }
        return String.format(pl, "%.0f$", v);
    }
}
