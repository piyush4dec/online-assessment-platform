package com.chalknboard.session.domain;

import java.util.List;
import java.util.UUID;

/** ACL port: candidate-safe question reads for the exam runner. */
public interface QuestionPort {

    SessionQuestion getForCandidate(UUID examId, int idx, Long seed, boolean shuffle);

    List<UUID> getAllActiveIds(UUID examId);

    int countActive(UUID examId);
}
