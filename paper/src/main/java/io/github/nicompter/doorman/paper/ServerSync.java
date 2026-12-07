package io.github.nicompter.doorman.paper;

import io.github.nicompter.doorman.core.event.DoormanEvent;
import io.github.nicompter.doorman.core.event.EventBus;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Applies Doorman decisions to the server: keeps the vanilla whitelist in step and kicks
 * players who lose access. Uses the global and entity schedulers, so it works on Folia too.
 */
final class ServerSync {

    private final DoormanPlugin plugin;
    private final List<Runnable> subscriptions = new ArrayList<>();

    ServerSync(DoormanPlugin plugin) {
        this.plugin = plugin;
    }

    void register(EventBus bus) {
        subscriptions.add(bus.subscribe(DoormanEvent.RequestApproved.class, e -> {
            plugin.getLogger().info(e.member().playerName() + " was approved by " + e.member().approvedBy());
            ensureWhitelisted(e.member().playerUuid());
        }));
        subscriptions.add(bus.subscribe(DoormanEvent.RequestDenied.class,
                e -> plugin.getLogger().info("The request of " + e.request().playerName() + " was denied by " + e.request().reviewer())));
        subscriptions.add(bus.subscribe(DoormanEvent.MemberRevoked.class, e -> {
            plugin.getLogger().info(e.member().playerName() + " lost access (" + e.by() + ")");
            removeAccess(e.member().playerUuid());
        }));
    }

    void unregister() {
        subscriptions.forEach(Runnable::run);
        subscriptions.clear();
    }

    /** Adds a member to the vanilla whitelist if syncing is on and they are not on it yet. */
    void ensureWhitelisted(UUID uuid) {
        if (!plugin.settings().syncVanillaWhitelist()) {
            return;
        }
        Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
            OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
            if (!player.isWhitelisted()) {
                player.setWhitelisted(true);
            }
        });
    }

    private void removeAccess(UUID uuid) {
        if (plugin.settings().syncVanillaWhitelist()) {
            Bukkit.getGlobalRegionScheduler().execute(plugin, () -> Bukkit.getOfflinePlayer(uuid).setWhitelisted(false));
        }
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            online.getScheduler().run(plugin, task -> online.kick(plugin.texts().component("kick.revoked")), null);
        }
    }
}
