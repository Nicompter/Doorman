package io.github.nicompter.doorman.discord;

import io.github.nicompter.doorman.core.Texts;
import io.github.nicompter.doorman.core.model.AccessRequest;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.MessageEmbed;

import java.awt.Color;
import java.util.List;
import java.util.Map;

/** Builds the review message moderators see in the review channel. */
final class ReviewMessages {

    static final String APPROVE_PREFIX = "doorman:approve:";
    static final String DENY_PREFIX = "doorman:deny:";

    private static final Color PENDING = new Color(0xF2B33D);
    private static final Color APPROVED = new Color(0x3BA55D);
    private static final Color DENIED = new Color(0xED4245);

    private final Texts texts;
    private final List<Question> questions;

    ReviewMessages(Texts texts, List<Question> questions) {
        this.texts = texts;
        this.questions = questions;
    }

    MessageEmbed pending(AccessRequest r) {
        return base(r).setColor(PENDING)
                .addField(texts.get("discord.review.status"), texts.get("discord.review.status-pending"), false)
                .build();
    }

    MessageEmbed decided(AccessRequest r, boolean approved) {
        EmbedBuilder eb = base(r).setColor(approved ? APPROVED : DENIED);
        String status = texts.get(approved ? "discord.review.status-approved" : "discord.review.status-denied",
                Map.of("reviewer", r.reviewer() == null ? "?" : r.reviewer()));
        eb.addField(texts.get("discord.review.status"), status, false);
        if (!approved && r.reason() != null) {
            eb.addField(texts.get("discord.review.reason"), clip(r.reason(), MessageEmbed.VALUE_MAX_LENGTH), false);
        }
        return eb.build();
    }

    ActionRow buttons(AccessRequest r) {
        return ActionRow.of(
                Button.success(APPROVE_PREFIX + r.id(), texts.get("discord.review.button-approve")),
                Button.danger(DENY_PREFIX + r.id(), texts.get("discord.review.button-deny")));
    }

    private EmbedBuilder base(AccessRequest r) {
        EmbedBuilder eb = new EmbedBuilder()
                .setTitle(texts.get("discord.review.title", Map.of("player", r.playerName())))
                .setThumbnail("https://mc-heads.net/avatar/" + r.playerUuid() + "/64")
                .addField(texts.get("discord.review.player"), r.playerName() + "\n`" + r.playerUuid() + "`", true)
                .addField(texts.get("discord.review.discord"), r.discordId() == null ? "-" : "<@" + r.discordId() + ">", true)
                .setFooter(texts.get("discord.review.footer", Map.of("id", Long.toString(r.id()), "code", r.code())))
                .setTimestamp(r.createdAt());
        for (Question q : questions) {
            String answer = r.answers().get(q.id());
            if (answer != null && !answer.isBlank()) {
                eb.addField(clip(q.label(), MessageEmbed.TITLE_MAX_LENGTH), clip(answer, MessageEmbed.VALUE_MAX_LENGTH), false);
            }
        }
        return eb;
    }

    private static String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
