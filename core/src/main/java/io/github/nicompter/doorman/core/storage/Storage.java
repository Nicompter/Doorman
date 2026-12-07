package io.github.nicompter.doorman.core.storage;

import io.github.nicompter.doorman.core.model.AccessRequest;
import io.github.nicompter.doorman.core.model.Member;
import io.github.nicompter.doorman.core.model.RequestStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence for members and access requests. All methods block; call them off the main thread. */
public interface Storage {

    /** Creates the tables if they do not exist yet. */
    void init();

    Optional<Member> findMember(UUID playerUuid);

    Optional<Member> findMemberByName(String playerName);

    List<Member> findMembersByDiscord(String discordId);

    void saveMember(Member member);

    boolean deleteMember(UUID playerUuid);

    Optional<AccessRequest> findRequest(long id);

    Optional<AccessRequest> findRequestByCode(String code);

    /** The newest request of this player that is still open, if any. */
    Optional<AccessRequest> findOpenRequest(UUID playerUuid);

    /** The newest open request of a player with this name (case-insensitive), if any. */
    Optional<AccessRequest> findOpenRequestByName(String playerName);

    List<AccessRequest> findRequests(RequestStatus status, int limit);

    /** Inserts a new request and returns it with its database id. */
    AccessRequest insertRequest(AccessRequest request);

    /**
     * Writes {@code updated} only if the stored request still has {@code expected} status.
     * This keeps two moderators from deciding the same request at once.
     *
     * @return {@code true} if the row was updated
     */
    boolean updateRequestIfStatus(AccessRequest updated, RequestStatus expected);

    /** Stores the id of the Discord review message. */
    void setReviewMessageId(long requestId, String messageId);
}
