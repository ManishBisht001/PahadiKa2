-- Product corrections: hidden places, managed gallery categories, engagement, and story media.

ALTER TABLE tourist_places
    ADD COLUMN is_hidden_place BOOLEAN NOT NULL DEFAULT FALSE;
CREATE INDEX ix_tourist_places_hidden_public
    ON tourist_places (is_hidden_place, publication_state, active, name);

ALTER TABLE media_assets DROP CONSTRAINT ck_media_kind;
ALTER TABLE media_assets ADD CONSTRAINT ck_media_kind
    CHECK (media_kind IN (
        'PROFILE_IMAGE', 'CONTENT_PHOTO', 'HERO_DEMO', 'LESSON_AUDIO',
        'COMMUNITY_PHOTO', 'COMMUNITY_VIDEO', 'COMMUNITY_AUDIO', 'LOCATION_VIDEO'
    ));

CREATE TABLE community_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug VARCHAR(100) NOT NULL,
    name VARCHAR(140) NOT NULL,
    description VARCHAR(800) NOT NULL DEFAULT '',
    display_order INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_community_categories_slug UNIQUE (slug),
    CONSTRAINT ck_community_categories_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_community_categories_order CHECK (display_order >= 0)
);

ALTER TABLE community_submissions
    ADD COLUMN category_id UUID REFERENCES community_categories(id) ON DELETE RESTRICT,
    ADD COLUMN story_language_id UUID REFERENCES languages(id) ON DELETE RESTRICT,
    ADD COLUMN hindi_translation TEXT,
    ADD COLUMN english_translation TEXT,
    ADD COLUMN cover_media_asset_id UUID UNIQUE REFERENCES media_assets(id) ON DELETE RESTRICT;

-- Community contributions can describe a regional language or topic without naming a district.
-- Place-linked experiences still require a district for the existing composite place constraint.
ALTER TABLE community_submissions ALTER COLUMN district_id DROP NOT NULL;
ALTER TABLE community_submissions
    ADD CONSTRAINT ck_community_location_requires_district
    CHECK (location_id IS NULL OR district_id IS NOT NULL);

ALTER TABLE community_submissions DROP CONSTRAINT ck_community_submission_type;
ALTER TABLE community_submissions ADD CONSTRAINT ck_community_submission_type CHECK (contribution_type IN (
    'PHOTO', 'VIDEO', 'STORY', 'TRADITION', 'FESTIVAL', 'FOOD', 'PLACE', 'HERITAGE', 'OTHER', 'EXPERIENCE'
));

ALTER TABLE community_submissions DROP CONSTRAINT ck_community_submission_media_type;
ALTER TABLE community_submissions ADD CONSTRAINT ck_community_submission_media_type
    CHECK (media_type IN ('TEXT', 'PHOTO', 'VIDEO', 'AUDIO'));
ALTER TABLE community_submissions DROP CONSTRAINT ck_community_submission_media_pair;
ALTER TABLE community_submissions ADD CONSTRAINT ck_community_submission_media_pair CHECK (
    (media_type = 'TEXT' AND media_asset_id IS NULL)
    OR (media_type IN ('PHOTO', 'VIDEO', 'AUDIO') AND media_asset_id IS NOT NULL)
);
ALTER TABLE community_submissions DROP CONSTRAINT ck_community_submission_required_media;
ALTER TABLE community_submissions ADD CONSTRAINT ck_community_submission_required_media CHECK (
    (contribution_type <> 'PHOTO' OR media_type = 'PHOTO')
    AND (contribution_type <> 'VIDEO' OR media_type = 'VIDEO')
    AND (contribution_type <> 'EXPERIENCE' OR location_id IS NOT NULL)
);

CREATE INDEX ix_community_submission_category_public
    ON community_submissions (category_id, published_at DESC, id DESC)
    WHERE status = 'APPROVED' AND is_published = TRUE;
CREATE INDEX ix_community_submission_place_experiences
    ON community_submissions (location_id, published_at DESC, id DESC)
    WHERE contribution_type = 'EXPERIENCE' AND status = 'APPROVED' AND is_published = TRUE;
CREATE INDEX ix_community_submission_language_stories
    ON community_submissions (story_language_id, published_at DESC, id DESC)
    WHERE contribution_type = 'STORY' AND status = 'APPROVED' AND is_published = TRUE;
CREATE INDEX ix_community_submission_reels
    ON community_submissions (category_id, published_at DESC, id DESC)
    WHERE media_type = 'VIDEO' AND status = 'APPROVED' AND is_published = TRUE;

ALTER TABLE community_submission_history DROP CONSTRAINT ck_community_history_action;
ALTER TABLE community_submission_history ADD CONSTRAINT ck_community_history_action CHECK (action IN (
    'SUBMITTED', 'RESUBMITTED', 'APPROVED', 'REJECTED', 'CHANGES_REQUESTED', 'UNPUBLISHED', 'REPUBLISHED', 'MODERATOR_EDITED'
));

CREATE TABLE community_video_likes (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    submission_id UUID NOT NULL REFERENCES community_submissions(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, submission_id)
);
CREATE INDEX ix_community_video_likes_count ON community_video_likes (submission_id, created_at DESC);

CREATE TABLE community_video_watchlist (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    submission_id UUID NOT NULL REFERENCES community_submissions(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, submission_id)
);
CREATE INDEX ix_community_video_watchlist_user ON community_video_watchlist (user_id, created_at DESC);

INSERT INTO community_categories(slug, name, description, display_order) VALUES
    ('places-and-journeys', 'Places & journeys', '', 0),
    ('culture-and-traditions', 'Culture & traditions', '', 1),
    ('stories-and-language', 'Stories & language', '', 2),
    ('food-and-community', 'Food & community', '', 3)
ON CONFLICT (slug) DO NOTHING;

ALTER TABLE stories
    ADD COLUMN audio_media_id UUID REFERENCES media_assets(id) ON DELETE SET NULL;
CREATE INDEX ix_stories_audio_media ON stories (audio_media_id) WHERE audio_media_id IS NOT NULL;
