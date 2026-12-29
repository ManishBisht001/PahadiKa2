-- Phase 4: editorial culture, language learning, and traditional stories.
-- Starter rows contain taxonomy only. No cultural claims or language translations are seeded.

ALTER TABLE media_assets DROP CONSTRAINT ck_media_content_type;
ALTER TABLE media_assets ADD CONSTRAINT ck_media_content_type
    CHECK (content_type IN ('image/jpeg', 'image/png', 'audio/mpeg', 'audio/mp4', 'audio/ogg', 'audio/wav', 'audio/webm'));
ALTER TABLE media_assets DROP CONSTRAINT ck_media_kind;
ALTER TABLE media_assets ADD CONSTRAINT ck_media_kind
    CHECK (media_kind IN ('PROFILE_IMAGE', 'CONTENT_PHOTO', 'HERO_DEMO', 'LESSON_AUDIO'));
ALTER TABLE media_assets ALTER COLUMN width DROP NOT NULL;
ALTER TABLE media_assets ALTER COLUMN height DROP NOT NULL;
ALTER TABLE media_assets ADD CONSTRAINT ck_media_dimensions_by_type
    CHECK ((content_type LIKE 'image/%' AND width > 0 AND height > 0)
        OR (content_type LIKE 'audio/%' AND width IS NULL AND height IS NULL));

CREATE TABLE culture_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug VARCHAR(100) NOT NULL,
    name VARCHAR(140) NOT NULL,
    description VARCHAR(800) NOT NULL DEFAULT '',
    display_order INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_culture_categories_slug UNIQUE (slug),
    CONSTRAINT ck_culture_categories_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_culture_categories_order CHECK (display_order >= 0)
);

