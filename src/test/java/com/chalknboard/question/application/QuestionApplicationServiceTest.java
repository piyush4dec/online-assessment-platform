package com.chalknboard.question.application;

import com.chalknboard.question.application.internal.QuestionApplicationService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.question.domain.ExamEditabilityPort;
import com.chalknboard.question.domain.Question;
import com.chalknboard.question.domain.QuestionRepository;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.QuestionType;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import com.chalknboard.shared.domain.TenantContext;
import com.chalknboard.testsupport.TenantScope;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

class QuestionApplicationServiceTest {

    private final UUID tenant = UUID.randomUUID();
    private final UUID exam = UUID.randomUUID();

    @RegisterExtension
    TenantScope tenantScope = new TenantScope(() -> tenant);
    private final InMemoryQuestions repo = new InMemoryQuestions();
    private final Map<UUID, String> examStatus = new HashMap<>();
    private QuestionApplicationService service;

    @BeforeEach
    void setUp() {
        service = new QuestionApplicationService(repo, examId -> Optional.ofNullable(examStatus.get(examId)));
        examStatus.put(exam, "DRAFT");
    }

    @Test
    void addAppendsQuestionWithNextDisplayOrder() {
        QuestionResponse first = service.add(exam, single("Q1"));
        QuestionResponse second = service.add(exam, single("Q2"));

        assertThat(first.displayOrder()).isEqualTo(1);
        assertThat(second.displayOrder()).isEqualTo(2);
        assertThat(first.options()).hasSize(2);
    }

    @Test
    void addIsRefusedOnceExamLeavesDraft() {
        examStatus.put(exam, "PUBLISHED");

        assertCode(() -> service.add(exam, single("Q1")), "EXAM_NOT_IN_STATE_DRAFT");
        assertThat(repo.all()).isEmpty();
    }

    @Test
    void examOwnedByAnotherTenantLooksLikeNotFound() {
        examStatus.clear();

        assertThatThrownBy(() -> service.add(exam, single("Q1")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void updateRevisesQuestionInPlace() {
        UUID id = service.add(exam, single("Old")).id();

        QuestionResponse updated = service.update(exam, id, single("New"));

        assertThat(updated.text()).isEqualTo("New");
        assertThat(repo.all()).hasSize(1);
    }

    @Test
    void updateOfQuestionFromAnotherExamIsNotFound() {
        UUID id = service.add(exam, single("Q1")).id();
        UUID otherExam = UUID.randomUUID();
        examStatus.put(otherExam, "DRAFT");

        assertThatThrownBy(() -> service.update(otherExam, id, single("X")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void removeSoftDeletesAndHidesFromCounts() {
        UUID id = service.add(exam, single("Q1")).id();
        service.add(exam, single("Q2"));

        service.remove(exam, id);

        assertThat(service.countActive(exam)).isEqualTo(1);
        assertThat(service.list(exam)).hasSize(1);
    }

    @Test
    void removingTwiceIsNotFound() {
        UUID id = service.add(exam, single("Q1")).id();
        service.remove(exam, id);

        assertThatThrownBy(() -> service.remove(exam, id)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void importSavesEveryValidRow() {
        CsvImportResult result = service.importAll(exam, List.of(single("A"), single("B"), single("C")));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.imported()).isEqualTo(3);
        assertThat(service.countActive(exam)).isEqualTo(3);
    }

    @Test
    void importIsAllOrNothingWhenAnyRowIsInvalid() {
        QuestionCommand broken = new QuestionCommand("Bad", QuestionType.MCQ_SINGLE,
                List.of(new OptionCommand("A", "a", true), new OptionCommand("B", "b", true)), null, null);

        CsvImportResult result = service.importAll(exam, List.of(single("Good"), broken));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.imported()).isZero();
        assertThat(result.errors()).containsExactly("Row 2: MCQ_SINGLE_NEEDS_ONE_CORRECT");
        assertThat(repo.all()).isEmpty();
    }

    @Test
    void importAppendsAfterExistingQuestions() {
        service.add(exam, single("Existing"));

        service.importAll(exam, List.of(single("Imported")));

        assertThat(service.list(exam)).extracting(QuestionResponse::displayOrder).containsExactly(1, 2);
    }

    @Test
    void candidateViewHasNoAnswerKeyAndRespectsOrder() {
        service.add(exam, single("First"));
        service.add(exam, single("Second"));

        QuestionForCandidate q = service.getForCandidate(exam, 1, null, false);

        assertThat(q.text()).isEqualTo("Second");
        assertThat(q.index()).isEqualTo(1);
        assertThat(q.total()).isEqualTo(2);
        assertThat(q.options()).extracting(QuestionForCandidate.Option::label).containsExactly("A", "B");
    }

    @Test
    void candidateIndexOutOfRangeIsNotFound() {
        service.add(exam, single("Only"));

        assertThatThrownBy(() -> service.getForCandidate(exam, 1, null, false))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.getForCandidate(exam, -1, null, false))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void seededCandidateOrderIsStableAcrossCalls() {
        for (int i = 1; i <= 6; i++) {
            service.add(exam, single("Q" + i));
        }

        String first = service.getForCandidate(exam, 0, 77L, true).text();
        String again = service.getForCandidate(exam, 0, 77L, true).text();

        assertThat(again).isEqualTo(first);
        assertThat(service.getAllActiveIds(exam)).hasSize(6);
    }

    @Test
    void answerKeysExposeCorrectLabelsAndOverrides() {
        service.add(exam, single("Q1"));

        List<AnswerKeyView> keys = service.answerKeys(exam);

        assertThat(keys).hasSize(1);
        assertThat(keys.get(0).correctLabels()).containsExactly("B");
        assertThat(keys.get(0).type()).isEqualTo(QuestionType.MCQ_SINGLE);
        assertThat(keys.get(0).marksOverride()).isEqualByComparingTo(BigDecimal.ONE);
    }

    @Test
    void questionsAreScopedToTenant() {
        service.add(exam, single("Mine"));

        TenantContext.runAs(UUID.randomUUID(), () -> {
            examStatus.put(exam, "DRAFT");

            assertThat(service.getAllActiveIds(exam)).hasSize(1);
        });
        assertThat(repo.all().get(0).getInstitutionId()).isEqualTo(tenant);
    }

    private static QuestionCommand single(String text) {
        return new QuestionCommand(text, QuestionType.MCQ_SINGLE, List.of(
                new OptionCommand("A", "one", false),
                new OptionCommand("B", "two", true)), 60, BigDecimal.ONE);
    }

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo(code));
    }

    static class InMemoryQuestions implements QuestionRepository {

        private final Map<UUID, Question> byId = new HashMap<>();

        @Override
        public Question save(Question question) {
            byId.put(question.getId(), question);
            return question;
        }

        @Override
        public Optional<Question> findById(UUID id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public List<Question> findActiveByExamId(UUID examId) {
            List<Question> result = new ArrayList<>();
            for (Question q : byId.values()) {
                if (q.getExamId().equals(examId) && q.isActive()) {
                    result.add(q);
                }
            }
            result.sort((a, b) -> Integer.compare(a.getDisplayOrder(), b.getDisplayOrder()));
            return result;
        }

        List<Question> all() {
            return new ArrayList<>(byId.values());
        }
    }
}
