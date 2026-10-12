package com.chalknboard.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.auth.domain.HashedPassword;
import com.chalknboard.auth.domain.User;
import com.chalknboard.candidate.domain.ExamCandidate;
import com.chalknboard.candidate.domain.InviteToken;
import com.chalknboard.exam.domain.model.Exam;
import com.chalknboard.notification.domain.EmailJob;
import com.chalknboard.proctoring.domain.ActivityEvent;
import com.chalknboard.exam.domain.model.ExamConfig;
import com.chalknboard.exam.domain.model.ExamWindow;
import com.chalknboard.question.domain.Question;
import com.chalknboard.question.domain.QuestionOption;
import com.chalknboard.result.domain.CandidateResult;
import com.chalknboard.result.domain.ExamResult;
import com.chalknboard.result.domain.ExamSummary;
import com.chalknboard.result.domain.QuestionAnalysisReport;
import com.chalknboard.result.domain.RankListReport;
import com.chalknboard.result.domain.ReportJob;
import com.chalknboard.result.domain.ResultAnswer;
import com.chalknboard.result.domain.ResultExamConfig;
import com.chalknboard.result.domain.ResultQuestion;
import com.chalknboard.result.domain.ResultSession;
import com.chalknboard.result.domain.Score;
import com.chalknboard.result.domain.ScoreBreakdown;
import com.chalknboard.session.domain.CandidateAnswer;
import com.chalknboard.session.domain.CandidateContact;
import com.chalknboard.session.domain.ExamSession;
import com.chalknboard.session.domain.RecoveryRequest;
import com.chalknboard.session.domain.SessionRedisState;
import com.chalknboard.session.domain.SessionTimer;
import com.chalknboard.shared.domain.Email;
import com.chalknboard.tenant.domain.Institution;
import com.chalknboard.tenant.domain.Subdomain;
import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Guards the Clean Architecture boundary the refactor restores: domain aggregates and value objects
 * must stay pure Java. Persistence and validation annotations belong in the infrastructure layer.
 */
class DomainPurityTest {

    private static final String[] FORBIDDEN_PREFIXES = {
            "jakarta.persistence",
            "jakarta.validation",
            "org.springframework",
            "org.hibernate",
            "javax.persistence"
    };

    @Test
    void domainTypesCarryNoFrameworkAnnotations() {
        List<Class<?>> domainTypes = List.of(
                Email.class,
                Institution.class,
                Subdomain.class,
                User.class,
                HashedPassword.class,
                Exam.class,
                ExamConfig.class,
                ExamWindow.class,
                Question.class,
                QuestionOption.class,
                ExamCandidate.class,
                InviteToken.class,
                ActivityEvent.class,
                ExamSession.class,
                CandidateAnswer.class,
                CandidateContact.class,
                RecoveryRequest.class,
                SessionTimer.class,
                SessionRedisState.class,
                EmailJob.class,
                CandidateResult.class,
                ExamResult.class,
                ExamSummary.class,
                Score.class,
                ScoreBreakdown.class,
                ResultAnswer.class,
                ResultQuestion.class,
                ResultSession.class,
                ResultExamConfig.class,
                ReportJob.class,
                RankListReport.class,
                QuestionAnalysisReport.class);

        for (Class<?> type : domainTypes) {
            assertNoFrameworkAnnotations(type);
        }
    }

    private static void assertNoFrameworkAnnotations(Class<?> type) {
        assertClean(type, type.getSimpleName());
        for (var field : type.getDeclaredFields()) {
            assertClean(field, type.getSimpleName() + "." + field.getName());
        }
        for (var method : type.getDeclaredMethods()) {
            assertClean(method, type.getSimpleName() + "#" + method.getName());
        }
        for (var constructor : type.getDeclaredConstructors()) {
            assertClean(constructor, type.getSimpleName() + ".<init>");
        }
    }

    private static void assertClean(AnnotatedElement element, String location) {
        List<String> offending = Arrays.stream(element.getAnnotations())
                .map(Annotation::annotationType)
                .map(Class::getName)
                .filter(DomainPurityTest::isForbidden)
                .toList();
        assertThat(offending).as("framework annotations on %s", location).isEmpty();
    }

    private static boolean isForbidden(String annotationName) {
        return Arrays.stream(FORBIDDEN_PREFIXES).anyMatch(annotationName::startsWith);
    }
}
