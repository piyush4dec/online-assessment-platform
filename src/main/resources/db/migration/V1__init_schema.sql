-- ChalkNBoard MVP1 schema — derived from HLD §6.2 (Key Table Definitions)

-- TENANT
CREATE TABLE institutions (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name          TEXT NOT NULL,
    subdomain     TEXT NOT NULL UNIQUE,
    contact_name  TEXT,
    contact_email TEXT,
    status        TEXT NOT NULL DEFAULT 'ACTIVE',
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- USERS (admins only)
CREATE TABLE users (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id UUID NOT NULL REFERENCES institutions(id),
    email          TEXT NOT NULL,
    password_hash  TEXT NOT NULL,
    role           TEXT NOT NULL,
    status         TEXT NOT NULL DEFAULT 'ACTIVE',
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (institution_id, email)
);
CREATE INDEX idx_users_institution ON users(institution_id);

-- EXAMS
CREATE TABLE exams (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id          UUID NOT NULL REFERENCES institutions(id),
    name                    TEXT NOT NULL,
    exam_type               TEXT NOT NULL,
    instructions            TEXT,
    status                  TEXT NOT NULL DEFAULT 'DRAFT',
    window_start_at         TIMESTAMPTZ,
    window_end_at           TIMESTAMPTZ,
    umbrella_duration_secs  INT NOT NULL,
    default_question_secs   INT NOT NULL,
    marks_per_correct       NUMERIC(5,2) NOT NULL DEFAULT 1,
    show_score_to_candidate BOOLEAN NOT NULL DEFAULT TRUE,
    show_correct_answers    BOOLEAN NOT NULL DEFAULT FALSE,
    randomize_questions     BOOLEAN NOT NULL DEFAULT FALSE,
    randomize_options       BOOLEAN NOT NULL DEFAULT FALSE,
    allow_recovery          BOOLEAN NOT NULL DEFAULT TRUE,
    max_recovery_attempts   INT NOT NULL DEFAULT 3,
    grace_window_secs       INT NOT NULL DEFAULT 900,
    disconnect_timeout_secs INT NOT NULL DEFAULT 60,
    send_reminder           BOOLEAN NOT NULL DEFAULT TRUE,
    created_by              UUID REFERENCES users(id),
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_exams_institution ON exams(institution_id);
CREATE INDEX idx_exams_status ON exams(institution_id, status);

-- QUESTIONS
CREATE TABLE questions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id  UUID NOT NULL REFERENCES institutions(id),
    exam_id         UUID NOT NULL REFERENCES exams(id),
    question_text   TEXT NOT NULL,
    question_type   TEXT NOT NULL,
    display_order   INT,
    time_limit_secs INT,
    marks_override  NUMERIC(5,2),
    difficulty      TEXT,
    tags            TEXT[],
    explanation     TEXT,
    status          TEXT NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_questions_exam ON questions(exam_id);

CREATE TABLE question_options (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id   UUID NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
    option_label  TEXT NOT NULL,
    option_text   TEXT NOT NULL,
    is_correct    BOOLEAN NOT NULL DEFAULT FALSE,
    display_order INT
);
CREATE INDEX idx_options_question ON question_options(question_id);

-- CANDIDATES
CREATE TABLE exam_candidates (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id  UUID NOT NULL REFERENCES institutions(id),
    exam_id         UUID NOT NULL REFERENCES exams(id),
    first_name      TEXT NOT NULL,
    last_name       TEXT NOT NULL,
    email           TEXT NOT NULL,
    roll_number     TEXT,
    section         TEXT,
    status          TEXT NOT NULL DEFAULT 'REGISTERED',
    invite_token    TEXT UNIQUE,
    invite_sent_at  TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (exam_id, email)
);
CREATE INDEX idx_candidates_exam ON exam_candidates(exam_id);
CREATE INDEX idx_candidates_token ON exam_candidates(invite_token);

-- EXAM SESSIONS
CREATE TABLE exam_sessions (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id         UUID NOT NULL REFERENCES institutions(id),
    exam_id                UUID NOT NULL REFERENCES exams(id),
    candidate_id           UUID NOT NULL REFERENCES exam_candidates(id),
    status                 TEXT NOT NULL DEFAULT 'NOT_STARTED',
    question_seed          BIGINT,
    current_question_idx   INT NOT NULL DEFAULT 0,
    umbrella_remaining_ms  BIGINT,
    started_at_ms          BIGINT,
    started_at             TIMESTAMPTZ,
    completed_at           TIMESTAMPTZ,
    disconnected_at        TIMESTAMPTZ,
    recovery_attempts_used INT NOT NULL DEFAULT 0,
    submit_reason          TEXT,
    ip_address             INET,
    user_agent             TEXT,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (exam_id, candidate_id)
);
CREATE INDEX idx_sessions_exam ON exam_sessions(exam_id, status);

-- ANSWERS (immutable — INSERT only)
CREATE TABLE candidate_answers (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id       UUID NOT NULL REFERENCES exam_sessions(id),
    question_id      UUID NOT NULL REFERENCES questions(id),
    selected_options TEXT[],
    is_unanswered    BOOLEAN NOT NULL DEFAULT FALSE,
    submitted_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    time_taken_ms    INT,
    UNIQUE (session_id, question_id)
);
CREATE INDEX idx_answers_session ON candidate_answers(session_id);

-- ACTIVITY LOG (append-only)
CREATE TABLE exam_activity_log (
    id              BIGSERIAL PRIMARY KEY,
    institution_id  UUID NOT NULL,
    exam_id         UUID NOT NULL,
    session_id      UUID,
    actor_id        UUID,
    actor_type      TEXT NOT NULL,
    event_type      TEXT NOT NULL,
    event_data      JSONB,
    occurred_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_activity_exam ON exam_activity_log(exam_id, occurred_at);
CREATE INDEX idx_activity_session ON exam_activity_log(session_id);

-- RECOVERY REQUESTS
CREATE TABLE recovery_requests (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id     UUID NOT NULL REFERENCES exam_sessions(id),
    requested_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    approved_at    TIMESTAMPTZ,
    approved_by    UUID REFERENCES users(id),
    recovery_token TEXT UNIQUE,
    token_used_at  TIMESTAMPTZ,
    attempt_number INT NOT NULL
);

-- RESULTS
CREATE TABLE candidate_results (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id     UUID NOT NULL,
    exam_id            UUID NOT NULL,
    session_id         UUID NOT NULL REFERENCES exam_sessions(id),
    candidate_id       UUID NOT NULL,
    total_score        NUMERIC(8,2) NOT NULL,
    max_possible_score NUMERIC(8,2) NOT NULL,
    percentage         NUMERIC(5,2) NOT NULL,
    correct_count      INT NOT NULL,
    incorrect_count    INT NOT NULL,
    unanswered_count   INT NOT NULL,
    time_taken_secs    INT,
    rank               INT,
    percentile         NUMERIC(5,2),
    computed_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (session_id)
);
CREATE INDEX idx_results_exam ON candidate_results(exam_id);

CREATE TABLE exam_summary (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    exam_id           UUID NOT NULL UNIQUE REFERENCES exams(id),
    total_registered  INT,
    total_started     INT,
    total_completed   INT,
    total_not_started INT,
    avg_score         NUMERIC(8,2),
    highest_score     NUMERIC(8,2),
    lowest_score      NUMERIC(8,2),
    computed_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- PASSWORD RESET TOKENS
CREATE TABLE password_reset_tokens (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES users(id),
    token_hash  TEXT NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ NOT NULL,
    used_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
