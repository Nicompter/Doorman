package io.github.nicompter.doorman.core.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A player who may join.
 *
 * @param playerUuid Minecraft account
 * @param playerName last known Minecraft name
 * @param discordId  linked Discord user id, or {@code null} if added in game without Discord
 * @param approvedAt when access was granted
 * @param approvedBy who granted it
 */
public record Member(UUID playerUuid, String playerName, String discordId, Instant approvedAt, String approvedBy) {
    public Member {
        Objects.requireNonNull(playerUuid, "playerUuid");
        Objects.requireNonNull(playerName, "playerName");
        Objects.requireNonNull(approvedAt, "approvedAt");
    }

    public Member withName(String newName) {
        return new Member(playerUuid, newName, discordId, approvedAt, approvedBy);
    }
}
