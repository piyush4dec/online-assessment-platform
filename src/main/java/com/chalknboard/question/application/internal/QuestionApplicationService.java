package com.chalknboard.question.application.internal;

import com.chalknboard.question.application.AddQuestionUseCase;
import com.chalknboard.question.application.AnswerKeyView;
import com.chalknboard.question.application.CsvImportResult;
import com.chalknboard.question.application.ImportQuestionsUseCase;
import com.chalknboard.question.application.ListQuestionsUseCase;
import com.chalknboard.question.application.QuestionCommand;
import com.chalknboard.question.application.QuestionForCandidate;
import com.chalknboard.question.application.QuestionQueryUseCase;
import com.chalknboard.question.application.QuestionResponse;
import com.chalknboard.question.application.RemoveQuestionUseCase;
import com.chalknboard.question.application.UpdateQuestionUseCase;
import com.chalknboard.question.domain.ExamEditabilityPort;
import com.chalknboard.question.domain.OptionSpec;
import com.chalknboard.question.domain.Question;
import com.chalknboard.question.domain.QuestionOption;
import com.chalknboard.question.domain.QuestionOrdering;
import com.chalknboard.question.domain.QuestionRepository;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import com.chalknboard.shared.domain.TenantContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Question bank management (exam-scoped in MVP1) and the candidate-facing query port. */
@Service
@Transactional
public class QuestionApplicationService implements AddQuestionUseCase, UpdateQuestionUseCase,
        RemoveQuestionUseCase, ImportQuestionsUseCase, ListQuestionsUseCase, QuestionQueryUseCase {

    private static final String EXAM_DRAFT = "DRAFT";

    private final QuestionRepository questionRepository;
    private final ExamEditabilityPort exams;

    private static final Logger log = LoggerFactory.getLogger(QuestionApplicationService.class);

    public QuestionApplicationService(QuestionRepository questionRepository, ExamEditabilityPort exams) {
        this.questionRepository = questionRepository;
        this.exams = exams;
    }

    @Override
    public QuestionResponse add(UUID examId, QuestionCommand command) {
        requireEditableExam(examId);
        int nextOrder = questionRepository.findActiveByExamId(examId).size() + 1;
        Question question = build(examId, command, nextOrder);
        return QuestionResponse.from(questionRepository.save(question));
    }

    @Override
    public QuestionResponse update(UUID examId, UUID questionId, QuestionCommand command) {
        requireEditableExam(examId);
        Question question = requireQuestion(examId, questionId);
        question.revise(command.text(), command.type(), toSpecs(command),
                command.timeLimitSecs(), command.marksOverride());
        return QuestionResponse.from(questionRepository.save(question));
    }

    @Override
    public void remove(UUID examId, UUID questionId) {
        requireEditableExam(examId);
        Question question = requireQuestion(examId, questionId);
        question.softDelete();
        questionRepository.save(question);
    }

    /**
     * All-or-nothing: every row is validated against the domain first. If any row fails, nothing is
     * saved and every failure is reported with its row number.
     */
    @Override
    public CsvImportResult importAll(UUID examId, List<QuestionCommand> commands) {
        requireEditableExam(examId);
        int startOrder = questionRepository.findActiveByExamId(examId).size() + 1;
        List<Question> built = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < commands.size(); i++) {
            try {
                built.add(build(examId, commands.get(i), startOrder + i));
            } catch (BusinessRuleException invalid) {
                errors.add("Row " + (i + 1) + ": " + invalid.code());
            }
        }
        if (!errors.isEmpty()) {
            log.info("Question import rejected examId={} errors={}", examId, errors.size());
            return CsvImportResult.rejected(errors);
        }
        built.forEach(questionRepository::save);
        log.info("Question import succeeded examId={} questions={}", examId, built.size());
        return CsvImportResult.success(built.size());
    }

    @Override
    @Transactional(readOnly = true)
    public List<QuestionResponse> list(UUID examId) {
        requireOwnedExam(examId);
        return questionRepository.findActiveByExamId(examId).stream().map(QuestionResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public QuestionForCandidate getForCandidate(UUID examId, int index, @Nullable Long seed, boolean shuffleOptions) {
        List<Question> ordered = QuestionOrdering.order(questionRepository.findActiveByExamId(examId), seed);
        if (index < 0 || index >= ordered.size()) {
            throw new ResourceNotFoundException("Question at index", index);
        }
        Question question = ordered.get(index);
        List<QuestionOption> options = shuffleOptions ? QuestionOrdering.options(question, seed) : question.getOptions();
        return QuestionForCandidate.of(question, index, ordered.size(), options);
    }

    @Override
    @Transactional(readOnly = true)
    public QuestionForCandidate getById(UUID examId, UUID questionId, int index, int total, @Nullable Long seed,
            boolean shuffleOptions) {
        Question question = questionRepository.findById(questionId)
                .filter(Question::isActive)
                .filter(q -> q.getExamId().equals(examId))
                .orElseThrow(() -> new ResourceNotFoundException("Question", questionId));
        List<QuestionOption> options = shuffleOptions ? QuestionOrdering.options(question, seed) : question.getOptions();
        return QuestionForCandidate.of(question, index, total, options);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> shuffleIds(List<UUID> authoredOrderIds, @Nullable Long seed) {
        List<UUID> copy = new ArrayList<>(authoredOrderIds);
        if (seed != null) {
            Collections.shuffle(copy, new Random(seed));
        }
        return copy;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> getAllActiveIds(UUID examId) {
        return questionRepository.findActiveByExamId(examId).stream()
                .sorted(Comparator.comparing(q -> q.getDisplayOrder() == null ? Integer.MAX_VALUE
                        : q.getDisplayOrder()))
                .map(Question::getId)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public int countActive(UUID examId) {
        return questionRepository.findActiveByExamId(examId).size();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnswerKeyView> answerKeys(UUID examId) {
        return questionRepository.findActiveByExamId(examId).stream()
                .map(q -> new AnswerKeyView(q.getId(), q.getQuestionType(), q.correctLabels(), q.getMarksOverride()))
                .toList();
    }

    private Question build(UUID examId, QuestionCommand command, int displayOrder) {
        UUID tenant = TenantContext.require();
        return Question.create(tenant, examId, command.text(), command.type(), toSpecs(command),
                command.timeLimitSecs(), command.marksOverride(), displayOrder);
    }

    private static List<OptionSpec> toSpecs(QuestionCommand command) {
        if (command.options() == null) {
            return List.of();
        }
        return command.options().stream()
                .map(o -> new OptionSpec(o.label(), o.text(), o.correct()))
                .toList();
    }

    private Question requireQuestion(UUID examId, UUID questionId) {
        UUID tenant = TenantContext.require();
        return questionRepository.findById(questionId)
                .filter(Question::isActive)
                .filter(q -> q.getExamId().equals(examId) && q.getInstitutionId().equals(tenant))
                .orElseThrow(() -> new ResourceNotFoundException("Question", questionId));
    }

    private void requireEditableExam(UUID examId) {
        String status = requireOwnedExam(examId);
        if (!EXAM_DRAFT.equals(status)) {
            throw new BusinessRuleException("EXAM_NOT_IN_STATE_DRAFT",
                    "Questions can only change while the exam is a draft");
        }
    }

    private String requireOwnedExam(UUID examId) {
        return exams.statusOf(examId).orElseThrow(() -> new ResourceNotFoundException("Exam", examId));
    }
}
