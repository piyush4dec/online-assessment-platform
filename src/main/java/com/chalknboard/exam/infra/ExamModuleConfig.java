package com.chalknboard.exam.infra;

import com.chalknboard.candidate.application.CandidateCountUseCase;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.CandidateCountPort;
import com.chalknboard.exam.domain.ports.out.ExamRepository;
import com.chalknboard.exam.domain.ports.out.ExamStateCache;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Composition root for the exam context.
 *
 * <p>There are no {@code @Lazy} proxies here. Cross-context readers (question, session, result,
 * notification) depend on the leaf {@link ExamQueryPort} rather than on the exam orchestrator, so the
 * bean graph is acyclic by construction. See {@link ExamQueryPort} for the rationale.
 */
@Configuration
class ExamModuleConfig {

    @Bean
    ExamRepository examRepository(ExamJpaRepository jpa) {
        return new ExamJpaAdapter(jpa);
    }

    @Bean
    ExamStateCache examStateCache(StringRedisTemplate redis) {
        return new ExamRedisAdapter(redis);
    }

    /** Published read contract used by every other context; depends only on the repository (leaf). */
    @Bean
    ExamQueryPort examQueryPort(ExamRepository examRepository) {
        return new ExamQueryAdapter(examRepository);
    }

    /** Publish validation counts candidates through the candidate context's inbound query port. */
    @Bean
    CandidateCountPort candidateCountPort(CandidateCountUseCase candidates) {
        return new CandidateCountAclAdapter(candidates);
    }
}
