package com.chalknboard.result.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.chalknboard.candidate.application.CandidateCountUseCase;
import com.chalknboard.result.domain.ResultAnswer;
import com.chalknboard.result.domain.ResultSession;
import com.chalknboard.session.application.AnswerView;
import com.chalknboard.session.application.SessionResultSourceUseCase;
import com.chalknboard.session.application.SessionResultView;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ResultSessionAclAdapterTest {

    private final SessionResultSourceUseCase sessions = mock(SessionResultSourceUseCase.class);
    private final CandidateCountUseCase candidates = mock(CandidateCountUseCase.class);
    private final ResultSessionAclAdapter adapter = new ResultSessionAclAdapter(sessions, candidates);

    @Test
    void mapsCompletedSessionsAndAnswers() {
        UUID exam = UUID.randomUUID();
        UUID session = UUID.randomUUID();
        UUID candidate = UUID.randomUUID();
        UUID institution = UUID.randomUUID();
        Instant start = Instant.parse("2026-10-11T09:00:00Z");
        Instant end = Instant.parse("2026-10-11T09:05:00Z");
        UUID question = UUID.randomUUID();
        when(sessions.completedSessions(exam)).thenReturn(List.of(
                new SessionResultView(session, candidate, institution, start, end)));
        when(sessions.answers(session)).thenReturn(List.of(
                new AnswerView(question, List.of("A"), false)));

        List<ResultSession> completed = adapter.getCompletedSessions(exam);
        List<ResultAnswer> answers = adapter.getAnswers(session);

        assertThat(completed).hasSize(1);
        assertThat(completed.get(0).sessionId()).isEqualTo(session);
        assertThat(completed.get(0).candidateId()).isEqualTo(candidate);
        assertThat(completed.get(0).institutionId()).isEqualTo(institution);
        assertThat(completed.get(0).startedAt()).isEqualTo(start);
        assertThat(completed.get(0).completedAt()).isEqualTo(end);
        assertThat(answers).hasSize(1);
        assertThat(answers.get(0).questionId()).isEqualTo(question);
        assertThat(answers.get(0).selectedOptions()).containsExactly("A");
        assertThat(answers.get(0).unanswered()).isFalse();
    }

    @Test
    void delegatesCountsToTheCandidateAndSessionPorts() {
        UUID exam = UUID.randomUUID();
        when(candidates.countRegistered(exam)).thenReturn(12);
        when(sessions.startedSessionCount(exam)).thenReturn(5);

        assertThat(adapter.getRegisteredCandidateCount(exam)).isEqualTo(12);
        assertThat(adapter.getStartedSessionCount(exam)).isEqualTo(5);
    }
}
