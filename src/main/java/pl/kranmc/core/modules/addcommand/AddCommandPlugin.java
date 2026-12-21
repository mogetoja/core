package pl.kranmc.core.modules.addcommand;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.ModuleBase;

public class AddCommandPlugin
extends ModuleBase
implements Listener {
    private static final String ADMIN = "krancore.addcommand.admin";
    private final Map<String, Draft> saved = new LinkedHashMap<String, Draft>();
    private final Map<String, Command> registered = new HashMap<String, Command>();
    private final Map<UUID, Draft> drafts = new HashMap<UUID, Draft>();
    private final Map<UUID, Input> waiting = new ConcurrentHashMap<UUID, Input>();
    private int depth = 0;

    public void onEnable() {
        this.saveDefaultConfig();
        Bukkit.getPluginManager().registerEvents((Listener)this, this.core());
        ConfigurationSection section = this.getConfig().getConfigurationSection("commands");
        if (section == null) {
            return;
        }
        for (String name : section.getKeys(false)) {
            Draft d = new Draft();
            d.name = name;
            d.action = section.getString(name + ".action");
            d.console = section.getBoolean(name + ".console");
            if (d.action == null) continue;
            this.saved.put(name, d);
        }
        Bukkit.getScheduler().runTask(this.core(), () -> this.saved.values().forEach(this::register));
    }

    public void onDisable() {
        new ArrayList<String>(this.registered.keySet()).forEach(this::unregister);
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equals("delcommand")) {
            if (args.length != 1) {
                return false;
            }
            String name = args[0].replaceFirst("^/", "").toLowerCase(Locale.ROOT);
            if (!this.saved.containsKey(name)) {
                sender.sendMessage((Component)Component.text((String)("Nie ma takiej komendy: /" + name), (TextColor)NamedTextColor.RED));
                return true;
            }
            this.delete(name);
            sender.sendMessage((Component)Component.text((String)("Usunieto komende /" + name), (TextColor)NamedTextColor.GREEN));
            return true;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage("Ta komenda dziala tylko w grze.");
            return true;
        }
        Player player = (Player)sender;
        this.openEditor(player);
        return true;
    }

    private boolean register(final Draft d) {
        if (Bukkit.getCommandMap().getCommand(d.name) != null) {
            this.getLogger().warning("Komenda /" + d.name + " juz istnieje, pomijam.");
            return false;
        }
        Command cmd = new Command(d.name){

            public boolean execute(CommandSender sender, String label, String[] args) {
                AddCommandPlugin.this.run(sender, d, args);
                return true;
            }
        };
        Bukkit.getCommandMap().register("addcommand", cmd);
        this.registered.put(d.name, cmd);
        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
        return true;
    }

    private void unregister(String name) {
        Command cmd = this.registered.remove(name);
        if (cmd == null) {
            return;
        }
        Map known = Bukkit.getCommandMap().getKnownCommands();
        known.remove(name, cmd);
        known.remove("addcommand:" + name, cmd);
        cmd.unregister(Bukkit.getCommandMap());
        Bukkit.getOnlinePlayers().forEach(Player::updateCommands);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void run(CommandSender sender, Draft d, String[] args) {
        if (this.depth >= 5) {
            sender.sendMessage((Component)Component.text((String)"Zapetlona komenda!", (TextColor)NamedTextColor.RED));
            return;
        }
        String line = d.action.replace("{player}", sender.getName()).replace("{args}", d.console ? "" : String.join((CharSequence)" ", args)).trim();
        ++this.depth;
        try {
            for (String part : line.split(";")) {
                if (part.isBlank()) continue;
                Bukkit.dispatchCommand((CommandSender)(d.console ? Bukkit.getConsoleSender() : sender), (String)part.trim());
            }
        }
        finally {
            --this.depth;
        }
    }

    private ItemStack item(Material material, String name, String ... lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(this.text(name, NamedTextColor.YELLOW));
        meta.lore(Arrays.stream(lore).map(l -> this.text((String)l, NamedTextColor.GRAY)).toList());
        stack.setItemMeta(meta);
        return stack;
    }

    private Component text(String s, NamedTextColor color) {
        return Component.text((String)s, (TextColor)color).decoration(TextDecoration.ITALIC, false);
    }

    private void openEditor(Player player) {
        Draft d = this.drafts.computeIfAbsent(player.getUniqueId(), id -> new Draft());
        Menu menu = new Menu(false);
        menu.inventory = Bukkit.createInventory((InventoryHolder)menu, (int)27, (Component)Component.text((String)"Nowa komenda"));
        menu.inventory.setItem(10, this.item(Material.NAME_TAG, "Nazwa komendy", new String[]{d.name == null ? "nie ustawiono" : "/" + d.name}));
        menu.inventory.setItem(12, this.item(Material.COMMAND_BLOCK, "Co ma robic", new String[]{d.action == null ? "nie ustawiono" : "/" + d.action}));
        menu.inventory.setItem(14, this.item(d.console ? Material.REDSTONE_BLOCK : Material.PLAYER_HEAD, d.console ? "Wykonuje: KONSOLA" : "Wykonuje: GRACZ", d.console ? "Uwaga: kazdy gracz uzyje jej z prawami konsoli" : "Z uprawnieniami gracza", "Kliknij, aby zmienic"));
        menu.inventory.setItem(16, this.item(Material.LIME_CONCRETE, "Zapisz", new String[0]));
        menu.inventory.setItem(22, this.item(Material.BOOK, "Lista komend", new String[0]));
        player.openInventory(menu.inventory);
    }

    private void openList(Player player) {
        Menu menu = new Menu(true);
        menu.inventory = Bukkit.createInventory((InventoryHolder)menu, (int)54, (Component)Component.text((String)"Twoje komendy"));
        for (Draft d : this.saved.values()) {
            if (menu.names.size() >= 53) break;
            menu.inventory.setItem(menu.names.size(), this.item(Material.PAPER, "/" + d.name, "/" + d.action, d.console ? "konsola" : "gracz", "Shift + klik = usun"));
            menu.names.add(d.name);
        }
        menu.inventory.setItem(53, this.item(Material.ARROW, "Wroc", new String[0]));
        player.openInventory(menu.inventory);
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equals("delcommand") || args.length != 1) {
            return List.of();
        }
        return this.saved.keySet().stream().filter(n -> n.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Player p;
        InventoryHolder inventoryHolder = e.getInventory().getHolder();
        if (!(inventoryHolder instanceof Menu)) {
            return;
        }
        Menu menu = (Menu)inventoryHolder;
        e.setCancelled(true);
        HumanEntity humanEntity = e.getWhoClicked();
        if (!(humanEntity instanceof Player) || !(p = (Player)humanEntity).hasPermission(ADMIN)) {
            return;
        }
        if (e.getClickedInventory() != e.getInventory()) {
            return;
        }
        int slot = e.getSlot();
        boolean shift = e.isShiftClick();
        Bukkit.getScheduler().runTask(this.core(), () -> {
            if (menu.list) {
                if (slot == 53) {
                    this.openEditor(p);
                } else if (shift && slot < menu.names.size()) {
                    this.delete(menu.names.get(slot));
                    this.openList(p);
                }
                return;
            }
            Draft d = this.drafts.computeIfAbsent(p.getUniqueId(), id -> new Draft());
            switch (slot) {
                case 10: {
                    this.ask(p, Input.NAME, "Wpisz na czacie nazwe komendy, np. dzien");
                    break;
                }
                case 12: {
                    this.ask(p, Input.ACTION, "Wpisz komende do wykonania, np. time set day");
                    break;
                }
                case 14: {
                    d.console = !d.console;
                    this.openEditor(p);
                    break;
                }
                case 16: {
                    this.save(p, d);
                    break;
                }
                case 22: {
                    this.openList(p);
                    break;
                }
            }
        });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Menu) {
            e.setCancelled(true);
        }
    }

    private void ask(Player p, Input input, String message) {
        this.waiting.put(p.getUniqueId(), input);
        p.closeInventory();
        p.sendMessage((Component)Component.text((String)(message + " (lub: anuluj)"), (TextColor)NamedTextColor.AQUA));
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        Player p = e.getPlayer();
        Input input = this.waiting.remove(p.getUniqueId());
        if (input == null) {
            return;
        }
        e.setCancelled(true);
        String msg = PlainTextComponentSerializer.plainText().serialize(e.message());
        Bukkit.getScheduler().runTask(this.core(), () -> this.accept(p, input, msg));
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void onTypedCommand(PlayerCommandPreprocessEvent e) {
        Input input = this.waiting.remove(e.getPlayer().getUniqueId());
        if (input == null) {
            return;
        }
        e.setCancelled(true);
        this.accept(e.getPlayer(), input, e.getMessage());
    }

    private void accept(Player p, Input input, String msg) {
        if (!p.hasPermission(ADMIN)) {
            return;
        }
        String value = msg.trim().replaceFirst("^/", "");
        Draft d = this.drafts.computeIfAbsent(p.getUniqueId(), id -> new Draft());
        if (!value.equalsIgnoreCase("anuluj") && !value.isEmpty()) {
            if (input == Input.ACTION) {
                d.action = value;
            } else if (value.toLowerCase(Locale.ROOT).matches("[a-z0-9_-]{1,32}")) {
                d.name = value.toLowerCase(Locale.ROOT);
            } else {
                p.sendMessage((Component)Component.text((String)"Nazwa: tylko a-z, 0-9, _ i -, bez spacji.", (TextColor)NamedTextColor.RED));
            }
        }
        this.openEditor(p);
    }

    private void save(Player p, Draft d) {
        if (d.name == null || d.action == null) {
            p.sendMessage((Component)Component.text((String)"Ustaw nazwe i dzialanie komendy.", (TextColor)NamedTextColor.RED));
            return;
        }
        if (!this.register(d)) {
            p.sendMessage((Component)Component.text((String)"Taka komenda juz istnieje.", (TextColor)NamedTextColor.RED));
            return;
        }
        this.saved.put(d.name, d);
        this.getConfig().set("commands." + d.name + ".action", (Object)d.action);
        this.getConfig().set("commands." + d.name + ".console", (Object)d.console);
        this.saveConfig();
        this.drafts.remove(p.getUniqueId());
        p.closeInventory();
        p.sendMessage((Component)Component.text((String)("Dodano komende /" + d.name), (TextColor)NamedTextColor.GREEN));
    }

    private void delete(String name) {
        this.unregister(name);
        this.saved.remove(name);
        this.getConfig().set("commands." + name, null);
        this.saveConfig();
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        this.waiting.remove(e.getPlayer().getUniqueId());
        this.drafts.remove(e.getPlayer().getUniqueId());
    }

    private static class Draft {
        String name;
        String action;
        boolean console;

        private Draft() {
        }
    }

    private static class Menu
    implements InventoryHolder {
        final boolean list;
        final List<String> names = new ArrayList<String>();
        Inventory inventory;

        Menu(boolean list) {
            this.list = list;
        }

        public Inventory getInventory() {
            return this.inventory;
        }
    }

    private static enum Input {
        NAME,
        ACTION;

    }
}

