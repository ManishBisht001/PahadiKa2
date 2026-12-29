package com.pahadika.api.locations;

import com.pahadika.api.common.api.ApiException;
import com.pahadika.api.locations.LocationDtos.DistrictDto;
import com.pahadika.api.locations.LocationDtos.DistrictWrite;
import com.pahadika.api.locations.LocationDtos.PageResponse;
import com.pahadika.api.locations.LocationDtos.PlaceDto;
import com.pahadika.api.locations.LocationDtos.PlacePhoto;
import com.pahadika.api.locations.LocationDtos.PlaceSummary;
import com.pahadika.api.locations.LocationDtos.PlaceWrite;
import java.net.URI;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.text.Normalizer;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LocationService {
    private static final Set<String> CATEGORIES = Set.of("TEMPLE", "LAKE", "TREKKING", "NATURE", "HERITAGE", "ADVENTURE", "OTHER");
    private static final Set<String> VERIFICATION = Set.of("UNVERIFIED", "NEEDS_REVIEW", "VERIFIED");
    private static final Set<String> PUBLICATION = Set.of("DRAFT", "PUBLISHED");
    private final JdbcTemplate jdbc;

    public LocationService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public PageResponse<DistrictDto> districts(String search, int page, int size, boolean admin) {
        validatePage(page, size);
        StringBuilder where = new StringBuilder(admin ? " WHERE 1=1" : " WHERE d.active=true AND d.publication_state='PUBLISHED'");
        List<Object> args = new ArrayList<>();
        if (notBlank(search)) {
            where.append(" AND (d.name ILIKE ? OR d.introduction ILIKE ?)");
            String term = like(search);
            args.add(term); args.add(term);
        }
        Long total = jdbc.queryForObject("SELECT count(*) FROM districts d" + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args); pageArgs.add(size); pageArgs.add((long) page * size);
        String countPlaces = admin
                ? "(SELECT count(*) FROM tourist_places p WHERE p.district_id=d.id AND p.active=true)"
                : "(SELECT count(*) FROM tourist_places p WHERE p.district_id=d.id AND p.active=true AND p.publication_state='PUBLISHED' AND p.is_hidden_place=false)";
        List<DistrictDto> items = jdbc.query("""
                SELECT d.*, %s AS place_count
                FROM districts d
                %s
                ORDER BY d.name
                LIMIT ? OFFSET ?
                """.formatted(countPlaces, where), this::mapDistrict, pageArgs.toArray());
        return page(items, page, size, total);
    }

    public DistrictDto district(String slug) { return districtBySlug(slug, false); }
    public DistrictDto adminDistrict(UUID id) { return districtById(id); }

    private DistrictDto districtBySlug(String slug, boolean admin) {
        List<DistrictDto> rows = jdbc.query("""
                SELECT d.*, (SELECT count(*) FROM tourist_places p WHERE p.district_id=d.id AND p.active=true
                  AND (? OR (p.publication_state='PUBLISHED' AND p.is_hidden_place=false))) AS place_count
                FROM districts d WHERE d.slug=? AND (? OR (d.active=true AND d.publication_state='PUBLISHED'))
                """, this::mapDistrict, admin, checkedSlug(slug), admin);
        if (rows.isEmpty()) throw notFound("DISTRICT_NOT_FOUND", "The requested district was not found.");
        return rows.getFirst();
    }

    private DistrictDto districtById(UUID id) {
        List<DistrictDto> rows = jdbc.query("SELECT d.*, (SELECT count(*) FROM tourist_places p WHERE p.district_id=d.id AND p.active=true) AS place_count FROM districts d WHERE d.id=?", this::mapDistrict, id);
        if (rows.isEmpty()) throw notFound("DISTRICT_NOT_FOUND", "The requested district was not found.");
        return rows.getFirst();
    }

    public PageResponse<PlaceSummary> places(String search, String districtSlug, String category, int page, int size, boolean admin) {
        return places(search, districtSlug, category, page, size, admin, admin ? null : false);
    }

    public PageResponse<PlaceSummary> places(String search, String districtSlug, String category, int page, int size,
            boolean admin, Boolean hiddenPlace) {
        validatePage(page, size);
        StringBuilder where = new StringBuilder(admin ? " WHERE 1=1" : " WHERE p.active=true AND p.publication_state='PUBLISHED' AND d.active=true AND d.publication_state='PUBLISHED'");
        List<Object> args = new ArrayList<>();
        if (notBlank(search)) {
            where.append(" AND (p.name ILIKE ? OR p.summary ILIKE ? OR d.name ILIKE ?)");
            String term = like(search); args.add(term); args.add(term); args.add(term);
        }
        if (notBlank(districtSlug)) { where.append(" AND d.slug=?"); args.add(checkedSlug(districtSlug)); }
        if (hiddenPlace != null) { where.append(" AND p.is_hidden_place=?"); args.add(hiddenPlace); }
        if (notBlank(category)) {
            List<String> categories = checkedCategories(category);
            where.append(" AND p.category IN (").append(String.join(",", java.util.Collections.nCopies(categories.size(), "?"))).append(")");
            args.addAll(categories);
        }
        Long total = jdbc.queryForObject("SELECT count(*) FROM tourist_places p JOIN districts d ON d.id=p.district_id" + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args); pageArgs.add(size); pageArgs.add((long) page * size);
        List<PlaceSummary> items = jdbc.query("""
                SELECT p.id,p.slug,p.name,d.slug AS district_slug,d.name AS district_name,p.category,p.summary,
                  photo.media_asset_id AS cover_media_id,photo.alt_text AS cover_alt_text,
                  photo.credit_name AS cover_credit_name,photo.source_url AS cover_source_url,
                  photo.license_name AS cover_license_name,photo.license_url AS cover_license_url,
                  p.verification_status,p.is_demo,p.is_hidden_place
                FROM tourist_places p JOIN districts d ON d.id=p.district_id
                LEFT JOIN LATERAL (
                  SELECT pm.media_asset_id,pm.alt_text,pm.credit_name,pm.source_url,pm.license_name,pm.license_url FROM place_media pm
                  JOIN media_assets m ON m.id=pm.media_asset_id
                  WHERE pm.place_id=p.id AND pm.active=true AND (? OR m.publication_state='PUBLIC')
                  ORDER BY pm.display_order LIMIT 1
                ) photo ON true
                %s ORDER BY p.name LIMIT ? OFFSET ?
                """.formatted(where), (rs, row) -> new PlaceSummary(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"),
                rs.getString("district_slug"), rs.getString("district_name"), rs.getString("category"), rs.getString("summary"),
                rs.getObject("cover_media_id", UUID.class), mediaUrl(rs.getObject("cover_media_id", UUID.class)), rs.getString("cover_alt_text"),
                rs.getString("cover_credit_name"), rs.getString("cover_source_url"), rs.getString("cover_license_name"), rs.getString("cover_license_url"),
                rs.getString("verification_status"), rs.getBoolean("is_demo"), rs.getBoolean("is_hidden_place")), prepend(admin, pageArgs).toArray());
        return page(items, page, size, total);
    }

    public PageResponse<PlaceSummary> districtPlaces(String slug, String search, String category, int page, int size, boolean admin) {
        String checked = checkedSlug(slug);
        List<UUID> ids = jdbc.query("SELECT id FROM districts WHERE slug=? AND (? OR (active=true AND publication_state='PUBLISHED'))", (rs, row) -> rs.getObject(1, UUID.class), checked, admin);
        if (ids.isEmpty()) throw notFound("DISTRICT_NOT_FOUND", "The requested district was not found.");
        return places(search, checked, category, page, size, admin, admin ? null : false);
    }

    public PlaceDto place(String slug) { return placeBySlug(slug, false); }
    public PlaceDto adminPlace(UUID id) { return placeById(id); }

    private PlaceDto placeBySlug(String slug, boolean admin) {
        List<PlaceDto> rows = jdbc.query("""
                SELECT p.*,d.slug AS district_slug,d.name AS district_name
                FROM tourist_places p JOIN districts d ON d.id=p.district_id
                WHERE p.slug=? AND (? OR (p.active=true AND p.publication_state='PUBLISHED' AND d.active=true AND d.publication_state='PUBLISHED'))
                """, (rs, row) -> mapPlace(rs, admin), checkedSlug(slug), admin);
        if (rows.isEmpty()) throw notFound("PLACE_NOT_FOUND", "The requested tourist place was not found.");
        return rows.getFirst();
    }

    private PlaceDto placeById(UUID id) {
        List<PlaceDto> rows = jdbc.query("SELECT p.*,d.slug AS district_slug,d.name AS district_name FROM tourist_places p JOIN districts d ON d.id=p.district_id WHERE p.id=?", (rs, row) -> mapPlace(rs, true), id);
        if (rows.isEmpty()) throw notFound("PLACE_NOT_FOUND", "The requested tourist place was not found.");
        return rows.getFirst();
    }

    @Transactional
    public DistrictDto createDistrict(DistrictWrite body, UUID actorId) {
        validateDistrict(body);
        assertMediaAttachable(body.coverMediaId(), actorId);
        try {
            UUID id = jdbc.queryForObject("""
                    INSERT INTO districts(slug,name,introduction,history,famous_things,cultural_highlights,cover_media_id,
                      cover_alt_text,cover_credit_name,cover_source_url,cover_license_name,cover_license_url,source_url,
                      verification_status,publication_state,active,is_demo)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?, ?,false) RETURNING id
                    """, UUID.class, body.slug(), body.name().trim(), clean(body.introduction()), clean(body.history()),
                    clean(body.famousThings()), clean(body.culturalHighlights()), body.coverMediaId(), clean(body.coverAltText()),
                    clean(body.coverCreditName()), safeUrl(body.coverSourceUrl()), clean(body.coverLicenseName()),
                    safeUrl(body.coverLicenseUrl()), safeUrl(body.sourceUrl()), body.verificationStatus(), body.publicationState(), body.active());
            syncMediaVisibility(body.coverMediaId());
            return districtById(id);
        } catch (DuplicateKeyException exception) { throw conflict("DISTRICT_EXISTS", "A district with that name or slug already exists."); }
    }

    @Transactional
    public DistrictDto updateDistrict(UUID id, DistrictWrite body, UUID actorId) {
        validateDistrict(body); districtById(id); assertMediaAttachable(body.coverMediaId(), actorId);
        UUID oldCover = jdbc.queryForObject("SELECT cover_media_id FROM districts WHERE id=?", UUID.class, id);
        try {
            jdbc.update("""
                    UPDATE districts SET slug=?,name=?,introduction=?,history=?,famous_things=?,cultural_highlights=?,cover_media_id=?,
                      cover_alt_text=?,cover_credit_name=?,cover_source_url=?,cover_license_name=?,cover_license_url=?,source_url=?,
                      verification_status=?,publication_state=?,active=?,is_demo=false,updated_at=now() WHERE id=?
                    """, body.slug(), body.name().trim(), clean(body.introduction()), clean(body.history()), clean(body.famousThings()),
                    clean(body.culturalHighlights()), body.coverMediaId(), clean(body.coverAltText()), clean(body.coverCreditName()),
                    safeUrl(body.coverSourceUrl()), clean(body.coverLicenseName()), safeUrl(body.coverLicenseUrl()), safeUrl(body.sourceUrl()),
                    body.verificationStatus(), body.publicationState(), body.active(), id);
        } catch (DuplicateKeyException exception) { throw conflict("DISTRICT_EXISTS", "A district with that name or slug already exists."); }
        syncMediaVisibility(oldCover); syncMediaVisibility(body.coverMediaId());
        return districtById(id);
    }

    @Transactional
    public void deactivateDistrict(UUID id) {
        DistrictDto district = districtById(id);
        List<UUID> assets = jdbc.query("SELECT media_asset_id FROM place_media pm JOIN tourist_places p ON p.id=pm.place_id WHERE p.district_id=?", (rs, row) -> rs.getObject(1, UUID.class), id);
        jdbc.update("UPDATE tourist_places SET active=false,publication_state='DRAFT',updated_at=now() WHERE district_id=?", id);
        jdbc.update("UPDATE districts SET active=false,publication_state='DRAFT',updated_at=now() WHERE id=?", id);
        assets.forEach(this::syncMediaVisibility); syncMediaVisibility(district.coverMediaId());
    }

    @Transactional
    public PlaceDto createPlace(PlaceWrite body, UUID actorId) {
        validatePlace(body); ensureActiveDistrict(body.districtId()); assertPhotoMedia(body.photos(), actorId);
        try {
            UUID id = insertPlace(body, availableSlug(body.slug(), body.name(), null));
            replacePhotos(id, body.photos(), List.of(), actorId);
            return placeById(id);
        } catch (DuplicateKeyException exception) { throw conflict("PLACE_EXISTS", "A tourist place with that slug already exists."); }
    }

    @Transactional
    public PlaceDto updatePlace(UUID id, PlaceWrite body, UUID actorId) {
        validatePlace(body); PlaceDto existing = placeById(id); ensureActiveDistrict(body.districtId()); assertPhotoMedia(body.photos(), actorId);
        String slug = notBlank(body.slug()) ? checkedSlug(body.slug()) : existing.slug();
        List<UUID> oldMedia = jdbc.query("SELECT media_asset_id FROM place_media WHERE place_id=?", (rs, row) -> rs.getObject(1, UUID.class), id);
        try {
            jdbc.update("""
                    UPDATE tourist_places SET district_id=?,slug=?,name=?,category=?,summary=?,description=?,history=?,interesting_facts=?,
                      address=?,latitude=?,longitude=?,coordinate_source_url=?,best_time_to_visit=?,how_to_reach=?,nearby_attractions=?,
                      source_url=?,verification_status=?,publication_state=?,active=?,is_hidden_place=?,is_demo=false,updated_at=now() WHERE id=?
                    """, body.districtId(), slug, body.name().trim(), body.category(), body.summary().trim(), clean(body.description()),
                    clean(body.history()), clean(body.interestingFacts()), clean(body.address()), body.latitude(), body.longitude(),
                    safeUrl(body.coordinateSourceUrl()), clean(body.bestTimeToVisit()), clean(body.howToReach()), clean(body.nearbyAttractions()),
                    safeUrl(body.sourceUrl()), body.verificationStatus(), body.publicationState(), body.active(), Boolean.TRUE.equals(body.hiddenPlace()), id);
        } catch (DuplicateKeyException exception) { throw conflict("PLACE_EXISTS", "A tourist place with that slug already exists."); }
        if (body.photos() != null) replacePhotos(id, body.photos(), oldMedia, actorId);
        syncAll(oldMedia);
        if (body.photos() != null) syncAll(body.photos().stream().map(LocationDtos.PlacePhotoWrite::mediaId).toList());
        return placeById(id);
    }

    @Transactional
    public void deactivatePlace(UUID id) {
        placeById(id);
        List<UUID> assets = jdbc.query("SELECT media_asset_id FROM place_media WHERE place_id=?", (rs, row) -> rs.getObject(1, UUID.class), id);
        jdbc.update("UPDATE tourist_places SET active=false,publication_state='DRAFT',updated_at=now() WHERE id=?", id);
        syncAll(assets);
    }

    private UUID insertPlace(PlaceWrite body, String slug) {
        return jdbc.queryForObject("""
                INSERT INTO tourist_places(district_id,slug,name,category,summary,description,history,interesting_facts,address,
                  latitude,longitude,coordinate_source_url,best_time_to_visit,how_to_reach,nearby_attractions,source_url,
                  verification_status,publication_state,active,is_hidden_place,is_demo)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,false) RETURNING id
                """, UUID.class, body.districtId(), slug, body.name().trim(), body.category(), body.summary().trim(),
                clean(body.description()), clean(body.history()), clean(body.interestingFacts()), clean(body.address()), body.latitude(),
                body.longitude(), safeUrl(body.coordinateSourceUrl()), clean(body.bestTimeToVisit()), clean(body.howToReach()),
                clean(body.nearbyAttractions()), safeUrl(body.sourceUrl()), body.verificationStatus(), body.publicationState(), body.active(), Boolean.TRUE.equals(body.hiddenPlace()));
    }

    private void replacePhotos(UUID placeId, List<LocationDtos.PlacePhotoWrite> photos, List<UUID> oldMedia, UUID actorId) {
        if (photos == null) return;
        jdbc.update("DELETE FROM place_media WHERE place_id=?", placeId);
        Set<UUID> seen = new HashSet<>();
        for (int index = 0; index < photos.size(); index++) {
            LocationDtos.PlacePhotoWrite photo = photos.get(index);
            if (!seen.add(photo.mediaId())) throw invalid("A photo cannot be added more than once.");
            jdbc.update("""
                    INSERT INTO place_media(place_id,media_asset_id,display_order,alt_text,credit_name,source_url,license_name,license_url)
                    VALUES (?,?,?,?,?,?,?,?)
                    """, placeId, photo.mediaId(), index, photo.altText().trim(), clean(photo.creditName()), safeUrl(photo.sourceUrl()),
                    clean(photo.licenseName()), safeUrl(photo.licenseUrl()));
        }
        syncAll(oldMedia);
        photos.forEach(photo -> syncMediaVisibility(photo.mediaId()));
    }

    private void assertPhotoMedia(List<LocationDtos.PlacePhotoWrite> photos, UUID actorId) {
        if (photos == null) return;
        for (LocationDtos.PlacePhotoWrite photo : photos) assertMediaAttachable(photo.mediaId(), actorId);
    }

    private void assertMediaAttachable(UUID mediaId, UUID actorId) {
        if (mediaId == null) return;
        Boolean allowed = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM media_assets WHERE id=? AND media_kind='CONTENT_PHOTO' AND (owner_id=? OR publication_state='PUBLIC'))", Boolean.class, mediaId, actorId);
        if (!Boolean.TRUE.equals(allowed)) throw notFound("MEDIA_NOT_FOUND", "The requested media was not found or cannot be attached.");
    }

    private void syncMediaVisibility(UUID mediaId) {
        if (mediaId == null) return;
        jdbc.update("""
                UPDATE media_assets m SET publication_state=CASE WHEN
                  EXISTS(SELECT 1 FROM districts d WHERE d.cover_media_id=m.id AND d.active=true AND d.publication_state='PUBLISHED')
                  OR EXISTS(SELECT 1 FROM place_media pm JOIN tourist_places p ON p.id=pm.place_id
                    JOIN districts d ON d.id=p.district_id
                    WHERE pm.media_asset_id=m.id AND pm.active=true AND p.active=true AND p.publication_state='PUBLISHED'
                      AND d.active=true AND d.publication_state='PUBLISHED')
                  OR EXISTS(SELECT 1 FROM culture_topics t JOIN culture_categories c ON c.id=t.category_id WHERE t.cover_media_id=m.id AND t.active AND t.publication_state='PUBLISHED' AND c.active)
                  OR EXISTS(SELECT 1 FROM culture_comparisons x LEFT JOIN culture_categories c ON c.id=x.category_id WHERE (x.historical_media_id=m.id OR x.present_media_id=m.id) AND x.active AND x.publication_state='PUBLISHED' AND (c.id IS NULL OR c.active))
                  OR EXISTS(SELECT 1 FROM language_lessons l JOIN languages lang ON lang.id=l.language_id JOIN language_categories c ON c.id=l.category_id WHERE (l.audio_media_id=m.id OR l.cover_media_id=m.id) AND l.active AND l.publication_state='PUBLISHED' AND lang.active AND lang.publication_state='PUBLISHED' AND c.active AND c.publication_state='PUBLISHED')
                  OR EXISTS(SELECT 1 FROM stories s WHERE (s.cover_media_id=m.id OR s.audio_media_id=m.id) AND s.active AND s.publication_state='PUBLISHED')
                  OR EXISTS(SELECT 1 FROM admin_gallery_media g JOIN community_categories c ON c.id=g.category_id WHERE g.media_asset_id=m.id AND g.active AND g.publication_state='PUBLISHED' AND c.active)
                  OR EXISTS(SELECT 1 FROM festivals f WHERE f.cover_media_id=m.id AND f.active AND f.publication_state='PUBLISHED')
                  OR EXISTS(SELECT 1 FROM news_items n WHERE n.cover_media_id=m.id AND n.active AND n.publication_state='PUBLISHED')
                  OR EXISTS(SELECT 1 FROM homepage_hero_slides h WHERE h.media_asset_id=m.id AND h.active)
                  OR EXISTS(SELECT 1 FROM community_submissions cs WHERE (cs.media_asset_id=m.id OR cs.cover_media_asset_id=m.id) AND cs.status='APPROVED' AND cs.is_published)
                  THEN 'PUBLIC' ELSE 'PRIVATE' END
                WHERE m.id=? AND m.media_kind <> 'HERO_DEMO'
                """, mediaId);
    }

    private void validateDistrict(DistrictWrite body) {
        checkedSlug(body.slug()); checkedStatus(body.verificationStatus()); checkedPublication(body.publicationState());
        safeUrl(body.sourceUrl()); safeUrl(body.coverSourceUrl()); safeUrl(body.coverLicenseUrl());
        if ("VERIFIED".equals(body.verificationStatus()) && !notBlank(body.sourceUrl())) throw invalid("A verified district needs a source URL.");
    }

    private void validatePlace(PlaceWrite body) {
        if (notBlank(body.slug())) checkedSlug(body.slug()); checkedCategory(body.category()); checkedStatus(body.verificationStatus()); checkedPublication(body.publicationState());
        if ((body.latitude() == null) != (body.longitude() == null)) throw invalid("Latitude and longitude must both be provided or both be empty.");
        if (body.latitude() != null && (body.latitude().compareTo(java.math.BigDecimal.valueOf(-90)) < 0
                || body.latitude().compareTo(java.math.BigDecimal.valueOf(90)) > 0
                || body.longitude().compareTo(java.math.BigDecimal.valueOf(-180)) < 0
                || body.longitude().compareTo(java.math.BigDecimal.valueOf(180)) > 0)) {
            throw invalid("Coordinates must be within valid latitude and longitude bounds.");
        }
        if (body.latitude() != null && !notBlank(body.coordinateSourceUrl())) throw invalid("Coordinates need a source URL before they can be saved.");
        safeUrl(body.sourceUrl()); safeUrl(body.coordinateSourceUrl());
        if ("VERIFIED".equals(body.verificationStatus()) && !notBlank(body.sourceUrl())) throw invalid("A verified place needs a source URL.");
    }

    private void ensureActiveDistrict(UUID id) {
        Boolean found = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM districts WHERE id=? AND active=true)", Boolean.class, id);
        if (!Boolean.TRUE.equals(found)) throw notFound("DISTRICT_NOT_FOUND", "An active district is required for a tourist place.");
    }

    private PlaceDto mapPlace(ResultSet rs, boolean includePrivatePhotos) throws SQLException {
        UUID id = rs.getObject("id", UUID.class);
        List<PlacePhoto> photos = jdbc.query("""
                SELECT pm.id,pm.media_asset_id,pm.alt_text,pm.credit_name,pm.source_url,pm.license_name,pm.license_url,m.content_type
                FROM place_media pm JOIN media_assets m ON m.id=pm.media_asset_id
                WHERE pm.place_id=? AND pm.active=true AND (? OR m.publication_state='PUBLIC') ORDER BY pm.display_order
                """, (photoRs, row) -> {
                    UUID mediaId = photoRs.getObject("media_asset_id", UUID.class);
                    String contentType = photoRs.getString("content_type");
                    return new PlacePhoto(photoRs.getObject("id", UUID.class), mediaId, mediaUrl(mediaId), photoRs.getString("alt_text"),
                            photoRs.getString("credit_name"), photoRs.getString("source_url"), photoRs.getString("license_name"), photoRs.getString("license_url"),
                            contentType != null && contentType.startsWith("video/") ? "VIDEO" : "PHOTO", contentType);
                }, id, includePrivatePhotos);
        return new PlaceDto(id, rs.getString("slug"), rs.getString("name"), rs.getObject("district_id", UUID.class),
                rs.getString("district_slug"), rs.getString("district_name"), rs.getString("category"), rs.getString("summary"),
                rs.getString("description"), rs.getString("history"), rs.getString("interesting_facts"), rs.getString("address"),
                rs.getBigDecimal("latitude"), rs.getBigDecimal("longitude"), rs.getString("coordinate_source_url"),
                rs.getString("best_time_to_visit"), rs.getString("how_to_reach"), rs.getString("nearby_attractions"),
                rs.getString("source_url"), rs.getString("verification_status"), rs.getBoolean("is_demo"),
                rs.getString("publication_state"), rs.getBoolean("active"), rs.getBoolean("is_hidden_place"), photos);
    }

    private String availableSlug(String requested, String name, UUID excludingId) {
        String base = notBlank(requested) ? checkedSlug(requested) : slugify(name);
        String candidate = base;
        int suffix = 2;
        while (slugExists(candidate, excludingId)) {
            String ending = "-" + suffix++;
            candidate = base.substring(0, Math.min(base.length(), 120 - ending.length())) + ending;
        }
        return candidate;
    }

    private boolean slugExists(String slug, UUID excludingId) {
        Boolean exists = excludingId == null
                ? jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM tourist_places WHERE slug=?)", Boolean.class, slug)
                : jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM tourist_places WHERE slug=? AND id<>?)", Boolean.class, slug, excludingId);
        return Boolean.TRUE.equals(exists);
    }

    private static String slugify(String value) {
        String normalized = Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return normalized.isBlank() ? "place" : normalized.substring(0, Math.min(normalized.length(), 120));
    }

    private DistrictDto mapDistrict(ResultSet rs, int row) throws SQLException {
        UUID mediaId = rs.getObject("cover_media_id", UUID.class);
        return new DistrictDto(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"),
                rs.getString("introduction"), rs.getString("history"), rs.getString("famous_things"), rs.getString("cultural_highlights"),
                mediaId, mediaUrl(mediaId), rs.getString("cover_alt_text"), rs.getString("cover_credit_name"),
                rs.getString("cover_source_url"), rs.getString("cover_license_name"), rs.getString("cover_license_url"),
                rs.getString("source_url"), rs.getString("verification_status"), rs.getBoolean("is_demo"),
                rs.getString("publication_state"), rs.getBoolean("active"), rs.getLong("place_count"));
    }

    private static String mediaUrl(UUID id) { return id == null ? null : "/media/" + id; }
    private static List<Object> prepend(boolean admin, List<Object> args) { List<Object> full = new ArrayList<>(); full.add(admin); full.addAll(args); return full; }
    private static String checkedSlug(String slug) {
        if (slug == null || !slug.matches("[a-z0-9]+(-[a-z0-9]+)*")) throw invalid("Use a lowercase URL slug with hyphens.");
        return slug;
    }
    private static String checkedCategory(String value) {
        String normalized = value == null ? "" : value.toUpperCase(Locale.ROOT);
        if (!CATEGORIES.contains(normalized)) throw invalid("Choose a supported tourist place category.");
        return normalized;
    }
    private static List<String> checkedCategories(String value) {
        return java.util.Arrays.stream(value.split(",", -1))
                .map(String::trim)
                .map(LocationService::checkedCategory)
                .distinct()
                .toList();
    }
    private static String checkedStatus(String value) {
        if (value == null || !VERIFICATION.contains(value)) throw invalid("Choose a supported verification status.");
        return value;
    }
    private static String checkedPublication(String value) {
        if (value == null || !PUBLICATION.contains(value)) throw invalid("Choose a supported publication state.");
        return value;
    }
    private static void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 50) throw invalid("Page must be 0 or greater and size must be between 1 and 50.");
    }
    private static String like(String term) { return "%" + term.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"; }
    private static boolean notBlank(String value) { return value != null && !value.isBlank(); }
    private static String clean(String value) { return value == null ? "" : value.trim(); }
    private static String safeUrl(String value) {
        if (!notBlank(value)) return null;
        try {
            URI uri = URI.create(value.trim());
            if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null) throw invalid("Source links must use HTTP or HTTPS.");
            return uri.toString();
        } catch (IllegalArgumentException exception) { throw invalid("Enter a valid HTTP or HTTPS source URL."); }
    }
    private static <T> PageResponse<T> page(List<T> items, int page, int size, Long total) {
        long count = total == null ? 0 : total;
        return new PageResponse<>(items, page, size, count, (int) Math.ceil(count / (double) size));
    }
    private void syncAll(List<UUID> mediaIds) { mediaIds.stream().filter(java.util.Objects::nonNull).distinct().forEach(this::syncMediaVisibility); }
    private static ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_LOCATION", message); }
    private static ApiException notFound(String code, String message) { return new ApiException(HttpStatus.NOT_FOUND, code, message); }
    private static ApiException conflict(String code, String message) { return new ApiException(HttpStatus.CONFLICT, code, message); }
}
