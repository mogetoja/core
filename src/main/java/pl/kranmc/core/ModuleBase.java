package pl.kranmc.core;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Baza dla modulow KranMC Core. Daje modulowi to samo API co JavaPlugin
 * (getConfig, getDataFolder, getCommand...), ale kazdy modul ma wlasny folder
 * i wlasny config w plugins/KranMCCore/&lt;modul&gt;/.
 */
public abstract class ModuleBase {

    private KranMCCore core;
    private String id;
    private String displayName;
    private File dataFolder;
    private YamlConfiguration config;
    private boolean enabled;

    final void init(KranMCCore core, String id, String displayName, File dataFolder) {
        this.core = core;
        this.id = id;
        this.displayName = displayName;
        this.dataFolder = dataFolder;
    }

    final void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** Glowny plugin (do rejestracji eventow, schedulera, NamespacedKey itp.). */
    public final KranMCCore core() {
        return core;
    }

    public final String getModuleId() {
        return id;
    }

    public final String getName() {
        return displayName;
    }

    public final boolean isEnabled() {
        return enabled;
    }

    public final File getDataFolder() {
        return dataFolder;
    }

    public final Server getServer() {
        return core.getServer();
    }

    public final Logger getLogger() {
        return core.getLogger();
    }

    public final PluginCommand getCommand(String name) {
        return core.getCommand(name);
    }

    public void onEnable() {
    }

    public void onDisable() {
    }

    // ---- zasoby i config ----

    public final InputStream getResource(String name) {
        return KranMCCore.class.getClassLoader().getResourceAsStream("modules/" + id + "/" + name);
    }

    public final void saveResource(String name, boolean replace) {
        File out = new File(dataFolder, name);
        if (out.exists() && !replace) {
            return;
        }
        try (InputStream in = getResource(name)) {
            if (in == null) {
                throw new IllegalArgumentException("Brak zasobu '" + name + "' w module " + id);
            }
            File parent = out.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            Files.copy(in, out.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            getLogger().severe("[" + displayName + "] Nie udalo sie zapisac " + name + ": " + e.getMessage());
        }
    }

    public final void saveDefaultConfig() {
        if (!new File(dataFolder, "config.yml").exists() && getResource("config.yml") != null) {
            saveResource("config.yml", false);
        }
    }

    public final FileConfiguration getConfig() {
        if (config == null) {
            reloadConfig();
        }
        return config;
    }

    public final void reloadConfig() {
        File file = new File(dataFolder, "config.yml");
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        InputStream def = getResource("config.yml");
        if (def != null) {
            cfg.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(def, StandardCharsets.UTF_8)));
        }
        config = cfg;
    }

    public final void saveConfig() {
        try {
            dataFolder.mkdirs();
            getConfig().save(new File(dataFolder, "config.yml"));
        } catch (IOException e) {
            getLogger().severe("[" + displayName + "] Nie udalo sie zapisac config.yml: " + e.getMessage());
        }
    }
}
