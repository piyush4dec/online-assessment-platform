package com.chalknboard.candidate.application;

/** One candidate to register, whether entered manually or parsed from a CSV row. */
public record AddCandidateCommand(
        String firstName,
        String lastName,
        String email,
        String rollNumber,
        String section) {
}
