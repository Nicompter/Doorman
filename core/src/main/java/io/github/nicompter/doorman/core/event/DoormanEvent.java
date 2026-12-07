package io.github.nicompter.doorman.core.event;

import io.github.nicompter.doorman.core.model.AccessRequest;
import io.github.nicompter.doorman.core.model.Member;

/**
 * Everything that happens in Doorman goes through the {@link EventBus} as one of these events.
 * Platform modules (Paper, Discord, later Velocity and webhooks) react to them instead of
 * calling each other directly.
 */
public sealed interface DoormanEvent {

    /** A player without access tried to join and received a code. */
    record CodeIssued(AccessRequest request) implements DoormanEvent {}

    /** A player applied with their code and waits for review. */
    record RequestSubmitted(AccessRequest request) implements DoormanEvent {}

    /** A moderator let the player in. */
    record RequestApproved(AccessRequest request, Member member) implements DoormanEvent {}

    /** A moderator turned the request down. */
    record RequestDenied(AccessRequest request) implements DoormanEvent {}

    /** A member lost access, e.g. revoked by a moderator or left the Discord server. */
    record MemberRevoked(Member member, String by, String reason) implements DoormanEvent {}
}
