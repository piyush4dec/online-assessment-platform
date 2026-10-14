-- Timer mode controls whether candidates are timed per-question (QUESTION, default/current behaviour)
-- or have a single exam-level countdown with free back-and-forth navigation (EXAM).
ALTER TABLE exams ADD COLUMN timer_mode VARCHAR(20) NOT NULL DEFAULT 'QUESTION';
