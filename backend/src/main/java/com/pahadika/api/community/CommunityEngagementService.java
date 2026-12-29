package com.pahadika.api.community;

import com.pahadika.api.common.api.ApiException;
import com.pahadika.api.community.CommunityDtos.Engagement;
import com.pahadika.api.community.CommunityDtos.GalleryItem;
import com.pahadika.api.community.CommunityDtos.PageResponse;
import com.pahadika.api.community.CommunityDtos.UsefulEngagement;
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
        requirePublicVideo(submissionId);
        long count = jdbc.queryForObject("SELECT count(*) FROM community_video_likes WHERE submission_id=?", Long.class, submissionId);
        boolean liked = userId != null && exists("community_video_likes", userId, submissionId);
        boolean saved = userId != null && exists("community_video_watchlist", userId, submissionId);
        return new Engagement(count, liked, saved);
    }

    @Transactional
    public Engagement like(UUID submissionId, UUID userId, boolean liked) {
        requirePublicVideo(submissionId);
        if (liked) jdbc.update("INSERT INTO community_video_likes(user_id,submission_id) VALUES (?,?) ON CONFLICT DO NOTHING", userId, submissionId);
        else jdbc.update("DELETE FROM community_video_likes WHERE user_id=? AND submission_id=?", userId, submissionId);
        return engagement(submissionId, userId);
    }

    @Transactional
    public Engagement save(UUID submissionId, UUID userId, boolean saved) {
        requirePublicVideo(submissionId);
        if (saved) jdbc.update("INSERT INTO community_video_watchlist(user_id,submission_id) VALUES (?,?) ON CONFLICT DO NOTHING", userId, submissionId);
        else jdbc.update("DELETE FROM community_video_watchlist WHERE user_id=? AND submission_id=?", userId, submissionId);
        return engagement(submissionId, userId);
    }

    public UsefulEngagement useful(UUID submissionId, UUID userId) {
        requirePublicExperience(submissionId);
        long count = jdbc.queryForObject("SELECT count(*) FROM community_experience_useful_votes WHERE submission_id=?", Long.class, submissionId);
        boolean voted = userId != null && exists("community_experience_useful_votes", userId, submissionId);
        return new UsefulEngagement(count, voted);
    }

    @Transactional
    public UsefulEngagement setUseful(UUID submissionId, UUID userId, boolean useful) {
        requirePublicExperience(submissionId);
        if (useful) jdbc.update("INSERT INTO community_experience_useful_votes(user_id,submission_id) VALUES (?,?) ON CONFLICT DO NOTHING", userId, submissionId);
        else jdbc.update("DELETE FROM community_experience_useful_votes WHERE user_id=? AND submission_id=?", userId, submissionId);
        return useful(submissionId, userId);
    }

    public PageResponse<GalleryItem> watchlist(UUID userId, int page, int size) {
        if (page < 0 || page > 100_000 || size < 1 || size > 50) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE", "Page and size are outside the allowed range.");
        }
        return community.watchlist(userId, page, size);
    }

    private void requirePublicVideo(UUID submissionId) {
        if (!community.publicVideo(submissionId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "COMMUNITY_SUBMISSION_NOT_FOUND", "The requested video was not found.");
        }
    }

    private void requirePublicExperience(UUID submissionId) {
        if (!community.publicExperience(submissionId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "COMMUNITY_EXPERIENCE_NOT_FOUND", "The requested experience was not found.");
        }
    }

    private boolean exists(String table, UUID userId, UUID submissionId) {
        String sql = "SELECT EXISTS(SELECT 1 FROM " + table + " WHERE user_id=? AND submission_id=?)";
        Boolean present = jdbc.queryForObject(sql, Boolean.class, userId, submissionId);
        return Boolean.TRUE.equals(present);
    }
}
