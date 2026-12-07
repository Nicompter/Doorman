package io.github.nicompter.doorman.discord;

import io.github.nicompter.doorman.core.CodeGenerator;
import io.github.nicompter.doorman.core.DoormanService;
import io.github.nicompter.doorman.core.Results.ApplyResult;
import io.github.nicompter.doorman.core.Results.ReviewResult;
import io.github.nicompter.doorman.core.Texts;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.components.label.Label;
import net.dv8tion.jda.api.components.textinput.TextInput;
import net.dv8tion.jda.api.components.textinput.TextInputStyle;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.events.guild.member.GuildMemberRemoveEvent;
import net.dv8tion.jda.api.events.interaction.ModalInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.InteractionHook;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.modals.ModalMapping;
import net.dv8tion.jda.api.modals.Modal;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Handles everything users do in Discord: /apply, the form, and the review buttons. */
final class InteractionListener extends ListenerAdapter {

    static final String LEFT_DISCORD = "discord:left-server";

    private static final String APPLY_MODAL_PREFIX = "doorman:apply:";
    private static final String DENY_MODAL_PREFIX = "doorman:denyreason:";
    private static final String ANSWER_PREFIX = "q_";

    private final DiscordBot bot;
    private final DiscordSettings settings;
    private final DoormanService service;
    private final Texts texts;
    private final Executor executor;
    private final Logger logger;

    InteractionListener(DiscordBot bot, DiscordSettings settings, DoormanService service, Texts texts,
                        Executor executor, Logger logger) {
        this.bot = bot;
        this.settings = settings;
        this.service = service;
        this.texts = texts;
        this.executor = executor;
        this.logger = logger;
    }

    @Override
    public void onReady(ReadyEvent event) {
        Guild guild = bot.guild();
        if (guild == null) {
            logger.severe("The bot is not in the Discord server " + settings.guildId() + ". Invite it with the link from the README.");
            return;
        }
        guild.updateCommands().addCommands(
                Commands.slash("apply", texts.get("discord.command.description"))
                        .addOption(OptionType.STRING, "code", texts.get("discord.command.option-code"), true)
        ).queue(ok -> logger.info("Discord bot ready in " + guild.getName()),
                error -> logger.log(Level.WARNING, "Could not register /apply", error));
    }

