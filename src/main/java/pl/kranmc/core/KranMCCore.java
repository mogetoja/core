package pl.kranmc.core;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * KranMC Core - wszystkie pluginy KranMC w jednym.
 * Kazdy modul mozna wlaczyc/wylaczyc w config.yml (sekcja "moduly").
 */
public final class KranMCCore extends JavaPlugin {

    /** id, klasa glowna, stary folder pluginu (do migracji danych), wymagany plugin ("" = brak) */
    private static final String[][] MODULES = {
        {"komendy", "pl.kranmc.core.modules.komendy.Komendy", "Komendy", ""},
        {"chatcooldown", "pl.kranmc.core.modules.chatcooldown.ChatCooldown", "ChatCooldown", ""},
        {"invsee", "pl.kranmc.core.modules.invsee.InvSeePlugin", "InvSee", ""},
        {"dajitemy", "pl.kranmc.core.modules.dajitemy.DajPlugin", "DajItemy", ""},
        {"betatesty", "pl.kranmc.core.modules.betatesty.BetatestyPlugin", "Betatesty", ""},
        {"addcommand", "pl.kranmc.core.modules.addcommand.AddCommandPlugin", "AddCommand", ""},
        {"sprawdzanie", "pl.kranmc.core.modules.sprawdzanie.SprawdzaniePlugin", "Sprawdzanie", ""},
        {"deathbackup", "pl.kranmc.core.modules.deathbackup.DeathBackupPlugin", "DeathBackup", ""},
        {"awans", "pl.kranmc.core.modules.awans.AwansPlugin", "AwansTitle", "LuckPerms"},
        {"sety", "pl.kranmc.core.modules.sety.SetyModule", "Sety", ""},
        {"eventowki", "pl.kranmc.core.modules.eventowki.EventowkiModule", "Eventowki", ""},
    };

    private final Map<String, ModuleBase> loaded = new LinkedHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        for (String[] def : MODULES) {
            String id = def[0];
            if (!getConfig().getBoolean("moduly." + id, true)) {
                getLogger().info("Modul '" + id + "' jest wylaczony w config.yml.");
                continue;
            }
            if (!def[3].isEmpty() && !getServer().getPluginManager().isPluginEnabled(def[3])) {
                getLogger().warning("Modul '" + id + "' pominiety - wymaga pluginu " + def[3] + ".");
                continue;
            }
            enableModule(def);
        }
        disableUnclaimedCommands();
        getLogger().info("KranMC Core " + getDescription().getVersion() + " wlaczony. Moduly: "
            + (loaded.isEmpty() ? "brak" : String.join(", ", loaded.keySet())));
    }

    @Override
    public void onDisable() {
        List<String> ids = new ArrayList<>(loaded.keySet());
        Collections.reverse(ids);
        for (String id : ids) {
            ModuleBase m = loaded.get(id);
            try {
                m.onDisable();
            } catch (Throwable t) {
                getLogger().severe("Blad przy wylaczaniu modulu '" + id + "': " + t);
            }
            m.setEnabled(false);
        }
        loaded.clear();
    }

    public boolean isModuleLoaded(String id) {
        return loaded.containsKey(id);
    }

    private void enableModule(String[] def) {
        String id = def[0];
        try {
            ModuleBase m = (ModuleBase) Class.forName(def[1]).getDeclaredConstructor().newInstance();
            File folder = new File(getDataFolder(), id);
            migrateOldData(def[2], folder);
            folder.mkdirs();
            m.init(this, id, def[2], folder);
            m.setEnabled(true);
            m.onEnable();
            loaded.put(id, m);
            getLogger().info("Modul '" + id + "' wlaczony.");
        } catch (Throwable t) {
            getLogger().severe("Nie udalo sie wlaczyc modulu '" + id + "': " + t);
            t.printStackTrace();
        }
    }

    /** Jesli istnieje folder starego pluginu (plugins/Nazwa) a nowy jest pusty - kopiuje dane. */
    private void migrateOldData(String oldName, File target) {
        File old = new File(getDataFolder().getParentFile(), oldName);
        if (!old.isDirectory() || target.exists()) {
            return;
        }
        try {
            Path from = old.toPath();
            Path to = target.toPath();
            try (var walk = Files.walk(from)) {
                for (Path p : (Iterable<Path>) walk::iterator) {
                    Path dest = to.resolve(from.relativize(p).toString());
                    if (Files.isDirectory(p)) {
                        Files.createDirectories(dest);
                    } else {
                        Files.copy(p, dest, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            getLogger().info("Skopiowano dane starego pluginu " + oldName + " do " + target.getName() + "/ (stary folder zostal nietkniety).");
        } catch (IOException e) {
            getLogger().warning("Nie udalo sie skopiowac danych " + oldName + ": " + e.getMessage());
        }
    }

    /** Komendy z plugin.yml, ktorych nikt nie przejal (modul wylaczony) dostaja czytelny komunikat. */
    private void disableUnclaimedCommands() {
        CommandExecutor off = new CommandExecutor() {
            @Override
            public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
                sender.sendMessage(ChatColor.RED + "Ta komenda jest niedostepna (modul wylaczony w config.yml KranMCCore).");
                return true;
            }
        };
        for (String name : getDescription().getCommands().keySet()) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null && cmd.getExecutor() == this) {
                cmd.setExecutor(off);
            }
        }
    }
}
