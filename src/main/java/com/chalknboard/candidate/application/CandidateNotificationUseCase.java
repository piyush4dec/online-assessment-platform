package com.chalknboard.candidate.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Inbound port that feeds the notification context: who to invite, who to remind, and how to mark
 * an invitation as sent. Runs on the async worker, so none of these require a tenant context.
 */
public interface CandidateNotificationUseCase {

    /**
     * Candidates still awaiting their invitation. Invite tokens are assigned lazily on first call
     * and persisted, so the returned view always carries a token.
     */
    List<CandidateContactView> pendingInvitations(UUID examId);

    /** Every non-removed candidate on the exam roster, for reminders. */
    List<CandidateContactView> registeredCandidates(UUID examId);

    /** Records that this candidate's invitation went out (drives per-candidate idempotency). */
    void markInviteSent(UUID candidateId);

    /** Contact details for a single candidate, or empty if it no longer exists. */
    Optional<CandidateContactView> contactOf(UUID candidateId);
}