CREATE TABLE culture_topics (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id UUID NOT NULL REFERENCES culture_categories(id) ON DELETE RESTRICT,
    slug VARCHAR(120) NOT NULL,
    title VARCHAR(180) NOT NULL,
    introduction VARCHAR(1200) NOT NULL DEFAULT '',
    body TEXT NOT NULL DEFAULT '',
    cover_media_id UUID REFERENCES media_assets(id) ON DELETE SET NULL,
    cover_alt_text VARCHAR(300),
    source_name VARCHAR(180),
    source_url VARCHAR(800),
    content_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    publication_state VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    featured BOOLEAN NOT NULL DEFAULT FALSE,
    display_order INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_culture_topics_slug UNIQUE (slug),
    CONSTRAINT ck_culture_topics_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_culture_topics_status CHECK (content_status IN ('UNVERIFIED', 'NEEDS_REVIEW', 'VERIFIED', 'COMMUNITY_REVIEWED')),
    CONSTRAINT ck_culture_topics_publication CHECK (publication_state IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT ck_culture_topics_order CHECK (display_order >= 0)
);
CREATE INDEX ix_culture_topics_public ON culture_topics(publication_state, active, category_id, display_order, title);
CREATE INDEX ix_culture_topics_featured ON culture_topics(featured, publication_state, active, display_order);

CREATE TABLE culture_topic_relationships (
    topic_id UUID NOT NULL REFERENCES culture_topics(id) ON DELETE CASCADE,
    related_topic_id UUID NOT NULL REFERENCES culture_topics(id) ON DELETE CASCADE,
    display_order INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY(topic_id, related_topic_id),
    CONSTRAINT ck_culture_topic_relationship_self CHECK (topic_id <> related_topic_id)
);

CREATE TABLE culture_comparisons (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id UUID REFERENCES culture_categories(id) ON DELETE SET NULL,
    slug VARCHAR(120) NOT NULL,
    title VARCHAR(180) NOT NULL,
    historical_label VARCHAR(100) NOT NULL DEFAULT 'Then',
    present_label VARCHAR(100) NOT NULL DEFAULT 'Now',
    historical_description TEXT NOT NULL,
    present_description TEXT NOT NULL,
    historical_media_id UUID REFERENCES media_assets(id) ON DELETE SET NULL,
    present_media_id UUID REFERENCES media_assets(id) ON DELETE SET NULL,
    evidence_note TEXT NOT NULL DEFAULT '',
    editorial_note TEXT NOT NULL DEFAULT '',
    source_name VARCHAR(180),
    source_url VARCHAR(800),
    content_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    publication_state VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    featured BOOLEAN NOT NULL DEFAULT FALSE,
    display_order INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_culture_comparisons_slug UNIQUE (slug),
    CONSTRAINT ck_culture_comparisons_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_culture_comparisons_status CHECK (content_status IN ('UNVERIFIED', 'NEEDS_REVIEW', 'VERIFIED', 'COMMUNITY_REVIEWED')),
    CONSTRAINT ck_culture_comparisons_publication CHECK (publication_state IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT ck_culture_comparisons_order CHECK (display_order >= 0)
);
CREATE INDEX ix_culture_comparisons_public ON culture_comparisons(publication_state, active, featured, display_order);

CREATE TABLE languages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug VARCHAR(100) NOT NULL,
    name VARCHAR(140) NOT NULL,
    context TEXT NOT NULL DEFAULT '',
    writing_system_note VARCHAR(1000) NOT NULL DEFAULT '',
    source_name VARCHAR(180),
    source_url VARCHAR(800),
    content_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    publication_state VARCHAR(24) NOT NULL DEFAULT 'PUBLISHED',
    display_order INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_languages_slug UNIQUE (slug),
    CONSTRAINT ck_languages_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_languages_status CHECK (content_status IN ('UNVERIFIED', 'NEEDS_REVIEW', 'VERIFIED', 'COMMUNITY_REVIEWED')),
    CONSTRAINT ck_languages_publication CHECK (publication_state IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT ck_languages_order CHECK (display_order >= 0)
);
CREATE INDEX ix_languages_public ON languages(publication_state, active, display_order, name);

CREATE TABLE language_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    language_id UUID NOT NULL REFERENCES languages(id) ON DELETE RESTRICT,
    slug VARCHAR(100) NOT NULL,
    name VARCHAR(140) NOT NULL,
    description VARCHAR(800) NOT NULL DEFAULT '',
    display_order INTEGER NOT NULL DEFAULT 0,
    publication_state VARCHAR(24) NOT NULL DEFAULT 'PUBLISHED',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_language_categories_slug UNIQUE(language_id, slug),
    CONSTRAINT ck_language_categories_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_language_categories_publication CHECK (publication_state IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT ck_language_categories_order CHECK (display_order >= 0)
);
CREATE INDEX ix_language_categories_public ON language_categories(language_id, publication_state, active, display_order);

CREATE TABLE language_lessons (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    language_id UUID NOT NULL REFERENCES languages(id) ON DELETE RESTRICT,
    category_id UUID NOT NULL REFERENCES language_categories(id) ON DELETE RESTRICT,
    slug VARCHAR(120) NOT NULL,
    title VARCHAR(180) NOT NULL,
    difficulty VARCHAR(24) NOT NULL DEFAULT 'BEGINNER',
    description VARCHAR(2000) NOT NULL DEFAULT '',
    native_script TEXT,
    roman_transliteration TEXT,
    hindi_translation TEXT,
    english_translation TEXT,
    audio_media_id UUID REFERENCES media_assets(id) ON DELETE SET NULL,
    cover_media_id UUID REFERENCES media_assets(id) ON DELETE SET NULL,
    content_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    source_name VARCHAR(180),
    source_url VARCHAR(800),
    publication_state VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    featured BOOLEAN NOT NULL DEFAULT FALSE,
    sequence_order INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_language_lessons_slug UNIQUE(language_id, slug),
    CONSTRAINT ck_language_lessons_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_language_lessons_difficulty CHECK (difficulty IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    CONSTRAINT ck_language_lessons_status CHECK (content_status IN ('UNVERIFIED', 'NEEDS_REVIEW', 'VERIFIED', 'COMMUNITY_REVIEWED')),
    CONSTRAINT ck_language_lessons_publication CHECK (publication_state IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT ck_language_lessons_order CHECK (sequence_order >= 0)
);
CREATE INDEX ix_language_lessons_public ON language_lessons(language_id, category_id, publication_state, active, sequence_order);
CREATE INDEX ix_language_lessons_featured ON language_lessons(featured, publication_state, active, sequence_order);

CREATE TABLE language_lesson_examples (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    lesson_id UUID NOT NULL REFERENCES language_lessons(id) ON DELETE CASCADE,
    display_order INTEGER NOT NULL DEFAULT 0,
    native_script TEXT,
    roman_transliteration TEXT,
    hindi_translation TEXT,
    english_translation TEXT,
    CONSTRAINT ck_language_lesson_examples_order CHECK (display_order >= 0)
);
CREATE INDEX ix_language_lesson_examples_lesson ON language_lesson_examples(lesson_id, display_order);

CREATE TABLE story_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug VARCHAR(100) NOT NULL,
    name VARCHAR(140) NOT NULL,
    description VARCHAR(800) NOT NULL DEFAULT '',
    display_order INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_story_categories_slug UNIQUE(slug),
    CONSTRAINT ck_story_categories_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_story_categories_order CHECK (display_order >= 0)
);

CREATE TABLE stories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug VARCHAR(140) NOT NULL,
    title VARCHAR(220) NOT NULL,
    introduction VARCHAR(1600) NOT NULL DEFAULT '',
    content TEXT NOT NULL,
    original_language_id UUID REFERENCES languages(id) ON DELETE SET NULL,
    original_language_label VARCHAR(140),
    original_language_content TEXT,
    hindi_translation TEXT,
    english_translation TEXT,
    story_type VARCHAR(32) NOT NULL,
    attribution VARCHAR(1000) NOT NULL DEFAULT '',
    source_name VARCHAR(180),
    source_url VARCHAR(800),
    cover_media_id UUID REFERENCES media_assets(id) ON DELETE SET NULL,
    cover_alt_text VARCHAR(300),
    content_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    publication_state VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    featured BOOLEAN NOT NULL DEFAULT FALSE,
    display_order INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_stories_slug UNIQUE(slug),
    CONSTRAINT ck_stories_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_stories_type CHECK (story_type IN ('DOCUMENTED_TRADITION', 'COMMUNITY_SUBMITTED', 'ADAPTED', 'FICTIONAL')),
    CONSTRAINT ck_stories_status CHECK (content_status IN ('UNVERIFIED', 'NEEDS_REVIEW', 'VERIFIED', 'COMMUNITY_REVIEWED')),
    CONSTRAINT ck_stories_publication CHECK (publication_state IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT ck_stories_order CHECK (display_order >= 0)
);
CREATE INDEX ix_stories_public ON stories(publication_state, active, featured, display_order, title);
CREATE INDEX ix_stories_language ON stories(original_language_id, publication_state, active);

CREATE TABLE story_category_relationships (
    story_id UUID NOT NULL REFERENCES stories(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES story_categories(id) ON DELETE RESTRICT,
    PRIMARY KEY(story_id, category_id)
);
CREATE INDEX ix_story_category_relationships_category ON story_category_relationships(category_id, story_id);

CREATE TABLE story_relationships (
    story_id UUID NOT NULL REFERENCES stories(id) ON DELETE CASCADE,
    related_story_id UUID NOT NULL REFERENCES stories(id) ON DELETE CASCADE,
    display_order INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY(story_id, related_story_id),
    CONSTRAINT ck_story_relationship_self CHECK (story_id <> related_story_id)
);

INSERT INTO permissions(code, description)
VALUES ('culture.manage', 'Create and manage culture, language learning, comparisons, and stories.')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions(role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
WHERE r.code IN ('ADMIN', 'SUPER_ADMIN') AND p.code = 'culture.manage'
ON CONFLICT DO NOTHING;

INSERT INTO culture_categories(slug, name, description, display_order) VALUES
    ('food-cuisine', 'Traditional Food & Cuisine', '', 0),
    ('clothing-jewellery', 'Traditional Clothing & Jewellery', '', 1),
    ('folk-music-dance', 'Folk Music & Dance', '', 2),
    ('festivals-celebrations', 'Festivals & Celebrations', '', 3),
    ('architecture', 'Traditional Architecture', '', 4),
    ('customs-rituals', 'Customs & Rituals', '', 5),
    ('art-handicrafts', 'Art & Handicrafts', '', 6),
    ('occupations-lifestyle', 'Traditional Occupations & Lifestyle', '', 7),
    ('folk-traditions', 'Folk Traditions & Heritage', '', 8)
ON CONFLICT (slug) DO NOTHING;

INSERT INTO languages(slug, name, context, writing_system_note, display_order) VALUES
    ('garhwali', 'Garhwali', '', '', 0),
    ('kumaoni', 'Kumaoni', '', '', 1),
    ('jaunsari', 'Jaunsari', '', '', 2)
ON CONFLICT (slug) DO NOTHING;

INSERT INTO language_categories(language_id, slug, name, display_order)
SELECT l.id, categories.slug, categories.name, categories.display_order
FROM languages l
CROSS JOIN (VALUES
    ('greetings-introductions', 'Greetings & Introductions', 0),
    ('everyday-conversations', 'Everyday Conversations', 1),
    ('family-relationships', 'Family & Relationships', 2),
    ('numbers-counting', 'Numbers & Counting', 3),
    ('food-kitchen', 'Food & Kitchen', 4),
    ('travel-directions', 'Travel & Directions', 5),
    ('common-expressions', 'Common Expressions', 6),
    ('proverbs-sayings', 'Proverbs & Traditional Sayings', 7)
) AS categories(slug, name, display_order)
WHERE l.slug IN ('garhwali', 'kumaoni', 'jaunsari')
ON CONFLICT (language_id, slug) DO NOTHING;

INSERT INTO story_categories(slug, name, display_order) VALUES
    ('folk-tales', 'Folk Tales', 0),
    ('regional-legends', 'Regional Legends', 1),
    ('oral-traditions', 'Oral Traditions', 2),
    ('cultural-narratives', 'Cultural Narratives', 3)
ON CONFLICT (slug) DO NOTHING;
