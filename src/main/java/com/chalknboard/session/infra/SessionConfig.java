package com.chalknboard.session.infra;

import com.chalknboard.candidate.domain.ports.CandidateVerificationPort;
import com.chalknboard.candidate.application.CandidateNotificationUseCase;
import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.SessionLifecyclePort;
import com.chalknboard.exam.domain.ports.out.ExamStateCache;
import com.chalknboard.question.application.QuestionQueryUseCase;
import com.chalknboard.session.application.AutoSubmitAllUseCase;
import com.chalknboard.session.domain.AnswerRepository;
import com.chalknboard.session.domain.CandidatePort;
import com.chalknboard.session.domain.ExamStatePort;
import com.chalknboard.session.domain.QuestionPort;
import com.chalknboard.session.domain.RecoveryRequestRepository;
import com.chalknboard.session.domain.SessionRepository;
import com.chalknboard.session.domain.SessionStateStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Composition root for the session context: persistence, hot state, and the cross-context ACL ports. */
@Configuration
class SessionConfig {

    @Bean
    SessionRepository sessionRepository(SessionJpaRepository jpa) {
        return new SessionJpaAdapter(jpa);
    }

    @Bean
    AnswerRepository answerRepository(AnswerJpaRepository jpa) {
        return new AnswerJpaAdapter(jpa);
    }

    @Bean
    RecoveryRequestRepository recoveryRequestRepository(RecoveryRequestJpaRepository jpa) {
        return new RecoveryRequestJpaAdapter(jpa);
    }

    @Bean
    SessionStateStore sessionStateStore(StringRedisTemplate redis) {
        return new SessionRedisStateAdapter(redis);
    }

    @Bean
    ExamStatePort examStatePort(ExamQueryPort exams, ExamStateCache examStateCache) {
        return new ExamStateAclAdapter(exams, examStateCache);
    }

    @Bean
    CandidatePort candidatePort(CandidateVerificationPort candidates, CandidateNotificationUseCase contacts) {
        return new CandidateAclAdapter(candidates, contacts);
    }

    @Bean
    QuestionPort questionPort(QuestionQueryUseCase questions) {
        return new QuestionAclAdapter(questions);
    }

    /** Serves the exam context's pause/resume/force-close; implemented here so only session reads exam. */
    @Bean
    SessionLifecyclePort examSessionLifecyclePort(AutoSubmitAllUseCase sessions) {
        return new ExamSessionLifecycleAdapter(sessions);
    }
}
