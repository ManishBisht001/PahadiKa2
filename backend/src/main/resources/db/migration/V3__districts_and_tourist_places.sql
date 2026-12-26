CREATE TABLE districts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug VARCHAR(100) NOT NULL,
    name VARCHAR(120) NOT NULL,
    introduction TEXT NOT NULL DEFAULT '',
    history TEXT NOT NULL DEFAULT '',
    famous_things TEXT NOT NULL DEFAULT '',
    cultural_highlights TEXT NOT NULL DEFAULT '',
    cover_media_id UUID REFERENCES media_assets (id) ON DELETE SET NULL,
    cover_alt_text VARCHAR(300),
    cover_credit_name VARCHAR(180),
    cover_source_url VARCHAR(800),
    cover_license_name VARCHAR(100),
    cover_license_url VARCHAR(800),
    source_url VARCHAR(800),
    verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    publication_state VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_districts_slug UNIQUE (slug),
    CONSTRAINT ck_districts_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_districts_verification CHECK (verification_status IN ('UNVERIFIED', 'NEEDS_REVIEW', 'VERIFIED')),
    CONSTRAINT ck_districts_publication CHECK (publication_state IN ('DRAFT', 'PUBLISHED'))
);
CREATE INDEX ix_districts_public_name ON districts (publication_state, active, name);

CREATE TABLE tourist_places (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    district_id UUID NOT NULL REFERENCES districts (id) ON DELETE RESTRICT,
    slug VARCHAR(120) NOT NULL,
    name VARCHAR(180) NOT NULL,
    category VARCHAR(32) NOT NULL,
    summary VARCHAR(500) NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    history TEXT NOT NULL DEFAULT '',
    interesting_facts TEXT NOT NULL DEFAULT '',
    address VARCHAR(500),
    latitude NUMERIC(9,6),
    longitude NUMERIC(9,6),
    coordinate_source_url VARCHAR(800),
    best_time_to_visit VARCHAR(500),
    how_to_reach TEXT,
    nearby_attractions TEXT NOT NULL DEFAULT '',
    source_url VARCHAR(800),
    verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    publication_state VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_tourist_places_slug UNIQUE (slug),
    CONSTRAINT ck_tourist_places_slug CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_tourist_places_category CHECK (category IN ('TEMPLE', 'LAKE', 'TREKKING', 'NATURE', 'HERITAGE', 'ADVENTURE', 'OTHER')),
    CONSTRAINT ck_tourist_places_coordinates_pair CHECK ((latitude IS NULL) = (longitude IS NULL)),
    CONSTRAINT ck_tourist_places_latitude CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_tourist_places_longitude CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180),
    CONSTRAINT ck_tourist_places_coordinate_source CHECK (latitude IS NULL OR coordinate_source_url IS NOT NULL),
    CONSTRAINT ck_tourist_places_verification CHECK (verification_status IN ('UNVERIFIED', 'NEEDS_REVIEW', 'VERIFIED')),
    CONSTRAINT ck_tourist_places_publication CHECK (publication_state IN ('DRAFT', 'PUBLISHED'))
);
CREATE INDEX ix_tourist_places_district_public ON tourist_places (district_id, publication_state, active, name);
CREATE INDEX ix_tourist_places_category_public ON tourist_places (category, publication_state, active);

CREATE TABLE place_media (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    place_id UUID NOT NULL REFERENCES tourist_places (id) ON DELETE CASCADE,
    media_asset_id UUID NOT NULL REFERENCES media_assets (id) ON DELETE RESTRICT,
    display_order INTEGER NOT NULL DEFAULT 0,
    alt_text VARCHAR(300) NOT NULL,
    credit_name VARCHAR(180),
    source_url VARCHAR(800),
    license_name VARCHAR(100),
    license_url VARCHAR(800),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_place_media_order UNIQUE (place_id, display_order),
    CONSTRAINT ck_place_media_order CHECK (display_order >= 0)
);
CREATE INDEX ix_place_media_active_order ON place_media (place_id, active, display_order);
CREATE INDEX ix_place_media_asset ON place_media (media_asset_id);

