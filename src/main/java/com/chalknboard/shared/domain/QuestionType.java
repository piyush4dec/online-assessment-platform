package com.chalknboard.shared.domain;

/** Question format. Lives in the shared kernel because the scoring policy depends on it. */
public enum QuestionType {
    MCQ_SINGLE,
    MCQ_MULTI,
    TRUE_FALSE
}
