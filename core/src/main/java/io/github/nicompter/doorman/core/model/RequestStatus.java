package io.github.nicompter.doorman.core.model;

/** Lifecycle of an access request. */
public enum RequestStatus {
    /** The player tried to join and got a code, but has not applied on Discord yet. */
    AWAITING_APPLICATION,
    /** The player applied and waits for a moderator. */
    SUBMITTED,
    APPROVED,
    DENIED,
    /** The code ran out before the player applied. */
    EXPIRED;

    public boolean isOpen() {
        return this == AWAITING_APPLICATION || this == SUBMITTED;
    }
}