CREATE TABLE app_seed_markers (
    marker VARCHAR(100) PRIMARY KEY,
    applied_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO permissions (code, description)
VALUES ('locations.manage', 'Create and manage district and tourist place content.')
ON CONFLICT (code) DO NOTHING;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r CROSS JOIN permissions p
WHERE r.code IN ('ADMIN', 'SUPER_ADMIN') AND p.code = 'locations.manage'
ON CONFLICT DO NOTHING;

INSERT INTO districts (slug, name, introduction, history, famous_things, cultural_highlights, source_url,
                       verification_status, is_demo, publication_state)
VALUES
('almora', 'Almora', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Jageshwar. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://www.uttarakhandtourism.gov.in/destination/jageshwar', 'NEEDS_REVIEW', true, 'PUBLISHED'),
('bageshwar', 'Bageshwar', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Baijnath. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://www.uttarakhandtourism.gov.in/destination/baijnath', 'NEEDS_REVIEW', true, 'PUBLISHED'),
('chamoli', 'Chamoli', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Valley of Flowers. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://www.uttarakhandtourism.gov.in/destination/valley-of-flowers', 'NEEDS_REVIEW', true, 'PUBLISHED'),
('champawat', 'Champawat', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Pancheshwar. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://champawat.nic.in/tourist-place/pancheshwar/', 'NEEDS_REVIEW', true, 'PUBLISHED'),
('dehradun', 'Dehradun', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Robber’s Cave. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://dehradun.nic.in/tourist-place/robbers-cave/', 'NEEDS_REVIEW', true, 'PUBLISHED'),
('haridwar', 'Haridwar', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Har Ki Pauri. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://www.uttarakhandtourism.gov.in/destination/haridwar', 'NEEDS_REVIEW', true, 'PUBLISHED'),
('nainital', 'Nainital', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Naini Lake. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://www.uttarakhandtourism.gov.in/destination/nainital', 'NEEDS_REVIEW', true, 'PUBLISHED'),
('pauri-garhwal', 'Pauri Garhwal', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Khirsu. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://pauri.nic.in/natural-paradise/', 'NEEDS_REVIEW', true, 'PUBLISHED'),
('pithoragarh', 'Pithoragarh', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Pithoragarh Fort. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://pithoragarh.nic.in/tourist-place/london-fort/', 'NEEDS_REVIEW', true, 'PUBLISHED'),
('rudraprayag', 'Rudraprayag', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Kedarnath. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://www.uttarakhandtourism.gov.in/destination/kedarnath', 'NEEDS_REVIEW', true, 'PUBLISHED'),
('tehri-garhwal', 'Tehri Garhwal', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Dhanaulti. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://tehri.nic.in/tourist-places/', 'NEEDS_REVIEW', true, 'PUBLISHED'),
('udham-singh-nagar', 'Udham Singh Nagar', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Nanakmatta Sahib. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://www.uttarakhandtourism.gov.in/destination/nanakmatta', 'NEEDS_REVIEW', true, 'PUBLISHED'),
('uttarkashi', 'Uttarkashi', 'Sample district profile. Local context and community-led notes are awaiting review.', 'Historical summary awaiting verification from district and archival sources.', 'Featured demo record: Gangotri. Other specialties are awaiting local review.', 'Cultural highlights are awaiting review with local contributors.', 'https://www.uttarakhandtourism.gov.in/destination/gangotri', 'NEEDS_REVIEW', true, 'PUBLISHED');

INSERT INTO tourist_places (district_id, slug, name, category, summary, description, history, source_url,
                            coordinate_source_url, latitude, longitude, verification_status, is_demo, publication_state)
SELECT d.id, v.slug, v.name, v.category, v.summary, v.description, v.history, v.source_url,
       v.coordinate_source_url, v.latitude, v.longitude, 'NEEDS_REVIEW', true, 'PUBLISHED'
FROM (VALUES
 ('almora', 'jageshwar', 'Jageshwar', 'HERITAGE', 'A temple destination listed by Uttarakhand Tourism in Almora.', 'The state tourism board describes Jageshwar as a temple complex in Almora. Its detailed history and visitor guidance are marked for local editorial review.', 'Historical notes await further editorial review.', 'https://www.uttarakhandtourism.gov.in/destination/jageshwar', NULL, NULL::NUMERIC, NULL::NUMERIC),
 ('bageshwar', 'baijnath', 'Baijnath', 'TEMPLE', 'A temple destination listed by Uttarakhand Tourism in Bageshwar district.', 'The state tourism board lists Baijnath as a temple destination. Coordinate values use the National Monuments Authority record; current visit guidance remains unverified.', 'Historical notes await further editorial review.', 'https://www.uttarakhandtourism.gov.in/destination/baijnath', 'https://nma.gov.in/showfile.php?lang=1&level=2&lid=2026&ls_id=1636&nma_type=0', 29.907083::NUMERIC, 79.615278::NUMERIC),
 ('chamoli', 'valley-of-flowers', 'Valley of Flowers', 'NATURE', 'A national park destination listed for Chamoli by Uttarakhand Tourism.', 'The state tourism board identifies Valley of Flowers National Park in Chamoli. Access and seasonal information are left for current verification.', 'Historical notes await further editorial review.', 'https://www.uttarakhandtourism.gov.in/destination/valley-of-flowers', NULL, NULL::NUMERIC, NULL::NUMERIC),
 ('champawat', 'pancheshwar', 'Pancheshwar', 'TEMPLE', 'A temple and river-confluence destination listed by Champawat district.', 'The Champawat district site describes Pancheshwar at the Kali and Saryu confluence. Visitor access and seasonal information need current local review.', 'Historical notes await further editorial review.', 'https://champawat.nic.in/tourist-place/pancheshwar/', NULL, NULL::NUMERIC, NULL::NUMERIC),
 ('dehradun', 'robbers-cave', 'Robber’s Cave (Guchhupani)', 'NATURE', 'A natural destination listed by Dehradun district and Incredible India.', 'Dehradun district and Incredible India list Robber’s Cave as a natural visitor destination. Current access details are not yet verified in this demo record.', 'Historical notes await further editorial review.', 'https://dehradun.nic.in/tourist-place/robbers-cave/', NULL, NULL::NUMERIC, NULL::NUMERIC),
 ('haridwar', 'har-ki-pauri', 'Har Ki Pauri', 'HERITAGE', 'A pilgrimage site listed by Uttarakhand Tourism in Haridwar.', 'The state tourism board lists Har Ki Pauri among Haridwar’s pilgrimage sites. This demo record leaves historical details and visitor guidance for review.', 'Historical notes await further editorial review.', 'https://www.uttarakhandtourism.gov.in/destination/haridwar', NULL, NULL::NUMERIC, NULL::NUMERIC),
 ('nainital', 'naini-lake', 'Naini Lake', 'LAKE', 'A lake and town attraction listed by Uttarakhand Tourism.', 'The state tourism board lists Naini Lake as an attraction in Nainital. Current activity details and location coordinates are not yet verified in this record.', 'Historical notes await further editorial review.', 'https://www.uttarakhandtourism.gov.in/destination/nainital', NULL, NULL::NUMERIC, NULL::NUMERIC),
 ('pauri-garhwal', 'khirsu', 'Khirsu', 'NATURE', 'A nature destination listed by Pauri Garhwal district.', 'Pauri Garhwal district lists Khirsu among its natural destinations. Travel details and local cultural context are awaiting review.', 'Historical notes await further editorial review.', 'https://pauri.nic.in/natural-paradise/', NULL, NULL::NUMERIC, NULL::NUMERIC),
 ('pithoragarh', 'pithoragarh-fort', 'Pithoragarh Fort', 'HERITAGE', 'A historic place listed by Pithoragarh district.', 'Pithoragarh district lists the fort on a hill on the town outskirts. The page’s current name is London Fort; the district’s place text identifies the Pithoragarh fort.', 'Historical notes await further editorial review.', 'https://pithoragarh.nic.in/tourist-place/london-fort/', NULL, NULL::NUMERIC, NULL::NUMERIC),
 ('rudraprayag', 'kedarnath', 'Kedarnath', 'TEMPLE', 'A high Himalayan temple destination listed by Uttarakhand Tourism for Rudraprayag.', 'The state tourism board lists Kedarnath in Rudraprayag district. Route conditions and seasonal access can change and are not asserted by this demo entry.', 'Historical notes await further editorial review.', 'https://www.uttarakhandtourism.gov.in/destination/kedarnath', NULL, NULL::NUMERIC, NULL::NUMERIC),
 ('tehri-garhwal', 'dhanaulti', 'Dhanaulti', 'NATURE', 'A destination listed by Tehri Garhwal district tourism.', 'Tehri Garhwal district lists Dhanaulti among its tourist places. Current travel information is awaiting verification.', 'Historical notes await further editorial review.', 'https://tehri.nic.in/tourist-places/', NULL, NULL::NUMERIC, NULL::NUMERIC),
 ('udham-singh-nagar', 'nanakmatta-sahib', 'Nanakmatta Sahib', 'HERITAGE', 'A Sikh shrine destination listed by Uttarakhand Tourism in Udham Singh Nagar.', 'The state tourism board places Nanakmatta in Udham Singh Nagar and lists its Sikh shrine. Religious and historical context is marked for local editorial review.', 'Historical notes await further editorial review.', 'https://www.uttarakhandtourism.gov.in/destination/nanakmatta', NULL, NULL::NUMERIC, NULL::NUMERIC),
 ('uttarkashi', 'gangotri', 'Gangotri', 'TEMPLE', 'A pilgrimage destination listed by Uttarakhand Tourism in Uttarkashi.', 'The state tourism board lists Gangotri in Uttarkashi. Route conditions and seasonal access can change and are not asserted by this demo entry.', 'Historical notes await further editorial review.', 'https://www.uttarakhandtourism.gov.in/destination/gangotri', NULL, NULL::NUMERIC, NULL::NUMERIC)
) AS v(district_slug, slug, name, category, summary, description, history, source_url, coordinate_source_url, latitude, longitude)
JOIN districts d ON d.slug = v.district_slug;
