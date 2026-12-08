package io.github.nicompter.doorman.discord;

import java.util.List;
import java.util.Set;

/**
 * Everything the Discord bot needs to know.
 *
 * @param token           bot token from the Discord developer portal
 * @param guildId         the Discord server the bot works in
 * @param reviewChannelId channel where applications are posted for moderators
 * @param reviewerRoleIds roles allowed to approve and deny, in addition to "Manage Server"
 * @param memberRoleId    role given to approved players, empty for none
 * @param removeOnLeave   revoke access when the player leaves the Discord server
 * @param dmApplicant     send the applicant a direct message with the decision
 * @param questions       application form, at most 5 questions (Discord limit)
 * @param serverAddress   Minecraft server address shown in the approval message, empty for none
 */
public record DiscordSettings(
        String token,
        String guildId,
        String reviewChannelId,
        Set<String> reviewerRoleIds,
        String memberRoleId,
        boolean removeOnLeave,
        boolean dmApplicant,
        List<Question> questions,
        String serverAddress
) {
    public static final int MAX_QUESTIONS = 5;

    public DiscordSettings {
        token = token == null ? "" : token.strip();
        guildId = guildId == null ? "" : guildId.strip();
        reviewChannelId = reviewChannelId == null ? "" : reviewChannelId.strip();
        reviewerRoleIds = reviewerRoleIds == null ? Set.of() : Set.copyOf(reviewerRoleIds);
        memberRoleId = memberRoleId == null ? "" : memberRoleId.strip();
        questions = questions == null ? List.of() : List.copyOf(questions);
        serverAddress = serverAddress == null ? "" : serverAddress.strip();
        if (questions.size() > MAX_QUESTIONS) {
            throw new IllegalArgumentException("Discord forms allow at most " + MAX_QUESTIONS + " questions, found " + questions.size());
        }
    }

    /** Lists what is missing before the bot can start; empty when ready. */
    public List<String> missing() {
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        if (token.isEmpty()) out.add("discord.token");
        if (guildId.isEmpty()) out.add("discord.guild-id");
        if (reviewChannelId.isEmpty()) out.add("discord.review-channel-id");
        return out;
    }
}
