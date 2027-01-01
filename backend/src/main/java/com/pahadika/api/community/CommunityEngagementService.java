package com.pahadika.api.community;

import com.pahadika.api.common.api.ApiException;
import com.pahadika.api.community.CommunityDtos.Engagement;
import com.pahadika.api.community.CommunityDtos.GalleryItem;
import com.pahadika.api.community.CommunityDtos.PageResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommunityEngagementService {
    private final JdbcTemplate jdbc;
    private final CommunityRepository community;

    public CommunityEngagementService(JdbcTemplate jdbc, CommunityRepository community) {
        this.jdbc = jdbc;
        this.community = community;
    }

    public Engagement engagement(UUID submissionId, UUID userId) {
        requirePublicGalleryMedia(submissionId);
        long count = jdbc.queryForObject("SELECT count(*) FROM content_likes WHERE content_type='COMMUNITY' AND content_id=?", Long.class, submissionId);
        boolean liked = userId != null && exists("content_likes", userId, submissionId);
        boolean saved = userId != null && existsWishlist(userId, submissionId);
        return new Engagement(count, liked, saved);
    }

    @Transactional
    public Engagement like(UUID submissionId, UUID userId, boolean liked) {
        requirePublicGalleryMedia(submissionId);
        if (liked) jdbc.update("INSERT INTO content_likes(user_id,content_type,content_id) VALUES (?,'COMMUNITY',?) ON CONFLICT DO NOTHING", userId, submissionId);
        else jdbc.update("DELETE FROM content_likes WHERE user_id=? AND content_type='COMMUNITY' AND content_id=?", userId, submissionId);
        return engagement(submissionId, userId);
    }

    @Transactional
    public Engagement save(UUID submissionId, UUID userId, boolean saved) {
        requirePublicGalleryMedia(submissionId);
        if (saved) jdbc.update("INSERT INTO user_wishlist_items(user_id,content_type,content_id) VALUES (?,'COMMUNITY',?) ON CONFLICT DO NOTHING", userId, submissionId);
        else jdbc.update("DELETE FROM user_wishlist_items WHERE user_id=? AND content_type='COMMUNITY' AND content_id=?", userId, submissionId);
        return engagement(submissionId, userId);
    }

    public PageResponse<GalleryItem> watchlist(UUID userId, int page, int size) {
        if (page < 0 || page > 100_000 || size < 1 || size > 50) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE", "Page and size are outside the allowed range.");
        }
        return community.watchlist(userId, page, size);
    }

    private void requirePublicGalleryMedia(UUID submissionId) {
        if (!community.publicGalleryMedia(submissionId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "COMMUNITY_SUBMISSION_NOT_FOUND", "The requested contribution was not found.");
        }
    }

    private boolean exists(String table, UUID userId, UUID submissionId) {
        String sql = "SELECT EXISTS(SELECT 1 FROM " + table + " WHERE user_id=? AND "
                + ("content_likes".equals(table) ? "content_type='COMMUNITY' AND content_id=?" : "submission_id=?") + ")";
        Boolean present = jdbc.queryForObject(sql, Boolean.class, userId, submissionId);
        return Boolean.TRUE.equals(present);
    }

    private boolean existsWishlist(UUID userId, UUID submissionId) {
        Boolean present = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM user_wishlist_items WHERE user_id=? AND content_type='COMMUNITY' AND content_id=?)", Boolean.class, userId, submissionId);
        return Boolean.TRUE.equals(present);
    }
}
