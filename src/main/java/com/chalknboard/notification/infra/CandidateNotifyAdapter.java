package com.chalknboard.notification.infra;

import com.chalknboard.candidate.application.CandidateContactView;
import com.chalknboard.candidate.application.CandidateNotificationUseCase;
import com.chalknboard.notification.domain.CandidateNotifyPort;
import java.util.List;
import java.util.UUID;

/** ACL adapter over the candidate context's notification source. */
class CandidateNotifyAdapter implements CandidateNotifyPort {

    private final CandidateNotificationUseCase candidates;

    CandidateNotifyAdapter(CandidateNotificationUseCase candidates) {
        this.candidates = candidates;
    }

    @Override
    public List<Invitee> pendingInvitations(UUID examId) {
        return candidates.pendingInvitations(examId).stream().map(CandidateNotifyAdapter::toInvitee).toList();
    }

    @Override
    public List<Invitee> registeredCandidates(UUID examId) {
        return candidates.registeredCandidates(examId).stream().map(CandidateNotifyAdapter::toInvitee).toList();
    }

    @Override
    public void markInviteSent(UUID candidateId) {
        candidates.markInviteSent(candidateId);
    }

    private static Invitee toInvitee(CandidateContactView view) {
        return new Invitee(view.candidateId(), view.email(), view.fullName(), view.inviteToken());
    }
}
