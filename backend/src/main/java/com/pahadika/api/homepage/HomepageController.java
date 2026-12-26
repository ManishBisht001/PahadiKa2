package com.pahadika.api.homepage;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/homepage")
public class HomepageController {
    private final JdbcTemplate jdbc;
    public HomepageController(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    @GetMapping("/hero-slides")
    public List<HeroSlide> heroSlides() {
        return jdbc.query("SELECT h.id,h.eyebrow,h.title,h.description,h.alt_text,h.credit_name,h.credit_url,h.license_name,h.license_url,h.media_asset_id FROM homepage_hero_slides h JOIN media_assets m ON m.id=h.media_asset_id WHERE h.active=true AND m.publication_state='PUBLIC' ORDER BY h.display_order",
                (rs, n) -> new HeroSlide(rs.getObject("id", UUID.class), rs.getString("eyebrow"), rs.getString("title"), rs.getString("description"), rs.getString("alt_text"), rs.getString("credit_name"), rs.getString("credit_url"), rs.getString("license_name"), rs.getString("license_url"), "/media/" + rs.getObject("media_asset_id", UUID.class)));
    }
    public record HeroSlide(UUID id, String eyebrow, String title, String description, String alt, String photographer,
                            String sourceUrl, String license, String licenseUrl, String imageUrl) { }
}
