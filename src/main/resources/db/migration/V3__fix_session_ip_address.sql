-- The session ip_address was declared INET, but the domain/JPA layer treats it as a plain string
-- (request.getRemoteAddr()). Postgres rejects binding a varchar to an inet column without a cast,
-- so candidate session creation failed. Store it as text instead.
ALTER TABLE exam_sessions
    ALTER COLUMN ip_address TYPE VARCHAR(45) USING ip_address::text;
