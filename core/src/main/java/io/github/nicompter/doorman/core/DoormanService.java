package io.github.nicompter.doorman.core;

import io.github.nicompter.doorman.core.Results.ApplyResult;
import io.github.nicompter.doorman.core.Results.JoinDecision;
import io.github.nicompter.doorman.core.Results.ReviewResult;
import io.github.nicompter.doorman.core.event.DoormanEvent;
import io.github.nicompter.doorman.core.event.EventBus;
import io.github.nicompter.doorman.core.model.AccessRequest;
import io.github.nicompter.doorman.core.model.Member;
import io.github.nicompter.doorman.core.model.RequestStatus;
import io.github.nicompter.doorman.core.storage.Storage;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The whitelist workflow, independent of any platform:
 * a player without access gets a code, applies with it on Discord, and a moderator decides.
 *
 * <p>All methods block on the database. Call them from an async thread, never from the server's main thread.
 */
public final class DoormanService {

    private static final int MAX_CODE_ATTEMPTS = 20;

    private final Storage storage;
    private final EventBus events;
    private final CodeGenerator codes;
    private final Clock clock;
    private volatile AccessSettings settings;

    public DoormanService(Storage storage, EventBus events, AccessSettings settings) {
        this(storage, events, settings, new CodeGenerator(), Clock.systemUTC());
    }

