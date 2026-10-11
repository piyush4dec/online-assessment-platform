package com.chalknboard.result.infra;

import com.chalknboard.result.application.CandidateResultResponse;
import com.chalknboard.result.application.GetCandidateResultUseCase;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.infra.RequiresRole;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Candidate-facing result read. */
@RestController
@RequestMapping("/api/v1/sessions")
class ResultController {

    private final GetCandidateResultUseCase results;

    ResultController(GetCandidateResultUseCase results) {
        this.results = results;
    }

    @GetMapping("/{sessionId}/result")
    @RequiresRole(UserRole.CANDIDATE)
    CandidateResultResponse result(@PathVariable UUID sessionId,
                                   @AuthenticationPrincipal AuthPrincipal principal) {
        return results.getForSession(sessionId, principal.subjectId());
    }
}
