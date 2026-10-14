package com.chalknboard.question.infra;

import com.chalknboard.exam.domain.ports.in.ExamQueryPort;
import com.chalknboard.exam.domain.ports.out.ExamDependencies.QuestionCountPort;
import com.chalknboard.question.application.QuestionQueryUseCase;
import com.chalknboard.question.domain.ExamEditabilityPort;
import com.chalknboard.question.domain.QuestionRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Composition root for the question context. */
@Configuration
class QuestionModuleConfig {

    @Bean
    QuestionRepository questionRepository(QuestionJpaRepository jpa) {
        return new QuestionJpaAdapter(jpa);
    }

    @Bean
    ExamEditabilityPort examEditabilityPort(ExamQueryPort examQueryPort) {
        return new ExamStatusAclAdapter(examQueryPort);
    }

    /** Serves the exam context's publish validation; implemented here so only question reads exam. */
    @Bean
    QuestionCountPort examQuestionCountPort(QuestionQueryUseCase questions) {
        return new ExamQuestionCountAdapter(questions);
    }
}
