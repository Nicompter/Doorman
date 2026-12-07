package io.github.nicompter.doorman.paper;

import io.github.nicompter.doorman.core.Texts;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

/**
 * Texts from plugins/Doorman/lang/&lt;language&gt;.yml. Keys missing there fall back to the
 * built-in file, so new texts in an update work without editing anything.
 */
final class YamlTexts implements Texts {

    static final String[] BUNDLED = {"en", "de"};

    private final YamlConfiguration yaml;

    private YamlTexts(YamlConfiguration yaml) {
        this.yaml = yaml;
    }

    static YamlTexts load(JavaPlugin plugin, String language) {
        for (String lang : BUNDLED) {
            if (!new File(plugin.getDataFolder(), "lang/" + lang + ".yml").exists()) {
                plugin.saveResource("lang/" + lang + ".yml", false);
            }
        }
        File file = new File(plugin.getDataFolder(), "lang/" + language + ".yml");
        if (!file.exists()) {
            plugin.getLogger().warning("Language file lang/" + language + ".yml not found, using English.");
            file = new File(plugin.getDataFolder(), "lang/en.yml");
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        String fallback = new File(plugin.getDataFolder(), "lang/" + language + ".yml").exists() ? language : "en";
        try (InputStream in = plugin.getResource("lang/" + fallback + ".yml")) {
            if (in != null) {
                yaml.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
            }
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Could not read built-in texts", e);
        }
        return new YamlTexts(yaml);
    }

    @Override
    public String raw(String key) {
        return yaml.getString(key);
    }

    /** A MiniMessage text with placeholder values escaped, so names and reasons cannot inject formatting. */
    Component component(String key, Map<String, String> placeholders) {
        Map<String, String> escaped = new HashMap<>();
        placeholders.forEach((k, v) -> escaped.put(k, MiniMessage.miniMessage().escapeTags(v == null ? "" : v)));
        return MiniMessage.miniMessage().deserialize(get(key, escaped));
    }

    Component component(String key) {
        return component(key, Map.of());
    }
}
