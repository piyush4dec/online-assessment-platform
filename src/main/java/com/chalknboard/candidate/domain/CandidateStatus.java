package com.chalknboard.candidate.domain;

/**
 * Candidate lifecycle within an exam. MVP1 only distinguishes a registered candidate from one the
 * admin has removed; invitation state is tracked separately via {@code inviteSentAt}.
 */
public enum CandidateStatus {
    REGISTERED,
    REMOVED
}
