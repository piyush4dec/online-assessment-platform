package com.chalknboard.session.application;

import java.util.List;
import java.util.UUID;

/** One answer as submitted by the candidate's browser. */
public record SubmitAnswerCommand(UUID questionId, List<String> selectedOptions, int timeTakenMs) {
}
