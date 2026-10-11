package com.chalknboard.candidate.application;

import java.util.UUID;

public interface RegisterCandidateUseCase {

    CandidateResponse register(UUID examId, AddCandidateCommand command);
}
