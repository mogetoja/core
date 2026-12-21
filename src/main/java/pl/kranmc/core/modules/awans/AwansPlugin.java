package pl.kranmc.core.modules.awans;

import java.time.Duration;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.event.user.track.UserDemoteEvent;
import net.luckperms.api.event.user.track.UserPromoteEvent;
import net.luckperms.api.model.group.Group;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import pl.kranmc.core.ModuleBase;
import pl.kranmc.core.modules.awans.CommandGuard;
import pl.kranmc.core.modules.awans.ListaListener;
import pl.kranmc.core.modules.awans.RangaCommand;

public class AwansPlugin
extends ModuleBase {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder().character('&').hexColors().build();

    public void onEnable() {
        this.saveDefaultConfig();
        LuckPerms lp = LuckPermsProvider.get();
        lp.getEventBus().subscribe((Object)this, UserPromoteEvent.class, this::onPromote);
        lp.getEventBus().subscribe((Object)this, UserDemoteEvent.class, this::onDemote);
        this.getServer().getPluginManager().registerEvents((Listener)new ListaListener(this), this.core());
        this.getServer().getPluginManager().registerEvents((Listener)new CommandGuard(this), this.core());
        RangaCommand awansuj = new RangaCommand(this, false);
        this.getCommand("awansuj").setExecutor((CommandExecutor)awansuj);
        this.getCommand("awansuj").setTabCompleter((TabCompleter)awansuj);
        RangaCommand degraduj = new RangaCommand(this, true);
        this.getCommand("degraduj").setExecutor((CommandExecutor)degraduj);
        this.getCommand("degraduj").setTabCompleter((TabCompleter)degraduj);
    }

    private void onPromote(UserPromoteEvent event) {
        String groupName = event.getGroupTo().orElse(null);
        if (groupName == null) {
            return;
        }
        this.announcePromotion(String.valueOf(event.getUser().getUsername()), groupName);
    }

    void announcePromotion(String nick, String groupName) {
        TextComponent mainTitle = Component.text((String)"AWANS", (TextColor)NamedTextColor.GREEN, (TextDecoration[])new TextDecoration[]{TextDecoration.BOLD});
        Component subTitle = ((TextComponent)Component.text((String)nick, (TextColor)NamedTextColor.YELLOW).append((Component)Component.text((String)" awansowa\u0142 na rang\u0119 ", (TextColor)NamedTextColor.GRAY))).append(this.rankComponent(groupName));
        this.show((Component)mainTitle, subTitle);
    }

    private void onDemote(UserDemoteEvent event) {
        String nick = String.valueOf(event.getUser().getUsername());
        String groupTo = event.getGroupTo().orElse(null);
        if (groupTo != null) {
            this.announceDemotion(nick, groupTo);
            return;
        }
        String groupFrom = event.getGroupFrom().orElse(null);
        if (groupFrom != null) {
            this.showDemotion(nick, " zosta\u0142 zdegradowany i straci\u0142 rang\u0119 ", groupFrom);
        }
    }

    void announceDemotion(String nick, String groupName) {
        this.showDemotion(nick, " zosta\u0142 zdegradowany na rang\u0119 ", groupName);
    }

    private void showDemotion(String nick, String text, String groupName) {
        TextComponent mainTitle = Component.text((String)"DEGRAD", (TextColor)NamedTextColor.RED, (TextDecoration[])new TextDecoration[]{TextDecoration.BOLD});
        Component subTitle = ((TextComponent)Component.text((String)nick, (TextColor)NamedTextColor.YELLOW).append((Component)Component.text((String)text, (TextColor)NamedTextColor.GRAY))).append(this.rankComponent(groupName));
        this.show((Component)mainTitle, subTitle);
    }

    private Component rankComponent(String groupName) {
        Group group = LuckPermsProvider.get().getGroupManager().getGroup(groupName);
        String prefix = null;
        if (group != null) {
            prefix = group.getCachedData().getMetaData().getPrefix();
        }
        return prefix == null || prefix.isBlank() ? Component.text((String)groupName, (TextColor)NamedTextColor.WHITE) : LEGACY.deserialize(prefix.trim());
    }

    private void show(Component mainTitle, Component subTitle) {
        Title title = Title.title((Component)mainTitle, (Component)subTitle, (Title.Times)Title.Times.times((Duration)Duration.ofMillis(500L), (Duration)Duration.ofSeconds(4L), (Duration)Duration.ofMillis(800L)));
        Bukkit.getScheduler().runTask(this.core(), () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.showTitle(title);
            }
        });
    }
}

