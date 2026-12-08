package io.github.nicompter.doorman.paper;

import io.github.nicompter.doorman.core.AccessSettings;
import io.github.nicompter.doorman.discord.DiscordSettings;
import io.github.nicompter.doorman.discord.Question;
import org.bukkit.configuration.file.FileConfiguration;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** config.yml, read into typed values. */
record PluginSettings(
        String language,
        AccessSettings access,
        boolean allowOperators,
        boolean respectVanillaWhitelist,
        boolean syncVanillaWhitelist,
        boolean allowOnError,
        boolean discordEnabled,
        String inviteLink,
        DiscordSettings discord,
        Storage storage
) {

    record Storage(String type, String tablePrefix, String host, int port, String database, String username, String password, int poolSize) {
        boolean mysql() {
            return type.equals("mysql") || type.equals("mariadb");
        }
    }

    static PluginSettings load(FileConfiguration c) {
        String language = c.getString("language", "en").strip().toLowerCase(Locale.ROOT);

        AccessSettings access = new AccessSettings(
                c.getInt("access.code-length", 6),
                Duration.ofMinutes(Math.max(1, c.getInt("access.code-valid-minutes", 30))),
                Math.max(0, c.getInt("access.max-accounts-per-discord", 1)));

        String token = c.getString("discord.token", "");
        String envToken = System.getenv("DOORMAN_DISCORD_TOKEN");
        if ((token == null || token.isBlank()) && envToken != null) {
            token = envToken;
        }
        DiscordSettings discord = new DiscordSettings(
                token,
                idString(c, "discord.guild-id"),
                idString(c, "discord.review-channel-id"),
                new HashSet<>(c.getStringList("discord.reviewer-role-ids")),
                idString(c, "discord.member-role-id"),
                c.getBoolean("discord.remove-on-leave", true),
                c.getBoolean("discord.dm-applicant", true),
                questions(c),
                c.getString("discord.server-address", ""));

        Storage storage = new Storage(
                c.getString("storage.type", "sqlite").strip().toLowerCase(Locale.ROOT),
                c.getString("storage.table-prefix", "doorman_"),
                c.getString("storage.mysql.host", "localhost"),
                c.getInt("storage.mysql.port", 3306),
                c.getString("storage.mysql.database", "minecraft"),
                c.getString("storage.mysql.username", "root"),
                c.getString("storage.mysql.password", ""),
                Math.max(1, c.getInt("storage.mysql.pool-size", 4)));

        return new PluginSettings(language, access,
                c.getBoolean("access.allow-operators", true),
                c.getBoolean("access.respect-vanilla-whitelist", true),
                c.getBoolean("access.sync-vanilla-whitelist", true),
                c.getBoolean("access.allow-on-error", false),
                c.getBoolean("discord.enabled", true),
                c.getString("discord.invite-link", ""),
                discord, storage);
    }

    /** Discord ids are long numbers; YAML may read an unquoted one as a number. */
    private static String idString(FileConfiguration c, String path) {
        Object raw = c.get(path);
        return raw == null ? "" : raw.toString().strip();
    }

    private static List<Question> questions(FileConfiguration c) {
        List<Question> out = new ArrayList<>();
        for (Map<?, ?> raw : c.getMapList("discord.questions")) {
            String id = String.valueOf(raw.get("id"));
            String label = String.valueOf(raw.get("label"));
            Object placeholder = raw.get("placeholder");
            boolean paragraph = "paragraph".equalsIgnoreCase(String.valueOf(raw.get("style")));
            Object required = raw.get("required");
            Object maxLength = raw.get("max-length");
            out.add(new Question(id, label, placeholder == null ? "" : placeholder.toString(), paragraph,
                    required == null || Boolean.parseBoolean(required.toString()),
                    maxLength instanceof Number n ? n.intValue() : (paragraph ? 1000 : 100)));
        }
        return out;
    }

}
