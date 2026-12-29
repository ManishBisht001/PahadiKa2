-- Additive content models for the simplified admin desk. V1 through V6 stay immutable.

ALTER TABLE stories DROP CONSTRAINT ck_stories_type;
ALTER TABLE stories ADD CONSTRAINT ck_stories_type CHECK (story_type IN (
    'DOCUMENTED_TRADITION', 'COMMUNITY_SUBMITTED', 'ADAPTED', 'FICTIONAL', 'ADMIN_CREATED'
));

INSERT INTO story_categories(slug, name, description, display_order)
VALUES ('regional-stories', 'Regional Stories', '', 4)
ON CONFLICT (slug) DO NOTHING;

INSERT INTO language_categories(language_id, slug, name, display_order, publication_state)
SELECT l.id, c.slug, c.name, 8 + c.display_order, 'PUBLISHED'
FROM languages l
CROSS JOIN (VALUES
    ('easy', 'Easy', 0), ('daily-use', 'Daily Use', 1), ('common-words', 'Common Words', 2)
) AS c(slug, name, display_order)
ON CONFLICT (language_id, slug) DO NOTHING;

CREATE TABLE admin_gallery_media (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    media_asset_id UUID NOT NULL UNIQUE REFERENCES media_assets(id) ON DELETE RESTRICT,
    category_id UUID NOT NULL REFERENCES community_categories(id) ON DELETE RESTRICT,
    caption VARCHAR(500) NOT NULL DEFAULT '',
    publication_state VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_admin_gallery_publication CHECK (publication_state IN ('DRAFT', 'PUBLISHED'))
);
CREATE INDEX ix_admin_gallery_public ON admin_gallery_media(category_id, created_at DESC)
    WHERE active = TRUE AND publication_state = 'PUBLISHED';

CREATE TABLE festivals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug VARCHAR(160) NOT NULL UNIQUE,
    name VARCHAR(180) NOT NULL,
    region VARCHAR(180) NOT NULL DEFAULT '',
    district_id UUID REFERENCES districts(id) ON DELETE SET NULL,
    festival_date DATE,
    date_notes VARCHAR(1000) NOT NULL DEFAULT '',
    description TEXT NOT NULL,
    cover_media_id UUID REFERENCES media_assets(id) ON DELETE SET NULL,
    publication_state VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_festivals_name CHECK (length(btrim(name)) BETWEEN 1 AND 180),
    CONSTRAINT ck_festivals_publication CHECK (publication_state IN ('DRAFT', 'PUBLISHED'))
);
CREATE INDEX ix_festivals_public ON festivals(festival_date, name)
    WHERE active = TRUE AND publication_state = 'PUBLISHED';

CREATE TABLE news_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug VARCHAR(160) NOT NULL UNIQUE,
    title VARCHAR(220) NOT NULL,
    summary VARCHAR(800) NOT NULL DEFAULT '',
    content TEXT NOT NULL,
    source_url VARCHAR(800),
    cover_media_id UUID REFERENCES media_assets(id) ON DELETE SET NULL,
    publication_state VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_news_title CHECK (length(btrim(title)) BETWEEN 1 AND 220),
    CONSTRAINT ck_news_publication CHECK (publication_state IN ('DRAFT', 'PUBLISHED'))
);
CREATE INDEX ix_news_public ON news_items(created_at DESC, id DESC)
    WHERE active = TRUE AND publication_state = 'PUBLISHED';

CREATE TABLE quiz_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug VARCHAR(80) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);
INSERT INTO quiz_categories(slug, name) VALUES
    ('culture', 'Culture'), ('places', 'Places'), ('language', 'Language'),
    ('history', 'History'), ('festivals', 'Festivals')
ON CONFLICT (slug) DO NOTHING;

CREATE TABLE quiz_questions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id UUID NOT NULL REFERENCES quiz_categories(id) ON DELETE RESTRICT,
    difficulty VARCHAR(24) NOT NULL DEFAULT 'EASY',
    question TEXT NOT NULL,
    explanation TEXT NOT NULL DEFAULT '',
    publication_state VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_quiz_question_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT ck_quiz_question_publication CHECK (publication_state IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT ck_quiz_question_text CHECK (length(btrim(question)) BETWEEN 1 AND 4000)
);
CREATE INDEX ix_quiz_questions_public ON quiz_questions(category_id, difficulty, created_at DESC)
    WHERE active = TRUE AND publication_state = 'PUBLISHED';

CREATE TABLE quiz_options (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id UUID NOT NULL REFERENCES quiz_questions(id) ON DELETE CASCADE,
    label VARCHAR(1000) NOT NULL,
    display_order INTEGER NOT NULL DEFAULT 0,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT ck_quiz_option_label CHECK (length(btrim(label)) BETWEEN 1 AND 1000),
    CONSTRAINT ck_quiz_option_order CHECK (display_order >= 0)
);
CREATE INDEX ix_quiz_options_question ON quiz_options(question_id, display_order, id);
CREATE UNIQUE INDEX uq_quiz_one_correct_option ON quiz_options(question_id) WHERE is_correct = TRUE;

CREATE TABLE quiz_attempts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    score INTEGER NOT NULL,
    question_count INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_quiz_attempt_score CHECK (score >= 0 AND question_count >= score)
);
CREATE TABLE quiz_attempt_questions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    attempt_id UUID NOT NULL REFERENCES quiz_attempts(id) ON DELETE CASCADE,
    source_question_id UUID,
    display_order INTEGER NOT NULL,
    question_text TEXT NOT NULL,
    explanation TEXT NOT NULL DEFAULT '',
    correct_option_label VARCHAR(1000) NOT NULL,
    selected_option_label VARCHAR(1000),
    is_correct BOOLEAN NOT NULL,
    CONSTRAINT ck_quiz_attempt_question_order CHECK (display_order >= 0)
);
CREATE TABLE quiz_attempt_options (
    attempt_question_id UUID NOT NULL REFERENCES quiz_attempt_questions(id) ON DELETE CASCADE,
    display_order INTEGER NOT NULL,
    label VARCHAR(1000) NOT NULL,
    was_correct BOOLEAN NOT NULL,
    was_selected BOOLEAN NOT NULL,
    PRIMARY KEY (attempt_question_id, display_order)
);

