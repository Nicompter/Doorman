package io.github.nicompter.doorman.paper;

import io.github.nicompter.doorman.core.Results.JoinDecision;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Checks every login before the player is in the world. This runs on Paper's async login thread,
 * so waiting for the database here is fine.
 */
final class JoinListener implements Listener {

    private final DoormanPlugin plugin;

    JoinListener(DoormanPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) {
            return; // banned or refused by another plugin already
        }
        UUID uuid = event.getUniqueId();
        String name = event.getName();
        PluginSettings settings = plugin.settings();
        YamlTexts texts = plugin.texts();

        OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
        if ((settings.allowOperators() && offline.isOp())
                || (settings.respectVanillaWhitelist() && offline.isWhitelisted())) {
            return;
        }

        JoinDecision decision;
        try {
            decision = plugin.service().checkJoin(uuid, name);
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not check access of " + name, e);
            if (!settings.allowOnError()) {
                event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_WHITELIST, texts.component("kick.error"));
            }
            return;
        }

        switch (decision) {
            case JoinDecision.Allowed allowed -> plugin.sync().ensureWhitelisted(uuid);
            case JoinDecision.NeedsApplication needs -> {
                long seconds = Duration.between(Instant.now(), needs.expiresAt()).toSeconds();
                long minutes = Math.max(1, (seconds + 59) / 60); // round up: a fresh 30-minute code shows 30
                event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_WHITELIST, texts.component("kick.needs-application", Map.of(
                        "code", needs.request().code(),
                        "invite", settings.inviteLink(),
                        "minutes", Long.toString(minutes),
                        "player", name)));
            }
            case JoinDecision.PendingReview pending ->
                    event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_WHITELIST, texts.component("kick.pending-review", Map.of("player", name)));
        }
    }
}
