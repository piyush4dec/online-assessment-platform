package com.chalknboard.candidate.application;

import java.util.List;
import java.util.UUID;

public interface ListCandidatesUseCase {

    List<CandidateResponse> list(UUID examId);
}
