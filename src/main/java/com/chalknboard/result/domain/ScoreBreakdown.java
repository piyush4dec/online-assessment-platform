package com.chalknboard.result.domain;

/** How a candidate's answers split into correct, incorrect and unanswered. */
public record ScoreBreakdown(int correct, int incorrect, int unanswered) {
}
