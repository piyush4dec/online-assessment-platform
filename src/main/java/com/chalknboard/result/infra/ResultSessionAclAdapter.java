package com.chalknboard.result.infra;

import com.chalknboard.candidate.application.CandidateCountUseCase;
import com.chalknboard.result.domain.ResultAnswer;
import com.chalknboard.result.domain.ResultSession;
import com.chalknboard.result.domain.ResultSessionPort;
import com.chalknboard.session.application.SessionResultSourceUseCase;
import java.util.List;
import java.util.UUID;

/** ACL adapter over the session context (sessions + answers) and the candidate context (roster size). */
class ResultSessionAclAdapter implements ResultSessionPort {

    private final SessionResultSourceUseCase sessions;
    private final CandidateCountUseCase candidates;

    ResultSessionAclAdapter(SessionResultSourceUseCase sessions, CandidateCountUseCase candidates) {
        this.sessions = sessions;
        this.candidates = candidates;
    }

    @Override
    public List<ResultSession> getCompletedSessions(UUID examId) {
        return sessions.completedSessions(examId).stream()
                .map(v -> new ResultSession(v.sessionId(), v.candidateId(), v.institutionId(),
                        v.startedAt(), v.completedAt()))
                .toList();
    }

    @Override
    public List<ResultAnswer> getAnswers(UUID sessionId) {
        return sessions.answers(sessionId).stream()
                .map(v -> new ResultAnswer(v.questionId(), v.selectedOptions(), v.unanswered()))
                .toList();
    }

    @Override
    public int getRegisteredCandidateCount(UUID examId) {
        return candidates.countRegistered(examId);
    }

    @Override
    public int getStartedSessionCount(UUID examId) {
        return sessions.startedSessionCount(examId);
    }
}
