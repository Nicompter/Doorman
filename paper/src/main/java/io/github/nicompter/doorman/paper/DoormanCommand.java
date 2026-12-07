package io.github.nicompter.doorman.paper;

import io.github.nicompter.doorman.core.DoormanService;
import io.github.nicompter.doorman.core.Results.ReviewResult;
import io.github.nicompter.doorman.core.model.AccessRequest;
import io.github.nicompter.doorman.core.model.Member;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.stream.Collectors;

/** /doorman for moderators in game and in the console. */
final class DoormanCommand implements TabExecutor {

    private static final List<String> SUBCOMMANDS = List.of("pending", "approve", "deny", "revoke", "info", "reload", "help");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneId.systemDefault());

    private final DoormanPlugin plugin;

    DoormanCommand(DoormanPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        YamlTexts texts = plugin.texts();
        DoormanService service = plugin.service();
        String reviewer = sender instanceof Player p ? "Minecraft: " + p.getName() : "Console";

        switch (sub) {
            case "pending" -> async(sender, () -> {
                List<AccessRequest> pending = service.pendingRequests(20);
                if (pending.isEmpty()) {
                    return texts.component("command.pending-none");
                }
                Component out = texts.component("command.pending-header", Map.of("count", Integer.toString(pending.size())));
                for (AccessRequest r : pending) {
                    out = out.appendNewline().append(texts.component("command.pending-entry", Map.of(
                            "id", Long.toString(r.id()),
                            "player", r.playerName(),
                            "discord", r.discordId() == null ? "-" : r.discordId(),
                            "age", age(r.updatedAt()))));
                }
                return out;
            });
            case "approve" -> {
                if (args.length < 2) return usage(sender);
                String name = args[1];
                async(sender, () -> review(service.approveByName(name, reviewer), name));
            }
            case "deny" -> {
                if (args.length < 2) return usage(sender);
                String name = args[1];
                String reason = args.length > 2 ? String.join(" ", Arrays.copyOfRange(args, 2, args.length)) : null;
                async(sender, () -> review(service.denyByName(name, reviewer, reason), name));
            }
            case "revoke" -> {
                if (args.length < 2) return usage(sender);
                String name = args[1];
                async(sender, () -> service.revokeByName(name, reviewer, "revoked by command")
                        .map(m -> texts.component("command.revoked", Map.of("player", m.playerName())))
                        .orElseGet(() -> texts.component("command.not-member", Map.of("player", name))));
            }
            case "info" -> {
                if (args.length < 2) return usage(sender);
                String name = args[1];
                async(sender, () -> info(service, name));
            }
            case "reload" -> {
                plugin.reloadSettings();
                sender.sendMessage(texts.component("command.reloaded"));
            }
            default -> usage(sender);
        }
        return true;
    }

    private Component review(ReviewResult result, String name) {
        YamlTexts texts = plugin.texts();
        return switch (result) {
            case ReviewResult.Approved a -> texts.component("command.approved", Map.of("player", a.request().playerName()));
            case ReviewResult.Denied d -> texts.component("command.denied", Map.of("player", d.request().playerName()));
            case ReviewResult.NotFound n -> texts.component("command.not-found", Map.of("player", name));
            case ReviewResult.NotOpen o -> texts.component("command.already-decided", Map.of(
                    "player", o.request().playerName(), "status", o.request().status().name().toLowerCase(Locale.ROOT)));
        };
    }

    private Component info(DoormanService service, String name) {
        YamlTexts texts = plugin.texts();
        Optional<Member> member = service.findMemberByName(name);
        if (member.isPresent()) {
            Member m = member.get();
            return texts.component("command.info-member", Map.of(
                    "player", m.playerName(),
                    "date", DATE.format(m.approvedAt()),
                    "by", m.approvedBy() == null ? "-" : m.approvedBy(),
                    "discord", m.discordId() == null ? "-" : m.discordId()));
        }
        return service.findOpenRequestByName(name)
                .map(r -> texts.component("command.info-request", Map.of(
                        "player", r.playerName(),
                        "id", Long.toString(r.id()),
                        "status", r.status().name().toLowerCase(Locale.ROOT),
                        "code", r.code())))
                .orElseGet(() -> texts.component("command.info-none", Map.of("player", name)));
    }

    private boolean usage(CommandSender sender) {
        sender.sendMessage(plugin.texts().component("command.usage", Map.of("version", plugin.getPluginMeta().getVersion())));
        return true;
    }

    /** Database work happens off the main thread; the answer is sent when it is done. */
    private void async(CommandSender sender, Supplier<Component> work) {
        plugin.executor().execute(() -> {
            Component reply;
            try {
                reply = work.get();
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "/doorman failed", e);
                reply = plugin.texts().component("command.error");
            }
            sender.sendMessage(reply);
        });
    }

    private static String age(Instant since) {
        Duration d = Duration.between(since, Instant.now());
        if (d.toDays() > 0) return d.toDays() + "d";
        if (d.toHours() > 0) return d.toHours() + "h";
        return Math.max(1, d.toMinutes()) + "m";
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(SUBCOMMANDS, args[0]);
        }
        if (args.length == 2 && List.of("approve", "deny", "revoke", "info").contains(args[0].toLowerCase(Locale.ROOT))) {
            return filter(plugin.getServer().getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(p)).collect(Collectors.toList());
    }
}
