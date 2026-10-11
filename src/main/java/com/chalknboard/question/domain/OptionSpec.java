package com.chalknboard.question.domain;

import com.chalknboard.shared.domain.BusinessRuleException;

/** Input description of one answer option, used to build or revise a question. */
public record OptionSpec(String label, String text, boolean correct) {

    public OptionSpec {
        if (label == null || label.isBlank()) {
            throw new BusinessRuleException("OPTION_LABEL_REQUIRED");
        }
        if (text == null || text.isBlank()) {
            throw new BusinessRuleException("OPTION_TEXT_REQUIRED");
        }
        label = label.trim().toUpperCase(java.util.Locale.ROOT);
        text = text.trim();
    }
}
