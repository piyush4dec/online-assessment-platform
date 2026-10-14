package com.chalknboard.question.infra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Persistence shape of {@link com.chalknboard.question.domain.QuestionOption}. Kept out of the domain. */
@Entity
@Table(name = "question_options")
class QuestionOptionEntity {

    @Id
    private UUID id;

    @Column(name = "option_label", nullable = false)
    private String optionLabel;

    @Column(name = "option_text", nullable = false)
    private String optionText;

    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    @Column(name = "display_order")
    private Integer displayOrder;

    @SuppressWarnings("NullAway")
    protected QuestionOptionEntity() {
    }

    QuestionOptionEntity(UUID id, String optionLabel, String optionText, boolean correct, Integer displayOrder) {
        this.id = id;
        this.optionLabel = optionLabel;
        this.optionText = optionText;
        this.correct = correct;
        this.displayOrder = displayOrder;
    }

    UUID getId() {
        return id;
    }

    String getOptionLabel() {
        return optionLabel;
    }

    String getOptionText() {
        return optionText;
    }

    boolean isCorrect() {
        return correct;
    }

    Integer getDisplayOrder() {
        return displayOrder;
    }
}
