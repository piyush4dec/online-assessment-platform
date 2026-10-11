package com.chalknboard.session.domain;

/** What {@link ExamSession#submitAnswer} produced: the stored answer, remaining time, and next index. */
public record AnswerRecord(CandidateAnswer answer, long remainingMs, int nextQuestionIdx) {
}
