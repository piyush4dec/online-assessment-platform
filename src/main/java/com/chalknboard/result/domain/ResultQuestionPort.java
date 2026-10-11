package com.chalknboard.result.domain;

import java.util.List;
import java.util.UUID;

/** ACL port over the question context: the scoring inputs for every active question. */
public interface ResultQuestionPort {

    List<ResultQuestion> getActiveQuestions(UUID examId);
}
