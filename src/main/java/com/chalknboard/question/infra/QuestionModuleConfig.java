package com.chalknboard.question.infra;

import com.chalknboard.exam.domain.ports.in.GetExamUseCase;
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
    ExamEditabilityPort examEditabilityPort(GetExamUseCase getExam) {
        return new ExamStatusAclAdapter(getExam);
    }
}
