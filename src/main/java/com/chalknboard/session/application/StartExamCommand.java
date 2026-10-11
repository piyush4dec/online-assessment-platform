package com.chalknboard.session.application;

import java.util.UUID;

/** Candidate identity proof plus request metadata for starting an attempt. */
public record StartExamCommand(
        String inviteToken,
        String email,
        UUID examId,
        String ipAddress,
        String userAgent
) {
}
