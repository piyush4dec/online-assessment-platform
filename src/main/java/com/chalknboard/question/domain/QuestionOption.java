package com.chalknboard.question.domain;

import java.util.UUID;

/**
 * Answer option. Owned by {@link Question}; never loaded or saved on its own. Pure domain type:
 * persistence is handled by an infrastructure mapper and JPA entity.
 */
public class QuestionOption {

    private final UUID id;
    private final String optionLabel;
    private final String optionText;
    private final boolean correct;
    private final Integer displayOrder;

    private QuestionOption(UUID id, String optionLabel, String optionText, boolean correct, Integer displayOrder) {
        this.id = id;
        this.optionLabel = optionLabel;
        this.optionText = optionText;
        this.correct = correct;
        this.displayOrder = displayOrder;
    }

    static QuestionOption of(OptionSpec spec, int order) {
        return new QuestionOption(UUID.randomUUID(), spec.label(), spec.text(), spec.correct(), order);
    }

    /** Rebuilds the option from persisted state. Intended for infrastructure mappers only. */
    public static QuestionOption reconstitute(UUID id, String optionLabel, String optionText,
                                              boolean correct, Integer displayOrder) {
        return new QuestionOption(id, optionLabel, optionText, correct, displayOrder);
    }

    public UUID getId() {
        return id;
    }

    public String getOptionLabel() {
        return optionLabel;
    }

    public String getOptionText() {
        return optionText;
    }

    public boolean isCorrect() {
        return correct;
    }

    public Integer getDisplayOrder() {
        return displayOrder;
    }
}
