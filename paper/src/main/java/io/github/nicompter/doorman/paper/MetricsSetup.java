package io.github.nicompter.doorman.paper;

import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;

/**
 * Anonymous usage statistics via bStats (https://bstats.org/plugin/bukkit/Doorman).
 * Server owners can turn this off in plugins/bStats/config.yml or with metrics: false in Doorman's config.
 */
final class MetricsSetup {

    /** The plugin's id on bStats.org. 0 means "not registered yet": then nothing is sent. */
    static final int BSTATS_ID = 0;

    private MetricsSetup() {}

    static Metrics start(DoormanPlugin plugin) {
        if (BSTATS_ID <= 0 || !plugin.getConfig().getBoolean("metrics", true)) {
            return null;
        }
        Metrics metrics = new Metrics(plugin, BSTATS_ID);
        metrics.addCustomChart(new SimplePie("storage_type", () -> plugin.settings().storage().mysql() ? "MySQL/MariaDB" : "SQLite"));
        metrics.addCustomChart(new SimplePie("discord_enabled", () -> plugin.discordRunning() ? "Yes" : "No"));
        metrics.addCustomChart(new SimplePie("language", () -> plugin.settings().language()));
        metrics.addCustomChart(new SimplePie("application_questions",
                () -> Integer.toString(plugin.settings().discord().questions().size())));
        metrics.addCustomChart(new SimplePie("max_accounts_per_discord", () -> {
            int max = plugin.settings().access().maxAccountsPerDiscord();
            return max == 0 ? "No limit" : Integer.toString(max);
        }));
        metrics.addCustomChart(new SimplePie("remove_on_leave", () -> plugin.settings().discord().removeOnLeave() ? "Yes" : "No"));
        return metrics;
    }
}
