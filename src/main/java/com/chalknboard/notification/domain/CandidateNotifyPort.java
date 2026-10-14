package com.chalknboard.notification.domain;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * ACL port over the candidate context: who needs inviting or reminding, and how to record that an
 * invitation was sent. Produced by an adapter; the candidate aggregate never crosses the boundary.
 */
public interface CandidateNotifyPort {

    List<Invitee> pendingInvitations(UUID examId);

    List<Invitee> registeredCandidates(UUID examId);

    void markInviteSent(UUID candidateId);

    /** An addressee as the notification context sees them. {@code inviteToken} is null for reminders. */
    record Invitee(UUID candidateId, String email, String fullName, @Nullable String inviteToken) {
    }
}
