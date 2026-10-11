package com.chalknboard.session.application;

import java.util.UUID;

/** Result of the pre-exam verify step: the candidate is confirmed for this exam. */
public record VerifySessionResponse(UUID candidateId, UUID examId) {
}
