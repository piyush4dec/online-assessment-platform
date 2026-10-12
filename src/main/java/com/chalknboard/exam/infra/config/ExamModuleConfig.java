package com.chalknboard.exam.infra.config;

import com.chalknboard.candidate.application.CandidateCountUseCase;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.CandidateCountPort;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.QuestionCountPort;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.SessionLifecyclePort;
import com.chalknboard.exam.domain.ports.out.ExamRepository;
import com.chalknboard.exam.domain.ports.out.ExamStateCache;
import com.chalknboard.exam.infra.adapter.out.cache.ExamRedisAdapter;
import com.chalknboard.exam.infra.adapter.out.client.CandidateCountAclAdapter;
import com.chalknboard.exam.infra.adapter.out.client.QuestionCountAclAdapter;
import com.chalknboard.exam.infra.adapter.out.client.SessionLifecycleAclAdapter;
import com.chalknboard.exam.infra.adapter.out.persistence.ExamJpaAdapter;
import com.chalknboard.exam.infra.adapter.out.persistence.ExamJpaRepository;
import com.chalknboard.question.application.QuestionQueryUseCase;
import com.chalknboard.session.application.AutoSubmitAllUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Composition root for the exam context. */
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

    /**
     * Lazy to break the Exam ↔ Question constructor cycle: the question context reads exam status
     * through its own ACL, so exam cannot depend on question eagerly.
     */
    @Bean
    @Lazy
    QuestionCountPort questionCountPort(QuestionQueryUseCase questions) {
        return new QuestionCountAclAdapter(questions);
    }

    @Bean
    CandidateCountPort candidateCountPort(CandidateCountUseCase candidates) {
        return new CandidateCountAclAdapter(candidates);
    }

    /** Lazy to break the Exam ↔ Session constructor cycle (session reads exam config through its ACL). */
    @Bean
    @Lazy
    SessionLifecyclePort sessionLifecyclePort(AutoSubmitAllUseCase sessions) {
        return new SessionLifecycleAclAdapter(sessions);
    }
}
