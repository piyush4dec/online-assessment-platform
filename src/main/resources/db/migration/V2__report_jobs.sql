-- Async report exports requested from the admin Results & Reports UI.
CREATE TABLE report_jobs (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    exam_id       UUID NOT NULL REFERENCES exams(id),
    report_type   VARCHAR(40) NOT NULL,
    status        VARCHAR(20) NOT NULL,
    url           TEXT,
    error_message TEXT,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at  TIMESTAMPTZ
);

CREATE INDEX idx_report_jobs_exam_id ON report_jobs (exam_id);
