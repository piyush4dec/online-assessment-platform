package com.chalknboard.exam.infra;

import com.chalknboard.candidate.application.CandidateCountUseCase;
import com.chalknboard.exam.domain.ExamDependencies.CandidateCountPort;
import com.chalknboard.exam.domain.ExamDependencies.QuestionCountPort;
import com.chalknboard.exam.domain.ExamDependencies.SessionLifecyclePort;
import com.chalknboard.exam.domain.ExamRepository;
import com.chalknboard.exam.domain.ExamStateCache;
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
