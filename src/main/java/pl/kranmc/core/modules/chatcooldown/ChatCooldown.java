package pl.kranmc.core.modules.chatcooldown;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.ModuleBase;

public class ChatCooldown
extends ModuleBase
implements Listener {
    private final Map<UUID, Long> lastMessage = new ConcurrentHashMap<UUID, Long>();
    private long cooldownMs;
    private String message;
    private String bypassPermission;

    public void onEnable() {
        this.saveDefaultConfig();
        this.loadSettings();
        this.getServer().getPluginManager().registerEvents((Listener)this, this.core());
        this.getLogger().info("ChatCooldown wlaczony (cooldown: " + (double)this.cooldownMs / 1000.0 + "s)");
    }

    private void loadSettings() {
        this.reloadConfig();
        this.cooldownMs = (long)(this.getConfig().getDouble("cooldown-seconds", 3.0) * 1000.0);
        this.message = this.getConfig().getString("message", "&cPoczekaj jeszcze &e{time}&c sek. przed wyslaniem wiadomosci!");
        this.bypassPermission = this.getConfig().getString("bypass-permission", "krancore.chatcooldown.bypass");
    }

    @EventHandler(priority=EventPriority.LOWEST, ignoreCancelled=true)
    public void onChat(AsyncPlayerChatEvent event) {
        long remaining;
        Player player = event.getPlayer();
        if (player.hasPermission(this.bypassPermission)) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = this.lastMessage.get(player.getUniqueId());
        if (last != null && (remaining = this.cooldownMs - (now - last)) > 0L) {
            event.setCancelled(true);
            double seconds = Math.ceil((double)remaining / 100.0) / 10.0;
            String text = this.message.replace("{time}", String.format(Locale.US, "%.1f", seconds));
            player.sendMessage(ChatColor.translateAlternateColorCodes((char)'&', (String)text));
            return;
        }
        this.lastMessage.put(player.getUniqueId(), now);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.lastMessage.remove(event.getPlayer().getUniqueId());
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("chatcooldown")) {
            if (!sender.hasPermission("krancore.chatcooldown.reload")) {
                sender.sendMessage(String.valueOf(ChatColor.RED) + "Brak uprawnien.");
                return true;
            }
            this.loadSettings();
            sender.sendMessage(String.valueOf(ChatColor.GREEN) + "ChatCooldown: przeladowano konfiguracje.");
            return true;
        }
        return false;
    }
}

