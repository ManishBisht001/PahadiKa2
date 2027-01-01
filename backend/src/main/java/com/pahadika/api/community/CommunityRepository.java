package com.pahadika.api.community;

import static com.pahadika.api.community.CommunityDtos.*;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CommunityRepository {
    private static final String BASE_FROM = """
            FROM community_submissions s
            JOIN users u ON u.id=s.contributor_user_id
            LEFT JOIN districts d ON d.id=s.district_id
            LEFT JOIN tourist_places p ON p.id=s.location_id
            LEFT JOIN community_categories cc ON cc.id=s.category_id
            LEFT JOIN languages sl ON sl.id=s.story_language_id
            LEFT JOIN LATERAL (
              SELECT h.reason FROM community_submission_history h
              WHERE h.submission_id=s.id AND h.reason IS NOT NULL
              ORDER BY h.created_at DESC,h.id DESC LIMIT 1
            ) feedback ON true
            """;
    private static final String BASE_SELECT = """
            SELECT s.id,s.contributor_user_id,u.username AS contributor_display_name,s.category_id,cc.slug AS category_slug,cc.name AS category_name,
              s.story_language_id,sl.name AS story_language_name,s.hindi_translation,s.english_translation,s.cover_media_asset_id,
              s.title,s.description,
              s.contribution_type,s.media_type,s.district_id,d.slug AS district_slug,d.name AS district_name,
              s.location_id,p.slug AS location_slug,p.name AS location_name,s.media_asset_id,s.source_name,s.source_url,
              s.rights_declared,s.consent_confirmed,s.status,s.is_published,s.published_at,s.created_at,s.updated_at,
              COALESCE(feedback.reason,'') AS moderation_feedback
            """ + BASE_FROM;

    private static final String GALLERY_SELECT = """
            SELECT s.id,s.title,s.description,s.contribution_type,s.media_type,s.category_id,cc.slug AS category_slug,cc.name AS category_name,
              (SELECT count(*) FROM content_likes likes WHERE likes.content_type='COMMUNITY' AND likes.content_id=s.id) AS like_count,
              s.district_id,d.slug AS district_slug,
              CASE WHEN CAST(? AS UUID) IS NULL THEN false ELSE EXISTS(
                SELECT 1 FROM content_likes likes WHERE likes.content_type='COMMUNITY' AND likes.content_id=s.id AND likes.user_id=CAST(? AS UUID)
              ) END AS liked,
              d.name AS district_name,s.location_id,p.slug AS location_slug,p.name AS location_name,
              s.media_asset_id,u.username AS contributor_display_name,s.source_name,s.source_url,s.published_at
            FROM community_submissions s
            JOIN users u ON u.id=s.contributor_user_id
            LEFT JOIN districts d ON d.id=s.district_id AND d.active=true AND d.publication_state='PUBLISHED'
            LEFT JOIN tourist_places p ON p.id=s.location_id AND p.active=true AND p.publication_state='PUBLISHED'
            LEFT JOIN community_categories cc ON cc.id=s.category_id
            LEFT JOIN media_assets m ON m.id=s.media_asset_id
            WHERE s.status='APPROVED' AND s.is_published=true
              AND (s.district_id IS NULL OR d.id IS NOT NULL)
              AND (s.category_id IS NULL OR cc.active=true)
              AND (s.media_asset_id IS NULL OR m.publication_state='PUBLIC')
            """;
    private static final String PUBLIC_STORY_SELECT = """
            SELECT s.id,s.title,s.description AS story_text,lang.slug AS language_slug,lang.name AS language_name,
              s.hindi_translation,s.english_translation,s.media_asset_id AS audio_media_id,
              s.cover_media_asset_id,cu.username AS contributor_display_name,s.published_at
            FROM community_submissions s
            JOIN users cu ON cu.id=s.contributor_user_id
            JOIN languages lang ON lang.id=s.story_language_id AND lang.active=true AND lang.publication_state='PUBLISHED'
            LEFT JOIN media_assets audio ON audio.id=s.media_asset_id
            LEFT JOIN media_assets cover ON cover.id=s.cover_media_asset_id
            WHERE s.contribution_type='STORY' AND s.status='APPROVED' AND s.is_published=true
              AND (s.media_asset_id IS NULL OR (s.media_type='AUDIO' AND audio.publication_state='PUBLIC'))
              AND (s.cover_media_asset_id IS NULL OR cover.publication_state='PUBLIC')
            """;

    private final JdbcTemplate jdbc;
    public CommunityRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<CommunityCategory> categories(boolean includeInactive) {
        return jdbc.query("SELECT id,slug,name,description,display_order,active FROM community_categories WHERE (? OR active=true) ORDER BY display_order,name",
                (rs, row) -> new CommunityCategory(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"),
                        rs.getString("description"), rs.getInt("display_order"), rs.getBoolean("active")), includeInactive);
    }

    public CommunityCategory category(UUID id) {
        List<CommunityCategory> rows = jdbc.query("SELECT id,slug,name,description,display_order,active FROM community_categories WHERE id=?",
                (rs, row) -> new CommunityCategory(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"),
                        rs.getString("description"), rs.getInt("display_order"), rs.getBoolean("active")), id);
        return rows.stream().findFirst().orElse(null);
    }

    public boolean categorySlugInUse(String slug, UUID excludingId) {
        Boolean exists = excludingId == null
                ? jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM community_categories WHERE slug=?)", Boolean.class, slug)
                : jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM community_categories WHERE slug=? AND id<>?)", Boolean.class, slug, excludingId);
        return Boolean.TRUE.equals(exists);
    }

    public CommunityCategory saveCategory(UUID id, String slug, CommunityCategoryWrite value) {
        if (id == null) {
            id = jdbc.queryForObject("INSERT INTO community_categories(slug,name,description,display_order,active) VALUES (?,?,?,?,?) RETURNING id",
                    UUID.class, slug, value.name().trim(), clean(value.description()), value.displayOrder(), value.active());
        } else {
            jdbc.update("UPDATE community_categories SET slug=?,name=?,description=?,display_order=?,active=?,updated_at=now() WHERE id=?",
                    slug, value.name().trim(), clean(value.description()), value.displayOrder(), value.active(), id);
        }
        return category(id);
    }

    public void deactivateCategory(UUID id) {
        jdbc.update("UPDATE community_categories SET active=false,updated_at=now() WHERE id=?", id);
    }

    public boolean languageAvailable(UUID id) {
        Boolean found = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM languages WHERE id=? AND active=true AND publication_state='PUBLISHED')",
                Boolean.class, id);
        return Boolean.TRUE.equals(found);
    }

    public PageResponse<GalleryItem> gallery(String category, String mediaType, UUID viewerId, int page, int size) {
        StringBuilder where = new StringBuilder(GALLERY_SELECT);
        List<Object> args = new ArrayList<>();
        args.add(viewerId); args.add(viewerId);
        where.append(" AND s.media_type IN ('PHOTO','VIDEO')");
        if (category != null) { where.append(" AND cc.slug=?"); args.add(category); }
        if (mediaType != null) { where.append(" AND s.media_type=?"); args.add(mediaType); }
        Long total = jdbc.queryForObject("SELECT count(*) FROM (" + where + ") visible_gallery", Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size); pageArgs.add((long) page * size);
        List<GalleryItem> items = jdbc.query(where + " ORDER BY s.published_at DESC,s.id DESC LIMIT ? OFFSET ?",
                (rs, row) -> galleryRow(rs), pageArgs.toArray());
        return page(items, page, size, total);
    }

    public GalleryItem publicItem(UUID id, UUID viewerId) {
        List<GalleryItem> rows = jdbc.query(GALLERY_SELECT + " AND s.id=?", (rs, row) -> galleryRow(rs), viewerId, viewerId, id);
        return rows.stream().findFirst().orElse(null);
    }

    public boolean publicVideo(UUID id) {
            Boolean found = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM community_submissions s JOIN media_assets m ON m.id=s.media_asset_id AND m.publication_state='PUBLIC' WHERE s.id=? AND s.status='APPROVED' AND s.is_published=true AND s.media_type='VIDEO')",
                Boolean.class, id);
        return Boolean.TRUE.equals(found);
    }

    public boolean publicGalleryMedia(UUID id) {
        Boolean found = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM community_submissions s JOIN media_assets m ON m.id=s.media_asset_id AND m.publication_state='PUBLIC' WHERE s.id=? AND s.status='APPROVED' AND s.is_published=true AND s.media_type IN ('PHOTO','VIDEO'))",
                Boolean.class, id);
        return Boolean.TRUE.equals(found);
    }

    public boolean publicExperience(UUID id) {
        GalleryItem item = publicItem(id, null);
        return item != null && "EXPERIENCE".equals(item.contributionType());
    }

    public PageResponse<GalleryItem> placeExperiences(String locationSlug, String sort, UUID viewerId, int page, int size) {
        String where = GALLERY_SELECT + " AND (s.contribution_type='EXPERIENCE' OR s.media_type IN ('PHOTO','VIDEO')) AND p.slug=?";
        Long total = jdbc.queryForObject("SELECT count(*) FROM (" + where + ") public_experiences", Long.class, viewerId, viewerId, locationSlug);
        String order = "MOST_LIKED".equals(sort)
                ? "like_count DESC,s.published_at DESC,s.id DESC" : "s.published_at DESC,s.id DESC";
        List<GalleryItem> items = jdbc.query(where + " ORDER BY " + order + " LIMIT ? OFFSET ?",
                (rs, row) -> galleryRow(rs), viewerId, viewerId, locationSlug, size, (long) page * size);
        return page(items, page, size, total);
    }

    public PageResponse<CommunityStory> publicStories(String languageSlug, int page, int size) {
        String where = PUBLIC_STORY_SELECT + (languageSlug == null ? "" : " AND lang.slug=?");
        Long total = languageSlug == null
                ? jdbc.queryForObject("SELECT count(*) FROM (" + where + ") public_stories", Long.class)
                : jdbc.queryForObject("SELECT count(*) FROM (" + where + ") public_stories", Long.class, languageSlug);
        List<CommunityStory> items = jdbc.query(where + " ORDER BY s.published_at DESC,s.id DESC LIMIT ? OFFSET ?", (rs, row) -> {
            UUID audio = rs.getObject("audio_media_id", UUID.class), cover = rs.getObject("cover_media_asset_id", UUID.class);
            return new CommunityStory(rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("language_slug"),
                    rs.getString("language_name"), rs.getString("story_text"), rs.getString("hindi_translation"),
                    rs.getString("english_translation"), audio, audio == null ? null : "/api/v1/media/" + audio,
                    cover, cover == null ? null : "/api/v1/media/" + cover, rs.getString("contributor_display_name"),
                    rs.getObject("published_at", OffsetDateTime.class));
        }, languageSlug == null ? new Object[]{size, (long) page * size} : new Object[]{languageSlug, size, (long) page * size});
        return page(items, page, size, total);
    }

    public CommunityStory publicStory(UUID id) {
        List<CommunityStory> rows = jdbc.query(PUBLIC_STORY_SELECT + " AND s.id=?", (rs, row) -> {
            UUID audio = rs.getObject("audio_media_id", UUID.class), cover = rs.getObject("cover_media_asset_id", UUID.class);
            return new CommunityStory(rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("language_slug"),
                    rs.getString("language_name"), rs.getString("story_text"), rs.getString("hindi_translation"),
                    rs.getString("english_translation"), audio, audio == null ? null : "/api/v1/media/" + audio,
                    cover, cover == null ? null : "/api/v1/media/" + cover, rs.getString("contributor_display_name"),
                    rs.getObject("published_at", OffsetDateTime.class));
        }, id);
        return rows.stream().findFirst().orElse(null);
    }

    public PageResponse<GalleryItem> watchlist(UUID userId, int page, int size) {
        String where = GALLERY_SELECT + " AND s.media_type='VIDEO' AND EXISTS(SELECT 1 FROM user_wishlist_items w WHERE w.content_type='COMMUNITY' AND w.content_id=s.id AND w.user_id=?)";
        Long total = jdbc.queryForObject("SELECT count(*) FROM (" + where + ") saved_videos", Long.class, userId, userId, userId);
        List<GalleryItem> items = jdbc.query(where + " ORDER BY s.published_at DESC,s.id DESC LIMIT ? OFFSET ?",
                (rs, row) -> galleryRow(rs), userId, userId, userId, size, (long) page * size);
        return page(items, page, size, total);
    }

    public PageResponse<SubmissionSummary> mySubmissions(UUID ownerId, String status, int page, int size) {
        String where = " WHERE s.contributor_user_id=?";
        List<Object> args = new ArrayList<>();
        args.add(ownerId);
        if ("APPROVED".equals(status) || "PENDING".equals(status)) {
            where += " AND s.status=?";
            args.add(status);
        } else if ("NEEDS_ATTENTION".equals(status)) {
            where += " AND s.status IN ('REJECTED','CHANGES_REQUESTED')";
        }
        return submissionPage(where, args, page, size);
    }

    public PageResponse<SubmissionSummary> reviewQueue(String status, String district, String category,
            String mediaType, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (status != null) { where.append(" AND s.status=?"); args.add(status); }
        if (district != null) { where.append(" AND d.slug=?"); args.add(district); }
        if (category != null) { where.append(" AND cc.slug=?"); args.add(category); }
        if (mediaType != null) { where.append(" AND s.media_type=?"); args.add(mediaType); }
        return submissionPage(where.toString(), args, page, size);
    }

    private PageResponse<SubmissionSummary> submissionPage(String filter, List<Object> args, int page, int size) {
        Long total = jdbc.queryForObject("SELECT count(*)" + BASE_FROM + filter, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size); pageArgs.add((long) page * size);
        List<SubmissionSummary> items = jdbc.query(BASE_SELECT + filter + " ORDER BY s.created_at DESC,s.id DESC LIMIT ? OFFSET ?",
                (rs, row) -> summaryRow(rs), pageArgs.toArray());
        return page(items, page, size, total);
    }

    public SubmissionDetail detail(UUID id) {
        List<SubmissionRow> rows = jdbc.query(BASE_SELECT + " WHERE s.id=?", (rs, row) -> submissionRow(rs), id);
        return rows.stream().findFirst().map(row -> detail(row, history(id))).orElse(null);
    }

    public SubmissionDetail ownedDetail(UUID id, UUID ownerId) {
        List<SubmissionRow> rows = jdbc.query(BASE_SELECT + " WHERE s.id=? AND s.contributor_user_id=?",
                (rs, row) -> submissionRow(rs), id, ownerId);
        return rows.stream().findFirst().map(row -> detail(row, history(id))).orElse(null);
    }

    public SubmissionRecord forUpdate(UUID id) {
        List<SubmissionRecord> rows = jdbc.query("SELECT id,contributor_user_id,status,is_published,media_asset_id FROM community_submissions WHERE id=? FOR UPDATE",
                (rs, row) -> new SubmissionRecord(rs.getObject("id", UUID.class), rs.getObject("contributor_user_id", UUID.class),
                        rs.getString("status"), rs.getBoolean("is_published"), rs.getObject("media_asset_id", UUID.class)), id);
        return rows.stream().findFirst().orElse(null);
    }

    public SubmissionRecord ownedForUpdate(UUID id, UUID ownerId) {
        List<SubmissionRecord> rows = jdbc.query("SELECT id,contributor_user_id,status,is_published,media_asset_id FROM community_submissions WHERE id=? AND contributor_user_id=? FOR UPDATE",
                (rs, row) -> new SubmissionRecord(rs.getObject("id", UUID.class), rs.getObject("contributor_user_id", UUID.class),
                        rs.getString("status"), rs.getBoolean("is_published"), rs.getObject("media_asset_id", UUID.class)), id, ownerId);
        return rows.stream().findFirst().orElse(null);
    }

    public MediaAttachment media(UUID mediaId, UUID excludingSubmissionId) {
        String exclusion = excludingSubmissionId == null ? "" : " AND s.id<>?";
        String sql = "SELECT m.id,m.owner_id,m.media_kind,m.publication_state,EXISTS(SELECT 1 FROM community_submissions s WHERE (s.media_asset_id=m.id OR s.cover_media_asset_id=m.id)" + exclusion + ") AS in_use FROM media_assets m WHERE m.id=?";
        List<Object> args = excludingSubmissionId == null
                ? new ArrayList<>(List.of(mediaId))
                : new ArrayList<>(List.of(excludingSubmissionId, mediaId));
        List<MediaAttachment> rows = jdbc.query(sql,
                (rs, row) -> new MediaAttachment(rs.getObject("id", UUID.class), rs.getObject("owner_id", UUID.class),
                        rs.getString("media_kind"), rs.getString("publication_state"), rs.getBoolean("in_use")), args.toArray());
        return rows.stream().findFirst().orElse(null);
    }

    public boolean districtAvailable(UUID districtId) {
        Boolean found = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM districts WHERE id=? AND active=true AND publication_state='PUBLISHED')",
                Boolean.class, districtId);
        return Boolean.TRUE.equals(found);
    }

    public boolean locationAvailable(UUID districtId, UUID locationId) {
        Boolean found = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM tourist_places p JOIN districts d ON d.id=p.district_id WHERE p.id=? AND p.district_id=? AND p.active=true AND p.publication_state='PUBLISHED' AND d.active=true AND d.publication_state='PUBLISHED')",
                Boolean.class, locationId, districtId);
        return Boolean.TRUE.equals(found);
    }

    public UUID create(UUID ownerId, SubmissionWrite value, String mediaType) {
        return jdbc.queryForObject("""
                INSERT INTO community_submissions(contributor_user_id,title,description,contribution_type,media_type,
                  district_id,location_id,media_asset_id,source_name,source_url,rights_declared,consent_confirmed,
                  category_id,story_language_id,hindi_translation,english_translation,cover_media_asset_id,status)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,'PENDING') RETURNING id
                """, UUID.class, ownerId, value.title().trim(), value.description().trim(), value.contributionType(), mediaType,
                value.districtId(), value.locationId(), value.mediaId(), clean(value.sourceName()), clean(value.sourceUrl()),
                Boolean.TRUE.equals(value.rightsDeclared()), Boolean.TRUE.equals(value.consentConfirmed()), value.categoryId(),
                value.storyLanguageId(), clean(value.hindiTranslation()), clean(value.englishTranslation()), value.coverMediaId());
    }

    public int resubmit(UUID id, SubmissionWrite value, String mediaType) {
        return jdbc.update("""
                UPDATE community_submissions SET title=?,description=?,contribution_type=?,media_type=?,district_id=?,location_id=?,
                  media_asset_id=?,source_name=?,source_url=?,rights_declared=?,consent_confirmed=?,status='PENDING',
                  category_id=?,story_language_id=?,hindi_translation=?,english_translation=?,cover_media_asset_id=?,
                  is_published=false,updated_at=now()
                WHERE id=? AND status='CHANGES_REQUESTED'
                """, value.title().trim(), value.description().trim(), value.contributionType(), mediaType, value.districtId(),
                value.locationId(), value.mediaId(), clean(value.sourceName()), clean(value.sourceUrl()),
                Boolean.TRUE.equals(value.rightsDeclared()), Boolean.TRUE.equals(value.consentConfirmed()), value.categoryId(),
                value.storyLanguageId(), clean(value.hindiTranslation()), clean(value.englishTranslation()), value.coverMediaId(), id);
    }

    public int editByModerator(UUID id, SubmissionWrite value) {
        return jdbc.update("""
                UPDATE community_submissions SET title=?,description=?,source_name=?,source_url=?,category_id=?,
                  story_language_id=?,hindi_translation=?,english_translation=?,status='PENDING',is_published=false,
                  published_at=NULL,updated_at=now() WHERE id=?
                """, value.title().trim(), value.description().trim(), clean(value.sourceName()), clean(value.sourceUrl()),
                value.categoryId(), value.storyLanguageId(), clean(value.hindiTranslation()), clean(value.englishTranslation()), id);
    }

    public int setReviewState(UUID id, String status, boolean published) {
        return jdbc.update("""
                UPDATE community_submissions SET status=?,is_published=?,
                  published_at=CASE WHEN ? THEN now() ELSE published_at END,updated_at=now()
                WHERE id=?
                """, status, published, published, id);
    }

    public void setMediaPublication(UUID mediaId, String state) {
        if (mediaId != null) jdbc.update("UPDATE media_assets SET publication_state=? WHERE id=? AND media_kind IN ('COMMUNITY_PHOTO','COMMUNITY_VIDEO','COMMUNITY_AUDIO')", state, mediaId);
    }

    public void setCoverMediaPublication(UUID mediaId, String state) {
        if (mediaId != null) jdbc.update("UPDATE media_assets SET publication_state=? WHERE id=? AND media_kind='COMMUNITY_PHOTO'", state, mediaId);
    }

    public void addHistory(UUID submissionId, UUID actorId, String action, String fromStatus, String toStatus, String reason) {
        jdbc.update("INSERT INTO community_submission_history(submission_id,actor_user_id,action,from_status,to_status,reason) VALUES (?,?,?,?,?,?)",
                submissionId, actorId, action, fromStatus, toStatus, clean(reason));
    }

    private List<ModerationEvent> history(UUID id) {
        return jdbc.query("""
                SELECT h.id,h.actor_user_id,u.username AS moderator_display_name,h.action,h.from_status,h.to_status,h.reason,h.created_at
                FROM community_submission_history h JOIN users u ON u.id=h.actor_user_id
                WHERE h.submission_id=? ORDER BY h.created_at,h.id
                """, (rs, row) -> new ModerationEvent(rs.getObject("id", UUID.class), rs.getObject("actor_user_id", UUID.class),
                rs.getString("moderator_display_name"), rs.getString("action"), rs.getString("from_status"), rs.getString("to_status"),
                rs.getString("reason"), rs.getObject("created_at", OffsetDateTime.class)), id);
    }

    private static SubmissionSummary summaryRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        UUID mediaId = rs.getObject("media_asset_id", UUID.class);
        return new SubmissionSummary(rs.getObject("id", UUID.class), rs.getObject("contributor_user_id", UUID.class),
                rs.getString("contributor_display_name"), rs.getObject("category_id", UUID.class), rs.getString("category_name"),
                rs.getString("title"), rs.getString("contribution_type"),
                rs.getString("media_type"), rs.getObject("district_id", UUID.class), rs.getString("district_slug"),
                rs.getString("district_name"), rs.getObject("location_id", UUID.class), rs.getString("location_slug"),
                rs.getString("location_name"), mediaId, mediaUrl(mediaId), rs.getString("status"), rs.getBoolean("is_published"),
                rs.getObject("created_at", OffsetDateTime.class), rs.getObject("updated_at", OffsetDateTime.class),
                rs.getObject("published_at", OffsetDateTime.class), rs.getString("moderation_feedback"), rs.getString("description"));
    }

    private static SubmissionRow submissionRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new SubmissionRow(summaryRow(rs), rs.getString("description"), rs.getString("source_name"), rs.getString("source_url"),
                rs.getBoolean("rights_declared"), rs.getBoolean("consent_confirmed"),
                rs.getObject("story_language_id", UUID.class), rs.getString("story_language_name"),
                rs.getString("hindi_translation"), rs.getString("english_translation"),
                rs.getObject("cover_media_asset_id", UUID.class));
    }

    private static SubmissionDetail detail(SubmissionRow row, List<ModerationEvent> history) {
        return new SubmissionDetail(row.summary(), row.description(), row.sourceName(), row.sourceUrl(),
                row.rightsDeclared(), row.consentConfirmed(), row.storyLanguageId(), row.storyLanguageName(),
                row.hindiTranslation(), row.englishTranslation(), row.coverMediaId(), mediaUrl(row.coverMediaId()), history);
    }

    private static GalleryItem galleryRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        UUID mediaId = rs.getObject("media_asset_id", UUID.class);
        return new GalleryItem(rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("description"),
                rs.getString("contribution_type"), rs.getString("media_type"), rs.getObject("category_id", UUID.class),
                rs.getString("category_slug"), rs.getString("category_name"), rs.getLong("like_count"),
                rs.getBoolean("liked"),
                rs.getObject("district_id", UUID.class),
                rs.getString("district_slug"), rs.getString("district_name"), rs.getObject("location_id", UUID.class),
                rs.getString("location_slug"), rs.getString("location_name"), mediaId, mediaUrl(mediaId),
                rs.getString("contributor_display_name"), rs.getString("source_name"), rs.getString("source_url"),
                rs.getObject("published_at", OffsetDateTime.class));
    }

    private static String mediaUrl(UUID id) { return id == null ? null : "/api/v1/media/" + id; }
    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static <T> PageResponse<T> page(List<T> items, int page, int size, Long total) {
        long count = total == null ? 0 : total;
        return new PageResponse<>(items, page, size, count, (int) ((count + size - 1) / size));
    }

    private record SubmissionRow(SubmissionSummary summary, String description, String sourceName, String sourceUrl,
            boolean rightsDeclared, boolean consentConfirmed, UUID storyLanguageId, String storyLanguageName,
            String hindiTranslation, String englishTranslation, UUID coverMediaId) { }
    public record MediaAttachment(UUID id, UUID ownerId, String mediaKind, String publicationState, boolean inUse) { }
}
