package io.github.nicompter.doorman.discord;

import io.github.nicompter.doorman.core.DoormanService;
import io.github.nicompter.doorman.core.Texts;
import io.github.nicompter.doorman.core.event.DoormanEvent;
import io.github.nicompter.doorman.core.model.AccessRequest;
import io.github.nicompter.doorman.core.model.Member;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.UserSnowflake;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.requests.GatewayIntent;

import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The Discord side of Doorman: the /apply command, the review channel and the follow-ups
 * (direct messages, member role). It only talks to {@link DoormanService} and listens to its events.
 */
public final class DiscordBot {

    private final DiscordSettings settings;
    private final DoormanService service;
    private final Texts texts;
    private final Executor executor;
    private final Logger logger;
    private final ReviewMessages reviews;
    private final List<Runnable> unsubscribe = new ArrayList<>();
    private volatile JDA jda;

    public DiscordBot(DiscordSettings settings, DoormanService service, Texts texts, Executor executor, Logger logger) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.service = Objects.requireNonNull(service, "service");
        this.texts = Objects.requireNonNull(texts, "texts");
        this.executor = Objects.requireNonNull(executor, "executor");
        this.logger = Objects.requireNonNull(logger, "logger");
        this.reviews = new ReviewMessages(texts, settings.questions());
    }

    /** Connects to Discord. Returns at once; the connection is made in the background. */
    public void start() {
        List<String> missing = settings.missing();
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Discord is not configured yet, missing: " + String.join(", ", missing));
        }
        InteractionListener listener = new InteractionListener(this, settings, service, texts, executor, logger);
        // GUILD_MEMBERS is a privileged intent: it must be switched on in the developer portal.
        // It is needed to notice members leaving the server.
        EnumSet<GatewayIntent> intents = settings.removeOnLeave() ? EnumSet.of(GatewayIntent.GUILD_MEMBERS) : EnumSet.noneOf(GatewayIntent.class);
        jda = JDABuilder.createLight(settings.token(), intents)
                .addEventListeners(listener)
                .build();

        unsubscribe.add(service.events().subscribe(DoormanEvent.RequestSubmitted.class, e -> postReview(e.request())));
        unsubscribe.add(service.events().subscribe(DoormanEvent.RequestApproved.class, e -> onApproved(e.request(), e.member())));
        unsubscribe.add(service.events().subscribe(DoormanEvent.RequestDenied.class, e -> onDenied(e.request())));
        unsubscribe.add(service.events().subscribe(DoormanEvent.MemberRevoked.class, e -> onRevoked(e.member(), e.by())));
    }

    public void stop() {
        unsubscribe.forEach(Runnable::run);
        unsubscribe.clear();
        JDA current = jda;
        jda = null;
        if (current == null) {
            return;
        }
        current.shutdown();
        try {
            if (!current.awaitShutdown(Duration.ofSeconds(5))) {
                current.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            current.shutdownNow();
        }
    }

    public boolean isConnected() {
        JDA current = jda;
        return current != null && current.getStatus() == JDA.Status.CONNECTED;
    }

    // ---- reacting to Doorman events ------------------------------------------------------

    private void postReview(AccessRequest request) {
        TextChannel channel = reviewChannel();
        if (channel == null) {
            logger.warning("Review channel " + settings.reviewChannelId() + " not found; is the bot in that server and can it see the channel?");
            return;
        }
        channel.sendMessageEmbeds(reviews.pending(request))
                .setComponents(reviews.buttons(request))
                .queue(message -> executor.execute(() -> service.setReviewMessageId(request.id(), message.getId())),
                        error -> logger.log(Level.WARNING, "Could not post application of " + request.playerName(), error));
    }

    private void onApproved(AccessRequest request, Member member) {
        updateReview(request, true);
        Guild guild = guild();
        if (guild != null && member.discordId() != null && !settings.memberRoleId().isEmpty()) {
            Role role = guild.getRoleById(settings.memberRoleId());
            if (role != null) {
                guild.addRoleToMember(UserSnowflake.fromId(member.discordId()), role)
                        .queue(null, error -> logger.log(Level.WARNING, "Could not give member role to " + member.playerName(), error));
            } else {
                logger.warning("Member role " + settings.memberRoleId() + " not found");
            }
        }
        dm(request.discordId(), texts.get("discord.dm.approved", Map.of("player", request.playerName())));
    }

    private void onDenied(AccessRequest request) {
        updateReview(request, false);
        String reason = request.reason() == null ? texts.get("discord.dm.no-reason") : request.reason();
        dm(request.discordId(), texts.get("discord.dm.denied", Map.of("player", request.playerName(), "reason", reason)));
    }

    private void onRevoked(Member member, String by) {
        if (member.discordId() == null) {
            return;
        }
        Guild guild = guild();
        if (guild != null && !settings.memberRoleId().isEmpty()) {
            Role role = guild.getRoleById(settings.memberRoleId());
            if (role != null) {
                guild.removeRoleFromMember(UserSnowflake.fromId(member.discordId()), role).queue(null, error -> { });
            }
        }
        if (!InteractionListener.LEFT_DISCORD.equals(by)) {
            dm(member.discordId(), texts.get("discord.dm.revoked", Map.of("player", member.playerName())));
        }
    }

    private void updateReview(AccessRequest request, boolean approved) {
        TextChannel channel = reviewChannel();
        if (channel == null || request.reviewMessageId() == null) {
            return;
        }
        channel.retrieveMessageById(request.reviewMessageId())
                .flatMap(message -> message.editMessageEmbeds(reviews.decided(request, approved)).setComponents())
                .queue(null, error -> logger.log(Level.FINE, "Review message of request " + request.id() + " is gone", error));
    }

    private void dm(String discordId, String text) {
        JDA current = jda;
        if (current == null || discordId == null || !settings.dmApplicant()) {
            return;
        }
        current.retrieveUserById(discordId)
                .flatMap(user -> user.openPrivateChannel())
                .flatMap(channel -> channel.sendMessage(text))
                // Users can block DMs from server members; that is fine.
                .queue(null, error -> logger.log(Level.FINE, "Could not DM " + discordId, error));
    }

    // ---- lookups -------------------------------------------------------------------------

    Guild guild() {
        JDA current = jda;
        return current == null ? null : current.getGuildById(settings.guildId());
    }

    private TextChannel reviewChannel() {
        JDA current = jda;
        return current == null ? null : current.getTextChannelById(settings.reviewChannelId());
    }
}
