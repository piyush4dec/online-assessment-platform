package com.chalknboard.session.domain;

import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** ACL port: candidate-safe question reads for the exam runner. */
public interface QuestionPort {

    SessionQuestion getForCandidate(UUID examId, int idx, @Nullable Long seed, boolean shuffle);

    SessionQuestion getById(UUID examId, UUID questionId, int idx, int total, @Nullable Long seed, boolean shuffle);

    List<UUID> shuffleIds(List<UUID> ids, @Nullable Long seed);

    List<UUID> getAllActiveIds(UUID examId);

    int countActive(UUID examId);
}
