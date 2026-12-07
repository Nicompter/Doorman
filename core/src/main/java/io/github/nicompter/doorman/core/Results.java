package io.github.nicompter.doorman.core;

import io.github.nicompter.doorman.core.model.AccessRequest;
import io.github.nicompter.doorman.core.model.Member;

import java.time.Instant;

/** Outcomes of {@link DoormanService} calls. */
public final class Results {

    private Results() {}

    /** What happens when a player tries to join. */
    public sealed interface JoinDecision {
        /** The player is a member. */
        record Allowed(Member member) implements JoinDecision {}

        /** The player needs to apply with this code before it expires. */
        record NeedsApplication(AccessRequest request, Instant expiresAt) implements JoinDecision {}

        /** The player applied and waits for a moderator. */
        record PendingReview(AccessRequest request) implements JoinDecision {}
    }

    /** What happens when someone applies with a code. */
    public sealed interface ApplyResult {
        record Submitted(AccessRequest request) implements ApplyResult {}

        record UnknownCode() implements ApplyResult {}

        record Expired(AccessRequest request) implements ApplyResult {}

        /** The code was already used; the request is waiting or decided. */
        record AlreadyUsed(AccessRequest request) implements ApplyResult {}

        /** This Discord user already linked as many accounts as allowed. */
        record AccountLimitReached(int limit) implements ApplyResult {}

        /** The Minecraft account is already a member. */
        record AlreadyMember(Member member) implements ApplyResult {}
    }

    /** What happens when a moderator decides a request. */
    public sealed interface ReviewResult {
        record Approved(AccessRequest request, Member member) implements ReviewResult {}

        record Denied(AccessRequest request) implements ReviewResult {}

        record NotFound() implements ReviewResult {}

        /** Someone else decided it first, or it expired. */
        record NotOpen(AccessRequest request) implements ReviewResult {}
    }
}
