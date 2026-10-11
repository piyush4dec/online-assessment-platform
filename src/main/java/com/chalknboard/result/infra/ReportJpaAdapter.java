package com.chalknboard.result.infra;

import com.chalknboard.result.domain.ReportJob;
import com.chalknboard.result.domain.ReportRepository;
import java.util.Optional;
import java.util.UUID;

/** JPA implementation of the report-job repository port. */
class ReportJpaAdapter implements ReportRepository {

    private final ReportJobJpaRepository jobs;

    ReportJpaAdapter(ReportJobJpaRepository jobs) {
        this.jobs = jobs;
    }

    @Override
    public ReportJob save(ReportJob job) {
        return ReportJobMapper.toDomain(jobs.save(ReportJobMapper.toEntity(job)));
    }

    @Override
    public Optional<ReportJob> findById(UUID jobId) {
        return jobs.findById(jobId).map(ReportJobMapper::toDomain);
    }
}
