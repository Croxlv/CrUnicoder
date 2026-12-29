package unicoder.unicoder.utils;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import unicoder.unicoder.UnicoderPlugin;

public class LangManager {
    private final UnicoderPlugin plugin;
    private FileConfiguration lang;
    private String locale;

    public LangManager(UnicoderPlugin plugin) {
        this.plugin = plugin;
        this.reload();
    }

    public void reload() {
        this.locale = this.plugin.getConfig().getString("locale", "en").toLowerCase().trim();
        this.lang = this.loadLang(this.locale);
    }

    private FileConfiguration loadLang(String locale) {
        String fileName = "lang/" + locale + ".yml";
        File file = new File(this.plugin.getDataFolder(), fileName);
        if (!file.exists()) {
            InputStream is = this.plugin.getResource(fileName);
            if (is != null) {
                file.getParentFile().mkdirs();
                this.plugin.saveResource(fileName, false);
            } else {
                this.plugin.getLogger().warning("Lang file not found for locale '" + locale + "', falling back to 'en'.");
                locale = "en";
                fileName = "lang/en.yml";
                file = new File(this.plugin.getDataFolder(), fileName);
                if (!file.exists()) {
                    InputStream enIs = this.plugin.getResource(fileName);
                    if (enIs != null) {
                        file.getParentFile().mkdirs();
                        this.plugin.saveResource(fileName, false);
                    }
                }
            }
        }

        if (file.exists()) {
            return YamlConfiguration.loadConfiguration(file);
        } else {
            InputStream is = this.plugin.getResource("lang/en.yml");
            return is != null ? YamlConfiguration.loadConfiguration(new InputStreamReader(is, StandardCharsets.UTF_8)) : new YamlConfiguration();
        }
    }

    public String get(String key) {
        return this.get(key, "&cMissing: " + key);
    }

    public String get(String key, String def) {
        String raw = this.lang.getString(key, def);
        return ChatColor.translateAlternateColorCodes('&', raw);
    }

    public String getPrefix() {
        return this.get("prefix", "&4CrUnicoder &8» ");
    }

    public String getLocale() {
        return this.locale;
    }

    public FileConfiguration getRaw() {
        return this.lang;
    }
}
