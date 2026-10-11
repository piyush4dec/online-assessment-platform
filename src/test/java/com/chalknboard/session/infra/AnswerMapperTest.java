package com.chalknboard.session.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.session.domain.CandidateAnswer;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AnswerMapperTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");

    @Test
    void roundTripPreservesAnAnsweredQuestion() {
        UUID id = UUID.randomUUID();
        UUID session = UUID.randomUUID();
        UUID question = UUID.randomUUID();
        CandidateAnswer answer = CandidateAnswer.reconstitute(id, session, question,
                List.of("A", "C"), false, NOW, 1_500);

        CandidateAnswer mapped = AnswerMapper.toDomain(AnswerMapper.toEntity(answer));

        assertThat(mapped.getId()).isEqualTo(id);
        assertThat(mapped.getSessionId()).isEqualTo(session);
        assertThat(mapped.getQuestionId()).isEqualTo(question);
        assertThat(mapped.getSelectedOptions()).containsExactly("A", "C");
        assertThat(mapped.isUnanswered()).isFalse();
        assertThat(mapped.getSubmittedAt()).isEqualTo(NOW);
        assertThat(mapped.getTimeTakenMs()).isEqualTo(1_500);
    }

    @Test
    void roundTripPreservesAnUnansweredQuestion() {
        CandidateAnswer answer = CandidateAnswer.reconstitute(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), List.of(), true, NOW, null);

        CandidateAnswer mapped = AnswerMapper.toDomain(AnswerMapper.toEntity(answer));

        assertThat(mapped.isUnanswered()).isTrue();
        assertThat(mapped.getSelectedOptions()).isEmpty();
        assertThat(mapped.getTimeTakenMs()).isNull();
    }
}
