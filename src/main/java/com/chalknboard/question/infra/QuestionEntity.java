package com.chalknboard.question.infra;

import com.chalknboard.question.domain.QuestionStatus;
import com.chalknboard.shared.domain.QuestionType;
import jakarta.persistence.CascadeType;
import org.jspecify.annotations.Nullable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Persistence shape of {@link com.chalknboard.question.domain.Question}. Kept out of the domain. */
@Entity
@Table(name = "questions")
class QuestionEntity {

    @Id
    private UUID id;

    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "exam_id", nullable = false)
    private UUID examId;

    @Column(name = "question_text", columnDefinition = "TEXT", nullable = false)
    private String questionText;

    @Enumerated(EnumType.STRING)
    @Column(name = "question_type", nullable = false)
    private QuestionType questionType;

    @Column(name = "display_order")
    @Nullable
    private Integer displayOrder;

    @Column(name = "time_limit_secs")
    @Nullable
    private Integer timeLimitSecs;

    @Column(name = "marks_override")
    @Nullable
    private BigDecimal marksOverride;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private QuestionStatus status;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "question_id", nullable = false)
    @OrderBy("displayOrder ASC")
    private List<QuestionOptionEntity> options = new ArrayList<>();

    @SuppressWarnings("NullAway")
    protected QuestionEntity() {
    }

    QuestionEntity(UUID id, UUID institutionId, UUID examId, String questionText, QuestionType questionType,
                   @Nullable Integer displayOrder, @Nullable Integer timeLimitSecs, @Nullable BigDecimal marksOverride, QuestionStatus status) {
        this.id = id;
        this.institutionId = institutionId;
        this.examId = examId;
        this.questionText = questionText;
        this.questionType = questionType;
        this.displayOrder = displayOrder;
        this.timeLimitSecs = timeLimitSecs;
        this.marksOverride = marksOverride;
        this.status = status;
    }

    void addOption(QuestionOptionEntity option) {
        options.add(option);
    }

    UUID getId() {
        return id;
    }

    UUID getInstitutionId() {
        return institutionId;
    }

    UUID getExamId() {
        return examId;
    }

    String getQuestionText() {
        return questionText;
    }

    QuestionType getQuestionType() {
        return questionType;
    }

    @Nullable Integer getDisplayOrder() {
        return displayOrder;
    }

    @Nullable Integer getTimeLimitSecs() {
        return timeLimitSecs;
    }

    @Nullable BigDecimal getMarksOverride() {
        return marksOverride;
    }

    QuestionStatus getStatus() {
        return status;
    }

    List<QuestionOptionEntity> getOptions() {
        return options;
    }
}
