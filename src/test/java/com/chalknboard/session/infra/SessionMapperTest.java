package com.chalknboard.session.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.session.domain.ExamSession;
import com.chalknboard.session.domain.SessionStatus;
import com.chalknboard.session.domain.SubmitReason;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SessionMapperTest {

    private static final UUID INSTITUTION = UUID.randomUUID();
    private static final UUID EXAM = UUID.randomUUID();
    private static final UUID CANDIDATE = UUID.randomUUID();
    private static final long START_MS = 1_000L;

    @Test
    void toEntityFlattensTheTimer() {
        ExamSession session = ExamSession.begin(INSTITUTION, EXAM, CANDIDATE, 600_000, false,
                "1.2.3.4", "ua", START_MS);

        SessionEntity entity = SessionMapper.toEntity(session);

        assertThat(entity.getId()).isEqualTo(session.getId());
        assertThat(entity.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(entity.getExamId()).isEqualTo(EXAM);
        assertThat(entity.getCandidateId()).isEqualTo(CANDIDATE);
        assertThat(entity.getStatus()).isEqualTo(SessionStatus.IN_PROGRESS);
        assertThat(entity.getUmbrellaRemainingMs()).isEqualTo(600_000);
        assertThat(entity.getStartedAtMs()).isEqualTo(START_MS);
        assertThat(entity.getCurrentQuestionIdx()).isZero();
        assertThat(entity.getRecoveryAttemptsUsed()).isZero();
        assertThat(entity.getIpAddress()).isEqualTo("1.2.3.4");
        assertThat(entity.getUserAgent()).isEqualTo("ua");
    }

    @Test
    void roundTripPreservesTheWholeAggregate() {
        ExamSession original = ExamSession.begin(INSTITUTION, EXAM, CANDIDATE, 600_000, true,
                "1.2.3.4", "ua", START_MS);
        original.disconnect(START_MS + 5_000);

        ExamSession mapped = SessionMapper.toDomain(SessionMapper.toEntity(original));

        assertThat(mapped.getId()).isEqualTo(original.getId());
        assertThat(mapped.getStatus()).isEqualTo(SessionStatus.DISCONNECTED);
        assertThat(mapped.getQuestionSeed()).isEqualTo(original.getQuestionSeed());
        assertThat(mapped.getTimer()).isEqualTo(original.getTimer());
        assertThat(mapped.getDisconnectedAt()).isEqualTo(original.getDisconnectedAt());
        assertThat(mapped.getStartedAt()).isEqualTo(original.getStartedAt());
        assertThat(mapped.getCreatedAt()).isEqualTo(original.getCreatedAt());
        assertThat(mapped.getUpdatedAt()).isEqualTo(original.getUpdatedAt());
    }

    @Test
    void toDomainRestoresCompletedMetadata() {
        ExamSession session = ExamSession.begin(INSTITUTION, EXAM, CANDIDATE, 600_000, false,
                null, null, START_MS);
        session.autoSubmit(java.util.List.of(), SubmitReason.FORCE_CLOSE, START_MS + 10_000);

        SessionEntity entity = new SessionEntity(session.getId(), INSTITUTION, EXAM, CANDIDATE,
                SessionStatus.COMPLETED, null, 4, 300_000L, START_MS + 1_000,
                Instant.ofEpochMilli(START_MS), Instant.ofEpochMilli(START_MS + 10_000), null,
                2, SubmitReason.FORCE_CLOSE, null, null,
                Instant.ofEpochMilli(START_MS), Instant.ofEpochMilli(START_MS + 10_000));

        ExamSession mapped = SessionMapper.toDomain(entity);

        assertThat(mapped.getStatus()).isEqualTo(SessionStatus.COMPLETED);
        assertThat(mapped.getSubmitReason()).isEqualTo(SubmitReason.FORCE_CLOSE);
        assertThat(mapped.getCompletedAt()).isEqualTo(Instant.ofEpochMilli(START_MS + 10_000));
        assertThat(mapped.getRecoveryAttemptsUsed()).isEqualTo(2);
    }
}
