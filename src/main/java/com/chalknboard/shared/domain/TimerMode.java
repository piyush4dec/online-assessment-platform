package com.chalknboard.shared.domain;

/**
 * Controls how time is enforced during an exam and whether candidates may navigate freely.
 *
 * <p>QUESTION — each question has its own countdown; the candidate must submit before time expires
 *               and cannot return to a previous question. The overall umbrella acts as a hard stop
 *               but is not shown to the candidate.
 *
 * <p>EXAM — a single umbrella countdown covers the whole exam; the candidate may navigate to any
 *           question at any time, revisit and change answers, and submit the exam when ready.
 *           Per-question timers are not used or shown.
 */
public enum TimerMode {
    QUESTION,
    EXAM
}
