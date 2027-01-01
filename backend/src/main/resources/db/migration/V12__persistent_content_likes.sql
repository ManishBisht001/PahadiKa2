CREATE TABLE content_likes (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    content_type VARCHAR(24) NOT NULL,
    content_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_content_likes PRIMARY KEY (user_id, content_type, content_id),
    CONSTRAINT ck_content_likes_type CHECK (content_type IN (
        'PLACE', 'STORY', 'FESTIVAL', 'NEWS', 'LESSON', 'CULTURE', 'GALLERY', 'COMMUNITY'
    ))
);

CREATE INDEX ix_content_likes_target ON content_likes (content_type, content_id);

INSERT INTO content_likes (user_id, content_type, content_id, created_at)
SELECT user_id, 'COMMUNITY', submission_id, min(created_at)
FROM (
    SELECT user_id, submission_id, created_at FROM community_video_likes
    UNION ALL
    SELECT user_id, submission_id, created_at FROM community_experience_useful_votes
) existing_likes
GROUP BY user_id, submission_id
ON CONFLICT (user_id, content_type, content_id) DO NOTHING;
