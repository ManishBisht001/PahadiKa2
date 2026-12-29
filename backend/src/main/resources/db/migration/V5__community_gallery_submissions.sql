-- Phase 5: private community contributions with audited moderation.

ALTER TABLE media_assets DROP CONSTRAINT ck_media_content_type;
ALTER TABLE media_assets ADD CONSTRAINT ck_media_content_type
    CHECK (content_type IN (
        'image/jpeg', 'image/png',
        'audio/mpeg', 'audio/mp4', 'audio/ogg', 'audio/wav', 'audio/webm',
        'video/mp4', 'video/webm'
    ));

ALTER TABLE media_assets DROP CONSTRAINT ck_media_kind;
ALTER TABLE media_assets ADD CONSTRAINT ck_media_kind
    CHECK (media_kind IN (
        'PROFILE_IMAGE', 'CONTENT_PHOTO', 'HERO_DEMO', 'LESSON_AUDIO',
        'COMMUNITY_PHOTO', 'COMMUNITY_VIDEO'
    ));

ALTER TABLE media_assets DROP CONSTRAINT ck_media_dimensions_by_type;
ALTER TABLE media_assets ADD CONSTRAINT ck_media_dimensions_by_type
    CHECK (
        (content_type LIKE 'image/%' AND width > 0 AND height > 0)
        OR ((content_type LIKE 'audio/%' OR content_type LIKE 'video/%') AND width IS NULL AND height IS NULL)
    );

ALTER TABLE tourist_places
    ADD CONSTRAINT uq_tourist_places_id_district UNIQUE (id, district_id);

CREATE TABLE community_submissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    contributor_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    title VARCHAR(180) NOT NULL,
    description TEXT NOT NULL,
    contribution_type VARCHAR(24) NOT NULL,
    media_type VARCHAR(16) NOT NULL DEFAULT 'TEXT',
    district_id UUID NOT NULL REFERENCES districts(id) ON DELETE RESTRICT,
    location_id UUID,
    media_asset_id UUID UNIQUE REFERENCES media_assets(id) ON DELETE RESTRICT,
    source_name VARCHAR(180),
    source_url VARCHAR(800),
    rights_declared BOOLEAN NOT NULL,
    consent_confirmed BOOLEAN NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    is_published BOOLEAN NOT NULL DEFAULT FALSE,
    published_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_community_location_district
        FOREIGN KEY (location_id, district_id)
        REFERENCES tourist_places(id, district_id) ON DELETE RESTRICT,
    CONSTRAINT ck_community_submission_title CHECK (length(btrim(title)) BETWEEN 1 AND 180),
    CONSTRAINT ck_community_submission_description CHECK (length(btrim(description)) BETWEEN 1 AND 12000),
    CONSTRAINT ck_community_submission_type CHECK (contribution_type IN (
        'PHOTO', 'VIDEO', 'STORY', 'TRADITION', 'FESTIVAL', 'FOOD', 'PLACE', 'HERITAGE', 'OTHER'
    )),
    CONSTRAINT ck_community_submission_media_type CHECK (media_type IN ('TEXT', 'PHOTO', 'VIDEO')),
    CONSTRAINT ck_community_submission_media_pair CHECK (
        (media_type = 'TEXT' AND media_asset_id IS NULL)
        OR (media_type IN ('PHOTO', 'VIDEO') AND media_asset_id IS NOT NULL)
    ),
    CONSTRAINT ck_community_submission_required_media CHECK (
        (contribution_type <> 'PHOTO' OR media_type = 'PHOTO')
        AND (contribution_type <> 'VIDEO' OR media_type = 'VIDEO')
    ),
    CONSTRAINT ck_community_submission_consent CHECK (rights_declared AND consent_confirmed),
    CONSTRAINT ck_community_submission_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CHANGES_REQUESTED')),
    CONSTRAINT ck_community_submission_publication CHECK (
        (NOT is_published OR (status = 'APPROVED' AND published_at IS NOT NULL))
    )
);

CREATE INDEX ix_community_submission_owner_created
    ON community_submissions (contributor_user_id, created_at DESC);
CREATE INDEX ix_community_submission_review_queue
    ON community_submissions (status, district_id, contribution_type, created_at DESC);
CREATE INDEX ix_community_submission_public_gallery
    ON community_submissions (published_at DESC, id DESC)
    WHERE status = 'APPROVED' AND is_published = TRUE;

CREATE TABLE community_submission_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    submission_id UUID NOT NULL REFERENCES community_submissions(id) ON DELETE RESTRICT,
    actor_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    action VARCHAR(24) NOT NULL,
    from_status VARCHAR(24),
    to_status VARCHAR(24) NOT NULL,
    reason VARCHAR(2000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_community_history_action CHECK (action IN (
        'SUBMITTED', 'RESUBMITTED', 'APPROVED', 'REJECTED', 'CHANGES_REQUESTED', 'UNPUBLISHED', 'REPUBLISHED'
    )),
    CONSTRAINT ck_community_history_from_status CHECK (
        from_status IS NULL OR from_status IN ('PENDING', 'APPROVED', 'REJECTED', 'CHANGES_REQUESTED')
    ),
    CONSTRAINT ck_community_history_to_status CHECK (
        to_status IN ('PENDING', 'APPROVED', 'REJECTED', 'CHANGES_REQUESTED')
    )
);

CREATE INDEX ix_community_submission_history_timeline
    ON community_submission_history (submission_id, created_at, id);
