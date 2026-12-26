package com.pahadika.api.homepage;

import com.pahadika.api.media.MediaStorage;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DemoHeroSeeder implements ApplicationRunner {
    private final JdbcTemplate jdbc; private final MediaStorage storage; private final ResourceLoader resources; private final boolean enabled;
    private final List<Slide> slides = List.of(
            new Slide("nanda-devi-joshimath.jpg", "The high country", "Where the mountains hold the horizon", "A quiet view toward the high Himalayan range.", "A view of Nanda Devi from Joshimath", "Michael Scalet", "https://commons.wikimedia.org/wiki/File:Nanda_Devi,_from_Joshimath.jpg", "CC BY-SA 2.0", "https://creativecommons.org/licenses/by-sa/2.0/"),
            new Slide("traditional-uttarakhand-home.jpg", "Homes of the hills", "A mountain home, rooted in place", "A traditional home in the Uttarakhand hills.", "Traditional Uttarakhand home", "Shyamal", "https://commons.wikimedia.org/wiki/File:Traditional_Uttarakhand_home.jpg", "CC BY-SA 3.0", "https://creativecommons.org/licenses/by-sa/3.0/"),
            new Slide("badrinath-temple.jpg", "A sacred valley", "Badrinath, between river and snow peaks", "A temple stands beneath the mountain skyline.", "Badrinath temple in Uttarakhand", "Shitha Valsan", "https://commons.wikimedia.org/wiki/File:Badrinath_temple_-_Uttarakhand.jpg", "CC BY-SA 4.0", "https://creativecommons.org/licenses/by-sa/4.0/"),
            new Slide("saraswati-river-mana.jpg", "Water from the heights", "The river near Mana village", "Water moves through a high mountain river valley.", "River landscape near Mana village", "Drashokk", "https://commons.wikimedia.org/wiki/File:Rivers_of_India_01.jpg", "CC BY 4.0", "https://creativecommons.org/licenses/by/4.0/"),
            new Slide("nainital-snow-peaks.jpg", "Winter light", "Snow-clad Himalayan peaks from Nainital", "A clear winter view across the Himalayan peaks.", "Snow covered Himalayan peaks viewed from Nainital", "आशीष भटनागर", "https://commons.wikimedia.org/wiki/File:Snow_clad_Himalayan_peaks_from_Nainital_snow_peak.jpg", "CC BY-SA 3.0", "https://creativecommons.org/licenses/by-sa/3.0/"));
    public DemoHeroSeeder(JdbcTemplate jdbc, MediaStorage storage, ResourceLoader resources,
            @Value("${pahadika.demo.hero-slides-enabled:true}") boolean enabled) {
        this.jdbc = jdbc; this.storage = storage; this.resources = resources; this.enabled = enabled;
    }
    @Override @Transactional
    public void run(ApplicationArguments args) throws Exception {
        if (!enabled || jdbc.queryForObject("SELECT count(*) FROM homepage_hero_slides", Integer.class) > 0) return;
        int order = 1;
        for (Slide slide : slides) {
            Resource resource = resources.getResource("classpath:demo-media/" + slide.file());
            UUID id = UUID.randomUUID(); String key = UUID.randomUUID() + ".jpg";
            try (InputStream stream = resource.getInputStream()) { storage.store(key, stream); }
            byte[] bytes; try (InputStream stream = resource.getInputStream()) { bytes = stream.readAllBytes(); }
            var image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
            String digest = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
            jdbc.update("INSERT INTO media_assets(id,storage_key,original_filename,content_type,byte_size,sha256,media_kind,publication_state,width,height) VALUES (?,?,?,?,?,?,'HERO_DEMO','PUBLIC',?,?)",
                    id, key, slide.file(), "image/jpeg", bytes.length, digest, image.getWidth(), image.getHeight());
            jdbc.update("INSERT INTO homepage_hero_slides(media_asset_id,eyebrow,title,description,alt_text,credit_name,credit_url,license_name,license_url,display_order) VALUES (?,?,?,?,?,?,?,?,?,?)",
                    id, slide.eyebrow(), slide.title(), slide.description(), slide.alt(), slide.photographer(), slide.source(), slide.license(), slide.licenseUrl(), order++);
        }
    }
    private record Slide(String file, String eyebrow, String title, String description, String alt, String photographer,
                         String source, String license, String licenseUrl) { }
}
