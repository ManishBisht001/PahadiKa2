package com.pahadika.api.locations;

import com.pahadika.api.media.MediaStorage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class LocationDemoSeeder implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final MediaStorage storage;
    private final ResourceLoader resources;
    private final boolean enabled;
    private final List<DemoImage> images = List.of(
            new DemoImage("nanda-devi-joshimath.jpg", "Michael Scalet", "https://commons.wikimedia.org/wiki/File:Nanda_Devi,_from_Joshimath.jpg", "CC BY-SA 2.0", "https://creativecommons.org/licenses/by-sa/2.0/"),
            new DemoImage("traditional-uttarakhand-home.jpg", "Shyamal", "https://commons.wikimedia.org/wiki/File:Traditional_Uttarakhand_home.jpg", "CC BY-SA 3.0", "https://creativecommons.org/licenses/by-sa/3.0/"),
            new DemoImage("badrinath-temple.jpg", "Shitha Valsan", "https://commons.wikimedia.org/wiki/File:Badrinath_temple_-_Uttarakhand.jpg", "CC BY-SA 4.0", "https://creativecommons.org/licenses/by-sa/4.0/"),
            new DemoImage("saraswati-river-mana.jpg", "Drashokk", "https://commons.wikimedia.org/wiki/File:Rivers_of_India_01.jpg", "CC BY 4.0", "https://creativecommons.org/licenses/by/4.0/"),
            new DemoImage("nainital-snow-peaks.jpg", "आशीष भटनागर", "https://commons.wikimedia.org/wiki/File:Snow_clad_Himalayan_peaks_from_Nainital_snow_peak.jpg", "CC BY-SA 3.0", "https://creativecommons.org/licenses/by-sa/3.0/"));

    public LocationDemoSeeder(JdbcTemplate jdbc, MediaStorage storage, ResourceLoader resources,
            @Value("${pahadika.demo.locations-enabled:true}") boolean enabled) {
        this.jdbc = jdbc; this.storage = storage; this.resources = resources; this.enabled = enabled;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (!enabled || jdbc.queryForObject("SELECT count(*) FROM districts", Integer.class) == 0
                || jdbc.queryForObject("SELECT count(*) FROM app_seed_markers WHERE marker='location-demo-media-v1'", Integer.class) > 0) return;
        List<UUID> mediaIds = images.stream().map(this::ensureMedia).toList();
        List<String> districtSlugs = List.of("almora", "bageshwar", "chamoli", "champawat", "dehradun", "haridwar", "nainital",
                "pauri-garhwal", "pithoragarh", "rudraprayag", "tehri-garhwal", "udham-singh-nagar", "uttarkashi");
        for (int index = 0; index < districtSlugs.size(); index++) {
            DemoImage image = images.get(index % images.size());
            UUID mediaId = mediaIds.get(index % mediaIds.size());
            jdbc.update("""
                    UPDATE districts SET cover_media_id=?,cover_alt_text=?,cover_credit_name=?,cover_source_url=?,
                      cover_license_name=?,cover_license_url=?,updated_at=now()
                    WHERE slug=? AND cover_media_id IS NULL
                    """, mediaId, "Temporary Uttarakhand demo photograph; not a verified district-specific view.",
                    image.creditName(), image.sourceUrl(), image.licenseName(), image.licenseUrl(), districtSlugs.get(index));
        }
        List<PlaceSeed> places = jdbc.query("SELECT id,name FROM tourist_places WHERE is_demo=true ORDER BY slug",
                (rs, row) -> new PlaceSeed(rs.getObject("id", UUID.class), rs.getString("name")));
        for (PlaceSeed place : places) {
            Integer existing = jdbc.queryForObject("SELECT count(*) FROM place_media WHERE place_id=?", Integer.class, place.id());
            if (existing != null && existing > 0) continue;
            for (int position = 0; position < 2; position++) {
                int imageIndex = (places.indexOf(place) + position * 2) % images.size();
                DemoImage image = images.get(imageIndex);
                jdbc.update("""
                        INSERT INTO place_media(place_id,media_asset_id,display_order,alt_text,credit_name,source_url,license_name,license_url)
                        VALUES (?,?,?,?,?,?,?,?)
                        """, place.id(), mediaIds.get(imageIndex), position,
                        "Temporary general Uttarakhand demo image; not a verified photograph of " + place.name() + ".",
                        image.creditName(), image.sourceUrl(), image.licenseName(), image.licenseUrl());
            }
        }
        jdbc.update("INSERT INTO app_seed_markers(marker) VALUES ('location-demo-media-v1') ON CONFLICT DO NOTHING");
    }

    private UUID ensureMedia(DemoImage image) {
        String filename = "location-demo-" + image.file();
        List<UUID> existing = jdbc.query("SELECT id FROM media_assets WHERE original_filename=? AND media_kind='CONTENT_PHOTO' AND publication_state='PUBLIC'",
                (rs, row) -> rs.getObject(1, UUID.class), filename);
        if (!existing.isEmpty()) return existing.getFirst();
        Resource resource = resources.getResource("classpath:demo-media/" + image.file());
        try {
            byte[] bytes;
            try (var input = resource.getInputStream()) { bytes = input.readAllBytes(); }
            var decoded = ImageIO.read(new ByteArrayInputStream(bytes));
            if (decoded == null) throw new IOException("Demo location image could not be decoded: " + image.file());
            String key = UUID.randomUUID() + ".jpg";
            UUID id = UUID.randomUUID();
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            storage.store(key, new ByteArrayInputStream(bytes));
            try {
                jdbc.update("""
                        INSERT INTO media_assets(id,storage_key,original_filename,content_type,byte_size,sha256,media_kind,publication_state,width,height)
                        VALUES (?,?,?,'image/jpeg',?,?,'CONTENT_PHOTO','PUBLIC',?,?)
                        """, id, key, filename, bytes.length, digest, decoded.getWidth(), decoded.getHeight());
            } catch (RuntimeException exception) {
                try { storage.delete(key); } catch (IOException cleanup) { exception.addSuppressed(cleanup); }
                throw exception;
            }
            return id;
        } catch (IOException | java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Could not seed demo location photography", exception);
        }
    }

    private record DemoImage(String file, String creditName, String sourceUrl, String licenseName, String licenseUrl) { }
    private record PlaceSeed(UUID id, String name) { }
}
