package com.chalknboard.result.domain;

import java.util.List;
import java.util.UUID;

/**
 * ACL port over the session (and candidate) context. The result context never reads session tables
 * directly; an adapter maps the other contexts' inbound ports to these result-local views.
 */
public interface ResultSessionPort {

    List<ResultSession> getCompletedSessions(UUID examId);

    List<ResultAnswer> getAnswers(UUID sessionId);

    int getRegisteredCandidateCount(UUID examId);

    int getStartedSessionCount(UUID examId);
}
