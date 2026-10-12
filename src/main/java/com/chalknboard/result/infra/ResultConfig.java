package com.chalknboard.result.infra;

import com.chalknboard.candidate.application.CandidateCountUseCase;
import com.chalknboard.candidate.application.CandidateRosterUseCase;
import com.chalknboard.exam.domain.ports.in.GetExamUseCase;
import com.chalknboard.question.application.QuestionQueryUseCase;
import com.chalknboard.result.domain.ReportCandidatePort;
import com.chalknboard.result.domain.ReportFormatter;
import com.chalknboard.result.domain.ReportLock;
import com.chalknboard.result.domain.ReportRepository;
import com.chalknboard.result.domain.ReportStorage;
import com.chalknboard.result.domain.ResultExamPort;
import com.chalknboard.result.domain.ResultQuestionPort;
import com.chalknboard.result.domain.ResultRepository;
import com.chalknboard.result.domain.ResultSessionPort;
import com.chalknboard.session.application.SessionResultSourceUseCase;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Composition root for the result context (scoring, reports and exports). */
@Configuration
class ResultConfig {

    @Bean
    ResultRepository resultRepository(CandidateResultJpaRepository results, ExamSummaryJpaRepository summaries) {
        return new ResultJpaAdapter(results, summaries);
    }

    @Bean
    ResultSessionPort resultSessionPort(SessionResultSourceUseCase sessions, CandidateCountUseCase candidates) {
        return new ResultSessionAclAdapter(sessions, candidates);
    }

    @Bean
    ResultQuestionPort resultQuestionPort(QuestionQueryUseCase questions) {
        return new ResultQuestionAclAdapter(questions);
    }

    @Bean
    ResultExamPort resultExamPort(GetExamUseCase exams) {
        return new ResultExamAclAdapter(exams);
    }

    @Bean
    ReportRepository reportRepository(ReportJobJpaRepository jobs) {
        return new ReportJpaAdapter(jobs);
    }

    @Bean
    ReportStorage reportStorage(@Value("${chalknboard.reports.dir:target/reports}") String dir,
                                @Value("${chalknboard.reports.base-url:http://localhost:8080/reports}") String baseUrl) {
        return new LocalReportStorage(Path.of(dir), baseUrl);
    }

    @Bean
    ReportLock reportLock(StringRedisTemplate redis) {
        return new RedisReportLock(redis);
    }

    @Bean
    ReportFormatter reportFormatter() {
        return new CsvReportAdapter();
    }

    @Bean
    ReportCandidatePort reportCandidatePort(CandidateRosterUseCase candidates) {
        return new ReportCandidateAclAdapter(candidates);
    }
}
