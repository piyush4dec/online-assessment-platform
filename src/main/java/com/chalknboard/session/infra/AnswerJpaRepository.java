package com.chalknboard.session.infra;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AnswerJpaRepository extends JpaRepository<AnswerEntity, UUID> {

    List<AnswerEntity> findBySessionId(UUID sessionId);

    @Query("select a.questionId from AnswerEntity a where a.sessionId = :sessionId")
    List<UUID> findQuestionIdsBySessionId(@Param("sessionId") UUID sessionId);
}
