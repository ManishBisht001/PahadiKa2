-- Phase 6 additions. V1 through V8 remain unchanged.

ALTER TABLE users ADD COLUMN display_name VARCHAR(80);

ALTER TABLE language_lesson_examples
    ADD COLUMN audio_media_id UUID REFERENCES media_assets(id) ON DELETE SET NULL;
CREATE INDEX ix_language_example_audio ON language_lesson_examples(audio_media_id) WHERE audio_media_id IS NOT NULL;

ALTER TABLE admin_gallery_media
    ADD COLUMN title VARCHAR(220) NOT NULL DEFAULT '',
    ADD COLUMN description TEXT NOT NULL DEFAULT '',
    ADD COLUMN thumbnail_media_id UUID REFERENCES media_assets(id) ON DELETE SET NULL;
UPDATE admin_gallery_media SET title=caption WHERE title='';
CREATE INDEX ix_admin_gallery_video_detail ON admin_gallery_media(created_at DESC)
    WHERE active AND publication_state='PUBLISHED';

CREATE TABLE user_wishlist_items (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    content_type VARCHAR(24) NOT NULL,
    content_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, content_type, content_id),
    CONSTRAINT ck_wishlist_content_type CHECK (content_type IN ('PLACE', 'STORY', 'FESTIVAL'))
);
CREATE INDEX ix_user_wishlist_created ON user_wishlist_items(user_id, created_at DESC);

CREATE TABLE feedback_submissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    submission_type VARCHAR(24) NOT NULL,
    sender_name VARCHAR(120) NOT NULL DEFAULT '',
    sender_email VARCHAR(254) NOT NULL DEFAULT '',
    target_type VARCHAR(24),
    target_id UUID,
    message VARCHAR(5000) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'NEW',
    reviewed_by UUID REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_feedback_type CHECK (submission_type IN ('FEEDBACK', 'REPORT', 'CONTACT')),
    CONSTRAINT ck_feedback_status CHECK (status IN ('NEW', 'REVIEWED', 'RESOLVED', 'DISMISSED')),
    CONSTRAINT ck_feedback_target CHECK (
        (submission_type='REPORT' AND target_type IS NOT NULL AND target_type IN ('PLACE','STORY','FESTIVAL','NEWS','LESSON','CULTURE','GALLERY','COMMUNITY') AND target_id IS NOT NULL)
        OR (submission_type<>'REPORT' AND target_type IS NULL AND target_id IS NULL)
    ),
    CONSTRAINT ck_feedback_message CHECK (length(btrim(message)) BETWEEN 10 AND 5000),
    CONSTRAINT ck_feedback_review CHECK ((status='NEW' AND reviewed_at IS NULL) OR (status<>'NEW' AND reviewed_at IS NOT NULL))
);
CREATE INDEX ix_feedback_queue ON feedback_submissions(status, created_at DESC);
CREATE INDEX ix_feedback_user_created ON feedback_submissions(user_id, created_at DESC) WHERE user_id IS NOT NULL;

