package com.chalknboard.question.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.question.domain.OptionSpec;
import com.chalknboard.question.domain.Question;
import com.chalknboard.question.domain.QuestionOption;
import com.chalknboard.question.domain.QuestionStatus;
import com.chalknboard.shared.domain.QuestionType;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QuestionMapperTest {

    private static final UUID INSTITUTION = UUID.randomUUID();
    private static final UUID EXAM = UUID.randomUUID();

    @Test
    void toEntityMapsScalarsAndOwnedOptions() {
        Question question = question();

        QuestionEntity entity = QuestionMapper.toEntity(question);

        assertThat(entity.getId()).isEqualTo(question.getId());
        assertThat(entity.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(entity.getExamId()).isEqualTo(EXAM);
        assertThat(entity.getQuestionText()).isEqualTo("Capital of France?");
        assertThat(entity.getQuestionType()).isEqualTo(QuestionType.MCQ_SINGLE);
        assertThat(entity.getDisplayOrder()).isEqualTo(2);
        assertThat(entity.getTimeLimitSecs()).isEqualTo(45);
        assertThat(entity.getMarksOverride()).isEqualByComparingTo("3.00");
        assertThat(entity.getStatus()).isEqualTo(QuestionStatus.ACTIVE);
        assertThat(entity.getOptions()).extracting(QuestionOptionEntity::getOptionLabel)
                .containsExactly("A", "B", "C", "D");
    }

    @Test
    void roundTripPreservesContentAndOptions() {
        Question original = question();

        Question mapped = QuestionMapper.toDomain(QuestionMapper.toEntity(original));

        assertThat(mapped.getId()).isEqualTo(original.getId());
        assertThat(mapped.getInstitutionId()).isEqualTo(INSTITUTION);
        assertThat(mapped.getExamId()).isEqualTo(EXAM);
        assertThat(mapped.getQuestionText()).isEqualTo(original.getQuestionText());
        assertThat(mapped.getQuestionType()).isEqualTo(QuestionType.MCQ_SINGLE);
        assertThat(mapped.getDisplayOrder()).isEqualTo(2);
        assertThat(mapped.getTimeLimitSecs()).isEqualTo(45);
        assertThat(mapped.getMarksOverride()).isEqualByComparingTo("3.00");
        assertThat(mapped.getStatus()).isEqualTo(QuestionStatus.ACTIVE);
        assertThat(mapped.correctLabels()).containsExactly("B");
        assertThat(mapped.getOptions()).extracting(QuestionOption::getOptionLabel)
                .containsExactly("A", "B", "C", "D");
        assertThat(mapped.getOptions()).extracting(QuestionOption::getDisplayOrder)
                .containsExactly(0, 1, 2, 3);
    }

    @Test
    void roundTripKeepsOptionIdsSoUpdatesDoNotRecreateRows() {
        Question original = question();

        Question mapped = QuestionMapper.toDomain(QuestionMapper.toEntity(original));

        assertThat(mapped.getOptions()).extracting(QuestionOption::getId)
                .containsExactlyElementsOf(original.getOptions().stream().map(QuestionOption::getId).toList());
    }

    @Test
    void scoringBehaviourSurvivesRoundTrip() {
        Question mapped = QuestionMapper.toDomain(QuestionMapper.toEntity(question()));

        assertThat(mapped.scoreAnswer(List.of("B"), new BigDecimal("1.00"))).isEqualByComparingTo("3.00");
        assertThat(mapped.scoreAnswer(List.of("A"), new BigDecimal("1.00"))).isEqualByComparingTo("0.00");
    }

    @Test
    void roundTripPreservesSoftDeletedStatus() {
        Question original = question();
        original.softDelete();

        Question mapped = QuestionMapper.toDomain(QuestionMapper.toEntity(original));

        assertThat(mapped.isActive()).isFalse();
        assertThat(mapped.getStatus()).isEqualTo(QuestionStatus.DELETED);
    }

    private static Question question() {
        List<OptionSpec> specs = List.of(
                new OptionSpec("A", "Berlin", false),
                new OptionSpec("B", "Paris", true),
                new OptionSpec("C", "Madrid", false),
                new OptionSpec("D", "Rome", false));
        return Question.create(INSTITUTION, EXAM, "Capital of France?", QuestionType.MCQ_SINGLE,
                specs, 45, new BigDecimal("3.00"), 2);
    }
}
