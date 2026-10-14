package com.chalknboard.question.domain;

import com.chalknboard.shared.domain.AnswerScoring;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.QuestionType;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;

/**
 * Question aggregate. Owns its option set, the validity rules for each type, and its own scoring.
 * Pure domain type: persistence is handled by an infrastructure mapper and JPA entity.
 */
public class Question {

    static final int MIN_OPTIONS = 2;
    static final int MAX_OPTIONS = 6;

    private final UUID id;
    private final UUID institutionId;
    private final UUID examId;
    private String questionText;
    private QuestionType questionType;
    @Nullable private Integer displayOrder;
    @Nullable private Integer timeLimitSecs;
    @Nullable private BigDecimal marksOverride;
    private QuestionStatus status;
    private final List<QuestionOption> options;

    @SuppressWarnings("NullAway")
    private Question(UUID id, UUID institutionId, UUID examId, String questionText,
                     QuestionType questionType,
                     @Nullable Integer displayOrder, @Nullable Integer timeLimitSecs,
                     @Nullable BigDecimal marksOverride,
                     QuestionStatus status, List<QuestionOption> options) {
        this.id = id;
        this.institutionId = institutionId;
        this.examId = examId;
        this.questionText = questionText;
        this.questionType = questionType;
        this.displayOrder = displayOrder;
        this.timeLimitSecs = timeLimitSecs;
        this.marksOverride = marksOverride;
        this.status = status;
        this.options = new ArrayList<>(options);
    }

    @SuppressWarnings("NullAway")
    public static Question create(UUID institutionId, UUID examId, String text, QuestionType type,
                                  List<OptionSpec> specs, @Nullable Integer timeLimitSecs, @Nullable BigDecimal marksOverride,
                                  @Nullable Integer displayOrder) {
        Question question = new Question(UUID.randomUUID(),
                Objects.requireNonNull(institutionId, "institutionId"),
                Objects.requireNonNull(examId, "examId"),
                null, null, displayOrder, null, null, QuestionStatus.ACTIVE, List.of());
        question.revise(text, type, specs, timeLimitSecs, marksOverride);
        return question;
    }

    /** Rebuilds the aggregate from persisted state. Intended for infrastructure mappers only. */
    public static Question reconstitute(UUID id, UUID institutionId, UUID examId, String questionText,
                                        QuestionType questionType, @Nullable Integer displayOrder, @Nullable Integer timeLimitSecs,
                                        @Nullable BigDecimal marksOverride, QuestionStatus status,
                                        List<QuestionOption> options) {
        return new Question(id, institutionId, examId, questionText, questionType, displayOrder,
                timeLimitSecs, marksOverride, status, options);
    }

    /** Replaces the content of the question. Invariants are checked before any field changes. */
    public void revise(String text, QuestionType type, List<OptionSpec> specs,
                       @Nullable Integer newTimeLimitSecs, @Nullable BigDecimal newMarksOverride) {
        if (text == null || text.isBlank()) {
            throw new BusinessRuleException("QUESTION_TEXT_REQUIRED");
        }
        Objects.requireNonNull(type, "type");
        validateOptions(type, specs);
        if (newMarksOverride != null && newMarksOverride.signum() <= 0) {
            throw new BusinessRuleException("INVALID_MARKS");
        }

        this.questionText = Jsoup.clean(text.trim(), Safelist.relaxed());
        this.questionType = type;
        this.timeLimitSecs = newTimeLimitSecs;
        this.marksOverride = newMarksOverride;
        this.options.clear();
        for (int i = 0; i < specs.size(); i++) {
            this.options.add(QuestionOption.of(specs.get(i), i));
        }
    }

    public void softDelete() {
        this.status = QuestionStatus.DELETED;
    }

    public boolean isActive() {
        return status == QuestionStatus.ACTIVE;
    }

    /** Points for a candidate's selection: exam default marks unless this question overrides them. */
    public BigDecimal scoreAnswer(List<String> selectedLabels, BigDecimal examMarksPerCorrect) {
        return AnswerScoring.score(questionType, correctLabels(), selectedLabels, effectiveMarks(examMarksPerCorrect));
    }

    public BigDecimal maxScore(BigDecimal examMarksPerCorrect) {
        return AnswerScoring.maxScore(questionType, correctLabels().size(), effectiveMarks(examMarksPerCorrect));
    }

    public Set<String> correctLabels() {
        return options.stream()
                .filter(QuestionOption::isCorrect)
                .map(QuestionOption::getOptionLabel)
                .collect(Collectors.toCollection(HashSet::new));
    }

    public BigDecimal effectiveMarks(BigDecimal examMarksPerCorrect) {
        return marksOverride != null ? marksOverride : examMarksPerCorrect;
    }

    public UUID getId() {
        return id;
    }

    public UUID getInstitutionId() {
        return institutionId;
    }

    public UUID getExamId() {
        return examId;
    }

    public String getQuestionText() {
        return questionText;
    }

    public QuestionType getQuestionType() {
        return questionType;
    }

    public @Nullable Integer getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int order) {
        this.displayOrder = order;
    }

    public @Nullable Integer getTimeLimitSecs() {
        return timeLimitSecs;
    }

    public @Nullable BigDecimal getMarksOverride() {
        return marksOverride;
    }

    public QuestionStatus getStatus() {
        return status;
    }

    public List<QuestionOption> getOptions() {
        return List.copyOf(options);
    }

    private static void validateOptions(QuestionType type, List<OptionSpec> specs) {
        if (specs == null || specs.size() < MIN_OPTIONS || specs.size() > MAX_OPTIONS) {
            throw new BusinessRuleException("OPTION_COUNT_INVALID");
        }
        Set<String> labels = new HashSet<>();
        for (OptionSpec spec : specs) {
            if (!labels.add(spec.label())) {
                throw new BusinessRuleException("DUPLICATE_OPTION_LABEL");
            }
        }
        long correct = specs.stream().filter(OptionSpec::correct).count();
        switch (type) {
            case MCQ_SINGLE -> {
                if (correct != 1) {
                    throw new BusinessRuleException("MCQ_SINGLE_NEEDS_ONE_CORRECT");
                }
            }
            case TRUE_FALSE -> {
                if (specs.size() != 2 || correct != 1) {
                    throw new BusinessRuleException("TRUE_FALSE_INVALID");
                }
            }
            case MCQ_MULTI -> {
                if (correct < 2) {
                    throw new BusinessRuleException("MCQ_MULTI_NEEDS_TWO_CORRECT");
                }
            }
        }
    }
}
