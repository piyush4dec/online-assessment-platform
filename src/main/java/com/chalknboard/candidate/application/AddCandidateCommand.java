package com.chalknboard.candidate.application;

import org.jspecify.annotations.Nullable;

/** One candidate to register, whether entered manually or parsed from a CSV row. */
public record AddCandidateCommand(
        String firstName,
        String lastName,
        String email,
        @Nullable String rollNumber,
        @Nullable String section) {
}
