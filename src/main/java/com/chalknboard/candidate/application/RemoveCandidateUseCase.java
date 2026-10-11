package com.chalknboard.candidate.application;

import java.util.UUID;

public interface RemoveCandidateUseCase {

    void remove(UUID examId, UUID candidateId);
}
