package com.chalknboard.session.application;

import java.util.List;
import java.util.UUID;

/** One stored answer, as the result context needs to see it. A session-local ACL view. */
public record AnswerView(UUID questionId, List<String> selectedOptions, boolean unanswered) {
}
