package com.chalknboard.proctoring.infra;

import com.chalknboard.proctoring.domain.ActivityEvent;
import com.chalknboard.proctoring.domain.ActivityLogRepository;
import java.util.Objects;

/** Append-only adapter over Spring Data JPA. There is deliberately no update or delete path. */
class ActivityLogJpaAdapter implements ActivityLogRepository {

    private final ActivityLogJpaRepository repository;

    ActivityLogJpaAdapter(ActivityLogJpaRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    @Override
    public void append(ActivityEvent event) {
        repository.save(ActivityLogMapper.toEntity(event));
    }
}
