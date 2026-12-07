package io.github.nicompter.doorman.core;

import io.github.nicompter.doorman.core.Results.ApplyResult;
import io.github.nicompter.doorman.core.Results.JoinDecision;
import io.github.nicompter.doorman.core.Results.ReviewResult;
import io.github.nicompter.doorman.core.event.DoormanEvent;
import io.github.nicompter.doorman.core.event.EventBus;
import io.github.nicompter.doorman.core.model.AccessRequest;
import io.github.nicompter.doorman.core.model.RequestStatus;
import io.github.nicompter.doorman.core.storage.Dialect;
import io.github.nicompter.doorman.core.storage.JdbcStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DoormanServiceTest {

    /** A clock the test can move forward. */
    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-07T12:00:00Z");

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advance(Duration d) { now = now.plus(d); }
    }

    @TempDir Path dir;

    MutableClock clock;
    List<DoormanEvent> published;
    DoormanService service;

    final UUID steve = UUID.fromString("00000000-0000-0000-0000-000000000001");
    final UUID alex = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @BeforeEach
    void setUp() {
        String url = "jdbc:sqlite:" + dir.resolve("doorman.db");
        JdbcStorage storage = new JdbcStorage(() -> DriverManager.getConnection(url), Dialect.SQLITE, "doorman_");
        storage.init();
        clock = new MutableClock();
        EventBus bus = new EventBus(Logger.getLogger("test"));
        published = new ArrayList<>();
        bus.subscribe(DoormanEvent.class, published::add);
        service = new DoormanService(storage, bus, new AccessSettings(6, Duration.ofMinutes(30), 1), new CodeGenerator(), clock);
    }

    private String codeFor(UUID uuid, String name) {
        JoinDecision decision = service.checkJoin(uuid, name);
        return assertInstanceOf(JoinDecision.NeedsApplication.class, decision).request().code();
    }

    @Test
    void unknownPlayerGetsACodeAndKeepsItOnRejoin() {
        String first = codeFor(steve, "Steve");
        assertEquals(6, first.length());
        assertEquals(first, codeFor(steve, "Steve"));
        assertInstanceOf(DoormanEvent.CodeIssued.class, published.getFirst());
    }

    @Test
    void fullFlowLetsThePlayerIn() {
        String code = codeFor(steve, "Steve");
        ApplyResult applied = service.apply(code.toLowerCase(), "111", Map.of("why", "Friends play here"));
        AccessRequest request = assertInstanceOf(ApplyResult.Submitted.class, applied).request();
        assertEquals(RequestStatus.SUBMITTED, request.status());
        assertEquals("Friends play here", request.answers().get("why"));

        assertInstanceOf(JoinDecision.PendingReview.class, service.checkJoin(steve, "Steve"));

        ReviewResult review = service.approve(request.id(), "discord:999");
        assertInstanceOf(ReviewResult.Approved.class, review);
        assertInstanceOf(JoinDecision.Allowed.class, service.checkJoin(steve, "Steve"));
        assertTrue(published.stream().anyMatch(e -> e instanceof DoormanEvent.RequestApproved));
    }

    @Test
    void expiredCodeIsReplaced() {
        String old = codeFor(steve, "Steve");
        clock.advance(Duration.ofMinutes(31));
        assertInstanceOf(ApplyResult.Expired.class, service.apply(old, "111", Map.of()));
        String fresh = codeFor(steve, "Steve");
        assertNotEquals(old, fresh);
    }

    @Test
    void codeCannotBeUsedTwice() {
        String code = codeFor(steve, "Steve");
        assertInstanceOf(ApplyResult.Submitted.class, service.apply(code, "111", Map.of()));
        assertInstanceOf(ApplyResult.AlreadyUsed.class, service.apply(code, "222", Map.of()));
        assertInstanceOf(ApplyResult.UnknownCode.class, service.apply("NOPE42", "111", Map.of()));
    }

    @Test
    void discordAccountLimitIsEnforced() {
        String steveCode = codeFor(steve, "Steve");
        AccessRequest r = ((ApplyResult.Submitted) service.apply(steveCode, "111", Map.of())).request();
        service.approve(r.id(), "mod");
        String alexCode = codeFor(alex, "Alex");
        assertInstanceOf(ApplyResult.AccountLimitReached.class, service.apply(alexCode, "111", Map.of()));
    }

    @Test
    void secondDecisionLoses() {
        String code = codeFor(steve, "Steve");
        AccessRequest r = ((ApplyResult.Submitted) service.apply(code, "111", Map.of())).request();
        assertInstanceOf(ReviewResult.Denied.class, service.deny(r.id(), "modA", "  too young "));
        ReviewResult late = service.approve(r.id(), "modB");
        AccessRequest stored = assertInstanceOf(ReviewResult.NotOpen.class, late).request();
        assertEquals(RequestStatus.DENIED, stored.status());
        assertEquals("too young", stored.reason());
    }

    @Test
    void deniedPlayerCanApplyAgainWithANewCode() {
        String code = codeFor(steve, "Steve");
        AccessRequest r = ((ApplyResult.Submitted) service.apply(code, "111", Map.of())).request();
        service.deny(r.id(), "mod", null);
        assertNotEquals(code, codeFor(steve, "Steve"));
    }

    @Test
    void inGameApprovalWorksWithoutDiscord() {
        codeFor(steve, "Steve");
        assertInstanceOf(ReviewResult.Approved.class, service.approveByName("steve", "console"));
        assertInstanceOf(JoinDecision.Allowed.class, service.checkJoin(steve, "Steve"));
    }

    @Test
    void leavingDiscordRevokesAccess() {
        String code = codeFor(steve, "Steve");
        AccessRequest r = ((ApplyResult.Submitted) service.apply(code, "111", Map.of())).request();
        service.approve(r.id(), "mod");
        assertEquals(1, service.revokeByDiscord("111", "discord", "left").size());
        assertInstanceOf(JoinDecision.NeedsApplication.class, service.checkJoin(steve, "Steve"));
        assertTrue(published.stream().anyMatch(e -> e instanceof DoormanEvent.MemberRevoked));
    }

    @Test
    void nameChangeIsRemembered() {
        codeFor(steve, "Steve");
        service.approveByName("Steve", "console");
        service.checkJoin(steve, "SteveRenamed");
        assertTrue(service.findMemberByName("steverenamed").isPresent());
    }
}
