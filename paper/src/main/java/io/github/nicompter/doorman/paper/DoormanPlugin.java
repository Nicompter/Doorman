package io.github.nicompter.doorman.paper;

import com.zaxxer.hikari.HikariDataSource;
import io.github.nicompter.doorman.core.DoormanService;
import io.github.nicompter.doorman.core.event.EventBus;
import io.github.nicompter.doorman.core.storage.JdbcStorage;
import io.github.nicompter.doorman.discord.DiscordBot;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/** Entry point on Paper and Folia. */
public final class DoormanPlugin extends JavaPlugin {

    private volatile PluginSettings settings;
    private volatile YamlTexts texts;
    private ExecutorService executor;
    private HikariDataSource dataSource;
    private DoormanService service;
    private ServerSync sync;
    private DiscordBot bot;
    private org.bstats.bukkit.Metrics metrics;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            settings = PluginSettings.load(getConfig());
        } catch (IllegalArgumentException e) {
            getLogger().severe("config.yml has an error: " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        texts = YamlTexts.load(this, settings.language());
        executor = Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("Doorman-", 0).factory());

        try {
            Database.Opened db = Database.open(settings.storage(), getDataFolder());
            dataSource = db.dataSource();
            JdbcStorage storage = new JdbcStorage(dataSource::getConnection, db.dialect(), settings.storage().tablePrefix());
            storage.init();
            EventBus events = new EventBus(getLogger());
            service = new DoormanService(storage, events, settings.access());
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "Could not open the database. Doorman stays off and keeps nobody out.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        sync = new ServerSync(this);
        sync.register(service.events());
        getServer().getPluginManager().registerEvents(new JoinListener(this), this);
        PluginCommand command = Objects.requireNonNull(getCommand("doorman"), "doorman command missing in plugin.yml");
        DoormanCommand handler = new DoormanCommand(this);
        command.setExecutor(handler);
        command.setTabCompleter(handler);

        startDiscord();
        warnAboutVanillaWhitelist();
        metrics = MetricsSetup.start(this);
    }

    private void startDiscord() {
        if (!settings.discordEnabled()) {
            getLogger().info("Discord is turned off. Approve players with /doorman approve <player>.");
            return;
        }
        List<String> missing = settings.discord().missing();
        if (!missing.isEmpty()) {
            getLogger().warning("Discord is not set up yet. Fill in " + String.join(", ", missing)
                    + " in config.yml and restart. Until then, approve players with /doorman approve <player>.");
            return;
        }
        try {
            bot = new DiscordBot(settings.discord(), service, texts, executor, getLogger());
            bot.start();
        } catch (RuntimeException e) {
            getLogger().log(Level.SEVERE, "Could not start the Discord bot. Check the token in config.yml.", e);
            bot = null;
        }
    }

    private void warnAboutVanillaWhitelist() {
        if (Bukkit.hasWhitelist() && !settings.syncVanillaWhitelist()) {
            getLogger().warning("white-list=true is set in server.properties but sync-vanilla-whitelist is off: "
                    + "approved players would still be kicked by the vanilla whitelist. Turn one of them off.");
        }
    }

    @Override
    public void onDisable() {
        if (metrics != null) {
            metrics.shutdown();
            metrics = null;
        }
        if (bot != null) {
            bot.stop();
            bot = null;
        }
        if (sync != null) {
            sync.unregister();
        }
        if (service != null) {
            service.events().clear();
        }
        if (executor != null) {
            executor.shutdown();
            try {
                executor.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (dataSource != null) {
            dataSource.close();
        }
    }

    /** Reloads config.yml and the texts. Database and Discord changes need a restart. */
    void reloadSettings() {
        reloadConfig();
        PluginSettings fresh = PluginSettings.load(getConfig());
        settings = fresh;
        texts = YamlTexts.load(this, fresh.language());
        service.updateSettings(fresh.access());
    }

    boolean discordRunning() {
        return bot != null;
    }

    PluginSettings settings() {
        return settings;
    }

    YamlTexts texts() {
        return texts;
    }

    DoormanService service() {
        return service;
    }

    ServerSync sync() {
        return sync;
    }

    ExecutorService executor() {
        return executor;
    }
}