    public DoormanService(Storage storage, EventBus events, AccessSettings settings, CodeGenerator codes, Clock clock) {
        this.storage = Objects.requireNonNull(storage, "storage");
        this.events = Objects.requireNonNull(events, "events");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.codes = Objects.requireNonNull(codes, "codes");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public AccessSettings settings() {
        return settings;
    }

    public void updateSettings(AccessSettings newSettings) {
        this.settings = Objects.requireNonNull(newSettings, "settings");
    }

    public EventBus events() {
        return events;
    }

    // ---- joining -------------------------------------------------------------------------

    /** Decides whether a player may join, and issues a code if they need one. */
    public JoinDecision checkJoin(UUID playerUuid, String playerName) {
        Optional<Member> member = storage.findMember(playerUuid);
        if (member.isPresent()) {
            Member m = member.get();
            if (!m.playerName().equals(playerName)) {
                m = m.withName(playerName);
                storage.saveMember(m);
            }
            return new JoinDecision.Allowed(m);
        }

        Optional<AccessRequest> open = storage.findOpenRequest(playerUuid);
        if (open.isPresent()) {
            AccessRequest request = open.get();
            if (request.status() == RequestStatus.SUBMITTED) {
                return new JoinDecision.PendingReview(request);
            }
            if (!isExpired(request)) {
                return new JoinDecision.NeedsApplication(request, expiresAt(request));
            }
            expire(request);
        }

        AccessRequest issued = issueCode(playerUuid, playerName);
        events.publish(new DoormanEvent.CodeIssued(issued));
        return new JoinDecision.NeedsApplication(issued, expiresAt(issued));
    }

    private AccessRequest issueCode(UUID playerUuid, String playerName) {
        Instant now = clock.instant();
        for (int attempt = 0; attempt < MAX_CODE_ATTEMPTS; attempt++) {
            String code = codes.next(settings.codeLength());
            if (storage.findRequestByCode(code).isPresent()) {
                continue;
            }
            AccessRequest fresh = new AccessRequest(0, code, playerUuid, playerName, null,
                    RequestStatus.AWAITING_APPLICATION, Map.of(), now, now, null, null, null);
            return storage.insertRequest(fresh);
        }
        throw new IllegalStateException("Could not find a free code after " + MAX_CODE_ATTEMPTS + " attempts; raise code-length");
    }

    // ---- applying ------------------------------------------------------------------------

    /**
     * A Discord user applies with the code shown in game.
     *
     * @param rawCode   the code as typed
     * @param discordId the applicant's Discord user id
     * @param answers   answers to the configured questions, may be empty
     */
    public ApplyResult apply(String rawCode, String discordId, Map<String, String> answers) {
        Objects.requireNonNull(discordId, "discordId");
        String code = CodeGenerator.normalize(rawCode);
        if (code.isEmpty()) {
            return new ApplyResult.UnknownCode();
        }
        Optional<AccessRequest> found = storage.findRequestByCode(code);
        if (found.isEmpty()) {
            return new ApplyResult.UnknownCode();
        }
        AccessRequest request = found.get();

        Optional<Member> existing = storage.findMember(request.playerUuid());
        if (existing.isPresent()) {
            return new ApplyResult.AlreadyMember(existing.get());
        }
        if (request.status() == RequestStatus.EXPIRED) {
            return new ApplyResult.Expired(request);
        }
        if (request.status() != RequestStatus.AWAITING_APPLICATION) {
            return new ApplyResult.AlreadyUsed(request);
        }
        if (isExpired(request)) {
            expire(request);
            return new ApplyResult.Expired(request.withStatus(RequestStatus.EXPIRED, clock.instant()));
        }

        int limit = settings.maxAccountsPerDiscord();
        if (limit > 0 && storage.findMembersByDiscord(discordId).size() >= limit) {
            return new ApplyResult.AccountLimitReached(limit);
        }

        AccessRequest submitted = request.withApplication(discordId, answers, clock.instant());
        if (!storage.updateRequestIfStatus(submitted, RequestStatus.AWAITING_APPLICATION)) {
            return storage.findRequest(request.id())
                    .<ApplyResult>map(ApplyResult.AlreadyUsed::new)
                    .orElseGet(ApplyResult.UnknownCode::new);
        }
        events.publish(new DoormanEvent.RequestSubmitted(submitted));
        return new ApplyResult.Submitted(submitted);
    }

    // ---- reviewing -----------------------------------------------------------------------

    public ReviewResult approve(long requestId, String reviewer) {
        return storage.findRequest(requestId)
                .map(r -> approve(r, reviewer))
                .orElseGet(ReviewResult.NotFound::new);
    }

    /** Approves the open request of the player with this name, e.g. from an in-game command. */
    public ReviewResult approveByName(String playerName, String reviewer) {
        return storage.findOpenRequestByName(playerName)
                .map(r -> approve(r, reviewer))
                .orElseGet(ReviewResult.NotFound::new);
    }

    private ReviewResult approve(AccessRequest request, String reviewer) {
        if (!request.status().isOpen()) {
            return new ReviewResult.NotOpen(request);
        }
        Instant now = clock.instant();
        AccessRequest approved = request.withDecision(RequestStatus.APPROVED, reviewer, null, now);
        if (!storage.updateRequestIfStatus(approved, request.status())) {
            return new ReviewResult.NotOpen(storage.findRequest(request.id()).orElse(request));
        }
        Member member = new Member(request.playerUuid(), request.playerName(), request.discordId(), now, reviewer);
        storage.saveMember(member);
        events.publish(new DoormanEvent.RequestApproved(approved, member));
        return new ReviewResult.Approved(approved, member);
    }

    public ReviewResult deny(long requestId, String reviewer, String reason) {
        return storage.findRequest(requestId)
                .map(r -> deny(r, reviewer, reason))
                .orElseGet(ReviewResult.NotFound::new);
    }

    public ReviewResult denyByName(String playerName, String reviewer, String reason) {
        return storage.findOpenRequestByName(playerName)
                .map(r -> deny(r, reviewer, reason))
                .orElseGet(ReviewResult.NotFound::new);
    }

    private ReviewResult deny(AccessRequest request, String reviewer, String reason) {
        if (!request.status().isOpen()) {
            return new ReviewResult.NotOpen(request);
        }
        String cleanReason = reason == null || reason.isBlank() ? null : reason.strip();
        AccessRequest denied = request.withDecision(RequestStatus.DENIED, reviewer, cleanReason, clock.instant());
        if (!storage.updateRequestIfStatus(denied, request.status())) {
            return new ReviewResult.NotOpen(storage.findRequest(request.id()).orElse(request));
        }
        events.publish(new DoormanEvent.RequestDenied(denied));
        return new ReviewResult.Denied(denied);
    }

    public void setReviewMessageId(long requestId, String messageId) {
        storage.setReviewMessageId(requestId, messageId);
    }

    // ---- members -------------------------------------------------------------------------

    public Optional<Member> findMember(UUID playerUuid) {
        return storage.findMember(playerUuid);
    }

    public Optional<Member> findMemberByName(String playerName) {
        return storage.findMemberByName(playerName);
    }

    public Optional<AccessRequest> findRequest(long id) {
        return storage.findRequest(id);
    }

    public Optional<AccessRequest> findOpenRequestByName(String playerName) {
        return storage.findOpenRequestByName(playerName);
    }

    public List<AccessRequest> pendingRequests(int limit) {
        return storage.findRequests(RequestStatus.SUBMITTED, limit);
    }

    /** Removes a member by Minecraft name. */
    public Optional<Member> revokeByName(String playerName, String by, String reason) {
        Optional<Member> member = storage.findMemberByName(playerName);
        member.ifPresent(m -> revoke(m, by, reason));
        return member;
    }

    /** Removes every member linked to this Discord user, e.g. when they leave the Discord server. */
    public List<Member> revokeByDiscord(String discordId, String by, String reason) {
        List<Member> revoked = new ArrayList<>();
        for (Member m : storage.findMembersByDiscord(discordId)) {
            if (revoke(m, by, reason)) {
                revoked.add(m);
            }
        }
        return revoked;
    }

    private boolean revoke(Member member, String by, String reason) {
        if (!storage.deleteMember(member.playerUuid())) {
            return false;
        }
        events.publish(new DoormanEvent.MemberRevoked(member, by, reason));
        return true;
    }

    // ---- helpers -------------------------------------------------------------------------

    private Instant expiresAt(AccessRequest request) {
        return request.createdAt().plus(settings.codeValidity());
    }

    private boolean isExpired(AccessRequest request) {
        return request.status() == RequestStatus.AWAITING_APPLICATION && !clock.instant().isBefore(expiresAt(request));
    }

    private void expire(AccessRequest request) {
        storage.updateRequestIfStatus(request.withStatus(RequestStatus.EXPIRED, clock.instant()), request.status());
    }
}