    // ---- /apply --------------------------------------------------------------------------

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("apply")) {
            return;
        }
        OptionMapping option = event.getOption("code");
        String code = CodeGenerator.normalize(option == null ? "" : option.getAsString());
        if (code.isEmpty() || code.length() > 12) {
            event.reply(texts.get("discord.apply.unknown-code")).setEphemeral(true).queue();
            return;
        }
        if (settings.questions().isEmpty()) {
            event.deferReply(true).queue();
            submit(event.getHook(), code, event.getUser().getId(), Map.of());
            return;
        }
        Modal.Builder modal = Modal.create(APPLY_MODAL_PREFIX + code, clip(texts.get("discord.form.title"), Modal.MAX_TITLE_LENGTH));
        for (Question q : settings.questions()) {
            TextInput.Builder input = TextInput.create(ANSWER_PREFIX + q.id(), q.paragraph() ? TextInputStyle.PARAGRAPH : TextInputStyle.SHORT)
                    .setRequired(q.required())
                    .setMaxLength(q.maxLength());
            if (!q.placeholder().isEmpty()) {
                input.setPlaceholder(q.placeholder());
            }
            modal.addComponents(Label.of(q.label(), input.build()));
        }
        event.replyModal(modal.build()).queue();
    }

    @Override
    public void onModalInteraction(ModalInteractionEvent event) {
        String id = event.getModalId();
        if (id.startsWith(APPLY_MODAL_PREFIX)) {
            String code = id.substring(APPLY_MODAL_PREFIX.length());
            Map<String, String> answers = new LinkedHashMap<>();
            for (Question q : settings.questions()) {
                ModalMapping value = event.getValue(ANSWER_PREFIX + q.id());
                if (value != null && !value.getAsString().isBlank()) {
                    answers.put(q.id(), value.getAsString().strip());
                }
            }
            event.deferReply(true).queue();
            submit(event.getHook(), code, event.getUser().getId(), answers);
        } else if (id.startsWith(DENY_MODAL_PREFIX)) {
            long requestId = parseId(id.substring(DENY_MODAL_PREFIX.length()));
            if (!isReviewer(event.getMember())) {
                event.reply(texts.get("discord.review.not-allowed")).setEphemeral(true).queue();
                return;
            }
            ModalMapping reason = event.getValue("reason");
            String reviewer = reviewerName(event.getUser().getName());
            event.deferReply(true).queue();
            run(event.getHook(), () -> reviewText(service.deny(requestId, reviewer, reason == null ? null : reason.getAsString())));
        }
    }

    private void submit(InteractionHook hook, String code, String discordId, Map<String, String> answers) {
        run(hook, () -> switch (service.apply(code, discordId, answers)) {
            case ApplyResult.Submitted s -> texts.get("discord.apply.submitted", Map.of("player", s.request().playerName()));
            case ApplyResult.UnknownCode u -> texts.get("discord.apply.unknown-code");
            case ApplyResult.Expired e -> texts.get("discord.apply.expired");
            case ApplyResult.AlreadyUsed a -> texts.get("discord.apply.already-used", Map.of("player", a.request().playerName()));
            case ApplyResult.AccountLimitReached l -> texts.get("discord.apply.account-limit", Map.of("limit", Integer.toString(l.limit())));
            case ApplyResult.AlreadyMember m -> texts.get("discord.apply.already-member", Map.of("player", m.member().playerName()));
        });
    }

    // ---- review buttons ------------------------------------------------------------------

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        String id = event.getComponentId();
        boolean approve = id.startsWith(ReviewMessages.APPROVE_PREFIX);
        boolean deny = id.startsWith(ReviewMessages.DENY_PREFIX);
        if (!approve && !deny) {
            return;
        }
        if (!isReviewer(event.getMember())) {
            event.reply(texts.get("discord.review.not-allowed")).setEphemeral(true).queue();
            return;
        }
        long requestId = parseId(id.substring((approve ? ReviewMessages.APPROVE_PREFIX : ReviewMessages.DENY_PREFIX).length()));
        if (approve) {
            String reviewer = reviewerName(event.getUser().getName());
            event.deferReply(true).queue();
            run(event.getHook(), () -> reviewText(service.approve(requestId, reviewer)));
            return;
        }
        TextInput reason = TextInput.create("reason", TextInputStyle.PARAGRAPH)
                .setRequired(false)
                .setMaxLength(500)
                .setPlaceholder(clip(texts.get("discord.deny.reason-placeholder"), TextInput.MAX_PLACEHOLDER_LENGTH))
                .build();
        event.replyModal(Modal.create(DENY_MODAL_PREFIX + requestId, clip(texts.get("discord.deny.title"), Modal.MAX_TITLE_LENGTH))
                .addComponents(Label.of(clip(texts.get("discord.deny.reason-label"), Label.LABEL_MAX_LENGTH), reason))
                .build()).queue();
    }

    private String reviewText(ReviewResult result) {
        return switch (result) {
            case ReviewResult.Approved a -> texts.get("discord.review.done-approved", Map.of("player", a.request().playerName()));
            case ReviewResult.Denied d -> texts.get("discord.review.done-denied", Map.of("player", d.request().playerName()));
            case ReviewResult.NotFound n -> texts.get("discord.review.not-found");
            case ReviewResult.NotOpen o -> texts.get("discord.review.already-decided",
                    Map.of("player", o.request().playerName(), "status", o.request().status().name().toLowerCase(java.util.Locale.ROOT)));
        };
    }

    // ---- members leaving -----------------------------------------------------------------

    @Override
    public void onGuildMemberRemove(GuildMemberRemoveEvent event) {
        if (!settings.removeOnLeave() || !event.getGuild().getId().equals(settings.guildId())) {
            return;
        }
        String discordId = event.getUser().getId();
        executor.execute(() -> {
            try {
                service.revokeByDiscord(discordId, LEFT_DISCORD, "left the Discord server")
                        .forEach(m -> logger.info(m.playerName() + " lost access: left the Discord server"));
            } catch (RuntimeException e) {
                logger.log(Level.WARNING, "Could not revoke access of Discord user " + discordId, e);
            }
        });
    }

    // ---- helpers -------------------------------------------------------------------------

    private boolean isReviewer(Member member) {
        if (member == null) {
            return false;
        }
        if (member.hasPermission(Permission.MANAGE_SERVER)) {
            return true;
        }
        List<Role> roles = member.getRoles();
        return roles.stream().anyMatch(role -> settings.reviewerRoleIds().contains(role.getId()));
    }

    /** Runs blocking work off the Discord thread and answers the deferred interaction with its text. */
    private void run(InteractionHook hook, Supplier<String> work) {
        executor.execute(() -> {
            String text;
            try {
                text = work.get();
            } catch (RuntimeException e) {
                logger.log(Level.WARNING, "Doorman failed to handle a Discord interaction", e);
                text = texts.get("discord.error");
            }
            hook.sendMessage(text).setEphemeral(true).queue();
        });
    }

    private static String reviewerName(String discordName) {
        return "Discord: " + discordName;
    }

    private static long parseId(String raw) {
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
