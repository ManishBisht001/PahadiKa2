ALTER TABLE user_wishlist_items
    DROP CONSTRAINT ck_wishlist_content_type;

ALTER TABLE user_wishlist_items
    ADD CONSTRAINT ck_wishlist_content_type
    CHECK (content_type IN ('PLACE', 'STORY', 'FESTIVAL', 'GALLERY', 'COMMUNITY'));

INSERT INTO user_wishlist_items(user_id, content_type, content_id, created_at)
SELECT user_id, 'COMMUNITY', submission_id, created_at
FROM community_video_watchlist
ON CONFLICT (user_id, content_type, content_id) DO NOTHING;

DROP TABLE community_video_watchlist;
