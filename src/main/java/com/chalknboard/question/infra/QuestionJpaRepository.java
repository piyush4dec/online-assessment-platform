package com.chalknboard.question.infra;

import com.chalknboard.question.domain.QuestionStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface QuestionJpaRepository extends JpaRepository<QuestionEntity, UUID> {

    List<QuestionEntity> findByExamIdAndStatusOrderByDisplayOrderAsc(UUID examId, QuestionStatus status);
}
