-- Additive support for pinned news, server-selected quiz sessions, and useful votes.

ALTER TABLE news_items
    ADD COLUMN pin_rank SMALLINT;
ALTER TABLE news_items
    ADD CONSTRAINT ck_news_pin_rank CHECK (pin_rank IS NULL OR pin_rank BETWEEN 1 AND 3);
ALTER TABLE news_items
    ADD CONSTRAINT ck_news_pinned_is_published
    CHECK (pin_rank IS NULL OR (active = TRUE AND publication_state = 'PUBLISHED'));
CREATE UNIQUE INDEX uq_news_items_pin_rank
    ON news_items (pin_rank)
    WHERE pin_rank IS NOT NULL;

CREATE TABLE news_pin_guard (
    id SMALLINT PRIMARY KEY,
    CONSTRAINT ck_news_pin_guard_singleton CHECK (id = 1)
);
INSERT INTO news_pin_guard(id) VALUES (1);

CREATE TABLE quiz_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    category_id UUID REFERENCES quiz_categories(id) ON DELETE SET NULL,
    difficulty VARCHAR(24) NOT NULL,
    question_count SMALLINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    submitted_at TIMESTAMPTZ,
    CONSTRAINT ck_quiz_session_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD', 'MIX')),
    CONSTRAINT ck_quiz_session_count CHECK (question_count BETWEEN 1 AND 10),
    CONSTRAINT ck_quiz_session_expiry CHECK (expires_at > created_at)
);
CREATE INDEX ix_quiz_sessions_user_created ON quiz_sessions (user_id, created_at DESC);

CREATE TABLE quiz_session_questions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL REFERENCES quiz_sessions(id) ON DELETE CASCADE,
    source_question_id UUID NOT NULL,
    display_order SMALLINT NOT NULL,
    category_name VARCHAR(120) NOT NULL,
    difficulty VARCHAR(24) NOT NULL,
    question_text TEXT NOT NULL,
    explanation TEXT NOT NULL DEFAULT '',
    correct_option_label VARCHAR(1000) NOT NULL,
    CONSTRAINT uq_quiz_session_question_order UNIQUE (session_id, display_order),
    CONSTRAINT uq_quiz_session_source_question UNIQUE (session_id, source_question_id),
    CONSTRAINT ck_quiz_session_question_order CHECK (display_order BETWEEN 0 AND 9)
);

CREATE TABLE quiz_session_options (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_question_id UUID NOT NULL REFERENCES quiz_session_questions(id) ON DELETE CASCADE,
    source_option_id UUID NOT NULL,
    label VARCHAR(1000) NOT NULL,
    display_order SMALLINT NOT NULL,
    is_correct BOOLEAN NOT NULL,
    CONSTRAINT uq_quiz_session_option_order UNIQUE (session_question_id, display_order),
    CONSTRAINT uq_quiz_session_source_option UNIQUE (session_question_id, source_option_id),
    CONSTRAINT ck_quiz_session_option_order CHECK (display_order BETWEEN 0 AND 7)
);
CREATE UNIQUE INDEX uq_quiz_session_one_correct_option
    ON quiz_session_options (session_question_id)
    WHERE is_correct = TRUE;

ALTER TABLE quiz_attempts
    ADD COLUMN session_id UUID REFERENCES quiz_sessions(id) ON DELETE SET NULL;
CREATE UNIQUE INDEX uq_quiz_attempt_session
    ON quiz_attempts (session_id)
    WHERE session_id IS NOT NULL;

CREATE TABLE community_experience_useful_votes (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    submission_id UUID NOT NULL REFERENCES community_submissions(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, submission_id)
);
CREATE INDEX ix_community_experience_useful_count
    ON community_experience_useful_votes (submission_id, created_at DESC);
