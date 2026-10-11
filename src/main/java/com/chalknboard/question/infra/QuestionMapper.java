package com.chalknboard.question.infra;

import com.chalknboard.question.domain.Question;
import com.chalknboard.question.domain.QuestionOption;
import java.util.List;

/** Translates between the pure {@link Question} aggregate and its persistence entity. */
final class QuestionMapper {

    private QuestionMapper() {
    }

    static Question toDomain(QuestionEntity entity) {
        List<QuestionOption> options = entity.getOptions().stream()
                .map(o -> QuestionOption.reconstitute(o.getId(), o.getOptionLabel(), o.getOptionText(),
                        o.isCorrect(), o.getDisplayOrder()))
                .toList();
        return Question.reconstitute(
                entity.getId(),
                entity.getInstitutionId(),
                entity.getExamId(),
                entity.getQuestionText(),
                entity.getQuestionType(),
                entity.getDisplayOrder(),
                entity.getTimeLimitSecs(),
                entity.getMarksOverride(),
                entity.getStatus(),
                options);
    }

    static QuestionEntity toEntity(Question question) {
        QuestionEntity entity = new QuestionEntity(
                question.getId(),
                question.getInstitutionId(),
                question.getExamId(),
                question.getQuestionText(),
                question.getQuestionType(),
                question.getDisplayOrder(),
                question.getTimeLimitSecs(),
                question.getMarksOverride(),
                question.getStatus());
        for (QuestionOption option : question.getOptions()) {
            entity.addOption(new QuestionOptionEntity(
                    option.getId(),
                    option.getOptionLabel(),
                    option.getOptionText(),
                    option.isCorrect(),
                    option.getDisplayOrder()));
        }
        return entity;
    }
}
