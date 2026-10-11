package com.chalknboard.result.domain;

import java.util.List;
import java.util.UUID;

/** A stored answer as the result context sees it. A result-local ACL view. */
public record ResultAnswer(UUID questionId, List<String> selectedOptions, boolean unanswered) {

    public ResultAnswer {
        selectedOptions = selectedOptions == null ? List.of() : List.copyOf(selectedOptions);
    }
}
