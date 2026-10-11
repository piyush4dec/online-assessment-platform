package com.chalknboard.session.infra;

import com.chalknboard.candidate.application.CandidateContactView;
import com.chalknboard.candidate.application.CandidateNotificationUseCase;
import com.chalknboard.candidate.domain.CandidateVerificationPort;
import com.chalknboard.candidate.domain.ExamCandidate;
import com.chalknboard.session.domain.CandidateContact;
import com.chalknboard.session.domain.CandidatePort;
import com.chalknboard.session.domain.VerifiedCandidate;
import java.util.Optional;
import java.util.UUID;

/** ACL adapter over the candidate context, mapping its views to session-local types. */
class CandidateAclAdapter implements CandidatePort {

    private final CandidateVerificationPort candidates;
    private final CandidateNotificationUseCase contacts;

    CandidateAclAdapter(CandidateVerificationPort candidates, CandidateNotificationUseCase contacts) {
        this.candidates = candidates;
        this.contacts = contacts;
    }

    @Override
    public VerifiedCandidate verifyAndGet(String inviteToken, String email, UUID examId) {
        ExamCandidate candidate = candidates.verifyAndGet(inviteToken, email, examId);
        return new VerifiedCandidate(candidate.getId(), candidate.getInstitutionId(), candidate.getExamId());
    }

    @Override
    public Optional<CandidateContact> contactOf(UUID candidateId) {
        return contacts.contactOf(candidateId)
                .map(CandidateAclAdapter::toContact);
    }

    private static CandidateContact toContact(CandidateContactView view) {
        return new CandidateContact(view.candidateId(), view.email(), view.fullName());
    }
}
