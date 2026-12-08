package io.github.nicompter.doorman.discord;

import io.github.nicompter.doorman.core.Texts;
import io.github.nicompter.doorman.core.model.AccessRequest;
import io.github.nicompter.doorman.core.model.Member;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.MessageEmbed;

import java.awt.Color;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** The direct messages applicants get after a decision, as embeds in the server's look. */
final class DirectMessages {

    private static final Color APPROVED = new Color(0x3BA55D);
    private static final Color DENIED = new Color(0xED4245);
    private static final Color REVOKED = new Color(0x4F545C);

    private final Texts texts;
    private final String serverAddress;

    DirectMessages(Texts texts, String serverAddress) {
        this.texts = texts;
        this.serverAddress = serverAddress == null ? "" : serverAddress.strip();
    }

    MessageEmbed approved(AccessRequest request, Guild guild) {
        Map<String, String> p = placeholders(request.playerName(), guild);
        EmbedBuilder eb = base(guild, request.playerUuid(), APPROVED)
                .setTitle(texts.get("discord.dm.approved-title", p))
                .setDescription(texts.get("discord.dm.approved", p))
                .addField(texts.get("discord.dm.field-player"), request.playerName(), true);
        if (!serverAddress.isEmpty()) {
            eb.addField(texts.get("discord.dm.field-address"), "`" + serverAddress + "`", true);
        }
        return eb.build();
    }

    MessageEmbed denied(AccessRequest request, Guild guild) {
        Map<String, String> p = placeholders(request.playerName(), guild);
        String reason = request.reason() == null ? texts.get("discord.dm.no-reason") : request.reason();
        return base(guild, request.playerUuid(), DENIED)
                .setTitle(texts.get("discord.dm.denied-title", p))
                .setDescription(texts.get("discord.dm.denied", p))
                .addField(texts.get("discord.dm.field-reason"), clip(reason), false)
                .build();
    }

    MessageEmbed revoked(Member member, Guild guild) {
        Map<String, String> p = placeholders(member.playerName(), guild);
        return base(guild, member.playerUuid(), REVOKED)
                .setTitle(texts.get("discord.dm.revoked-title", p))
                .setDescription(texts.get("discord.dm.revoked", p))
                .build();
    }

    private EmbedBuilder base(Guild guild, UUID playerUuid, Color color) {
        EmbedBuilder eb = new EmbedBuilder()
                .setColor(color)
                .setThumbnail("https://mc-heads.net/head/" + playerUuid + "/128")
                .setTimestamp(Instant.now());
        if (guild != null) {
            eb.setFooter(guild.getName(), guild.getIconUrl());
        }
        return eb;
    }

    private Map<String, String> placeholders(String player, Guild guild) {
        return Map.of(
                "player", player,
                "server", guild == null ? "" : guild.getName(),
                "address", serverAddress);
    }

    private static String clip(String s) {
        return s.length() <= MessageEmbed.VALUE_MAX_LENGTH ? s : s.substring(0, MessageEmbed.VALUE_MAX_LENGTH - 1) + "…";
    }
}
