package pl.kranmc.core.modules.awans;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import pl.kranmc.core.ModuleBase;

public class ListaListener
implements Listener {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder().character('&').hexColors().build();
    private final ModuleBase plugin;

    public ListaListener(ModuleBase plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPing(PaperServerListPingEvent event) {
        int n = event.getNumPlayers();
        event.setVersion("\u00a77" + n + " " + ListaListener.forma(n));
        event.setProtocolVersion(-1);
        String l1 = this.plugin.getConfig().getString("motd.linia1", "");
        String l2 = this.plugin.getConfig().getString("motd.linia2", "");
        event.motd(((TextComponent)LEGACY.deserialize(l1).append((Component)Component.newline())).append((Component)LEGACY.deserialize(l2)));
    }

    private static String forma(int n) {
        if (n == 1) {
            return "\u0262\u0280\u1d00\u1d04\u1d22";
        }
        int last = n % 10;
        int last2 = n % 100;
        if (last >= 2 && last <= 4 && (last2 < 12 || last2 > 14)) {
            return "\u0262\u0280\u1d00\u1d04\u1d22\u1d07";
        }
        return "\u0262\u0280\u1d00\u1d04\u1d22\u028f";
    }
}

