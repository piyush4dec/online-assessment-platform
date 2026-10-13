package com.chalknboard.exam.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.exam.domain.model.Exam;
import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.model.ExamState;
import com.chalknboard.exam.domain.model.ExamType;
import com.chalknboard.exam.domain.model.ExamWindow;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.chalknboard.exam.infra.adapter.out.persistence.ExamEntity;
import com.chalknboard.exam.infra.adapter.out.persistence.ExamMapper;
import org.junit.jupiter.api.Test;

class ExamMapperTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");
    private static final UUID INSTITUTION = UUID.randomUUID();
    private static final UUID ADMIN = UUID.randomUUID();

    @Test
    void toEntityFlattensConfigAndWindowIntoColumns() {
        Exam exam = exam(hourFromNow(), hourFromNow().plusSeconds(3600));

        ExamEntity entity = ExamMapper.toEntity(exam);

        assertThat(entity.getId()).isEqualTo(exam.getId());
        assertThat(entity.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(entity.getName()).isEqualTo("Maths Mock");
        assertThat(entity.getExamType()).isEqualTo(ExamType.MOCK);
        assertThat(entity.getStatus()).isEqualTo(ExamState.DRAFT);
        assertThat(entity.getWindowStartAt()).isEqualTo(exam.getWindow().startAt());
        assertThat(entity.getWindowEndAt()).isEqualTo(exam.getWindow().endAt());
        assertThat(entity.getUmbrellaDurationSecs()).isEqualTo(3600);
        assertThat(entity.getDefaultQuestionSecs()).isEqualTo(60);
        assertThat(entity.getMarksPerCorrect()).isEqualByComparingTo("2.50");
        assertThat(entity.isShowScoreToCandidate()).isTrue();
        assertThat(entity.isShowCorrectAnswers()).isFalse();
        assertThat(entity.isRandomizeQuestions()).isTrue();
        assertThat(entity.isRandomizeOptions()).isFalse();
        assertThat(entity.isAllowRecovery()).isTrue();
        assertThat(entity.getMaxRecoveryAttempts()).isEqualTo(3);
        assertThat(entity.getGraceWindowSecs()).isEqualTo(900);
        assertThat(entity.getDisconnectTimeoutSecs()).isEqualTo(60);
        assertThat(entity.isSendReminder()).isTrue();
        assertThat(entity.getCreatedBy()).isEqualTo(ADMIN);
        assertThat(entity.getCreatedAt()).isEqualTo(NOW);
        assertThat(entity.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void roundTripPreservesConfigAndWindowAndState() {
        Exam original = exam(hourFromNow(), hourFromNow().plusSeconds(3600));
        original.publish(NOW);

        Exam mapped = ExamMapper.toDomain(ExamMapper.toEntity(original));

        assertThat(mapped.getId()).isEqualTo(original.getId());
        assertThat(mapped.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(mapped.getName()).isEqualTo(original.getName());
        assertThat(mapped.getExamType()).isEqualTo(ExamType.MOCK);
        assertThat(mapped.getInstructions()).isEqualTo("<p>Good luck</p>");
        assertThat(mapped.getStatus()).isEqualTo(ExamState.PUBLISHED);
        assertThat(mapped.getConfig()).isEqualTo(original.getConfig());
        assertThat(mapped.getWindow()).isEqualTo(original.getWindow());
        assertThat(mapped.getCreatedBy()).isEqualTo(ADMIN);
        assertThat(mapped.getCreatedAt()).isEqualTo(NOW);
        assertThat(mapped.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void roundTripKeepsNullWindowNull() {
        Exam original = exam(null, null);

        Exam mapped = ExamMapper.toDomain(ExamMapper.toEntity(original));

        assertThat(mapped.getWindow()).isNull();
        assertThat(mapped.isEditable()).isTrue();
    }

    @Test
    void stateMachineStillWorksAfterReconstitution() {
        Exam mapped = ExamMapper.toDomain(ExamMapper.toEntity(exam(hourFromNow(), hourFromNow().plusSeconds(3600))));

        mapped.publish(NOW);
        mapped.activateIfDue(NOW);

        assertThat(mapped.getStatus()).isEqualTo(ExamState.SCHEDULED);
    }

    private static Exam exam(Instant start, Instant end) {
        ExamConfig config = new ExamConfig(3600, 60, new BigDecimal("2.50"), true, false,
                true, false, true, 3, 900, 60, true, false);
        ExamWindow window = start == null ? null : new ExamWindow(start, end);
        return Exam.create(INSTITUTION, "Maths Mock", ExamType.MOCK, "<p>Good luck</p>",
                config, window, ADMIN, NOW);
    }

    private static Instant hourFromNow() {
        return NOW.plusSeconds(3600);
    }
}
