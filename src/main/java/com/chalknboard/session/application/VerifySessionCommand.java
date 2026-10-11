package com.chalknboard.session.application;

import java.util.UUID;

/** Candidate identity proof for the pre-exam verify step. */
public record VerifySessionCommand(String inviteToken, String email, UUID examId) {
}
