package io.github.nicompter.doorman.core.model;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * A player's request to be let in.
 *
 * @param id              database id
 * @param code            the short code the player types into Discord
 * @param playerUuid      Minecraft account
 * @param playerName      Minecraft name at the time of the request
 * @param discordId       Discord user id once the player applied, otherwise {@code null}
 * @param status          current state
 * @param answers         answers to the configured questions, keyed by question id
 * @param createdAt       when the code was issued
 * @param updatedAt       last change
 * @param reviewer        who approved or denied it, otherwise {@code null}
 * @param reason          reason given on denial, otherwise {@code null}
 * @param reviewMessageId id of the Discord review message, otherwise {@code null}
 */
public record AccessRequest(
        long id,
        String code,
        UUID playerUuid,
        String playerName,
        String discordId,
        RequestStatus status,
        Map<String, String> answers,
        Instant createdAt,
        Instant updatedAt,
        String reviewer,
        String reason,
        String reviewMessageId
) {
    public AccessRequest {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(playerUuid, "playerUuid");
        Objects.requireNonNull(playerName, "playerName");
        Objects.requireNonNull(status, "status");
        answers = answers == null ? Map.of() : Map.copyOf(answers);
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }

    public AccessRequest withStatus(RequestStatus newStatus, Instant at) {
        return new AccessRequest(id, code, playerUuid, playerName, discordId, newStatus, answers, createdAt, at, reviewer, reason, reviewMessageId);
    }

    public AccessRequest withApplication(String newDiscordId, Map<String, String> newAnswers, Instant at) {
        return new AccessRequest(id, code, playerUuid, playerName, newDiscordId, RequestStatus.SUBMITTED, newAnswers, createdAt, at, reviewer, reason, reviewMessageId);
    }

    public AccessRequest withDecision(RequestStatus decision, String newReviewer, String newReason, Instant at) {
        return new AccessRequest(id, code, playerUuid, playerName, discordId, decision, answers, createdAt, at, newReviewer, newReason, reviewMessageId);
    }

    public AccessRequest withReviewMessageId(String messageId) {
        return new AccessRequest(id, code, playerUuid, playerName, discordId, status, answers, createdAt, updatedAt, reviewer, reason, messageId);
    }
}
