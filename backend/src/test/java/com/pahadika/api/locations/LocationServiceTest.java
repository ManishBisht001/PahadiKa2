package com.pahadika.api.locations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;

import com.pahadika.api.common.api.ApiException;
import com.pahadika.api.locations.LocationDtos.PlacePhotoWrite;
import com.pahadika.api.locations.LocationDtos.PlaceWrite;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

class LocationServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final LocationService locations = new LocationService(jdbc);

    @Test
    void rejectsOneSidedCoordinatesBeforeDatabaseAccess() {
        ApiException error = assertThrows(ApiException.class, () -> locations.createPlace(
                place(BigDecimal.valueOf(30), null, null), UUID.randomUUID()));

        assertEquals(HttpStatus.BAD_REQUEST, error.status());
        assertEquals("INVALID_LOCATION", error.code());
        verifyNoInteractions(jdbc);
    }

    @Test
    void rejectsCoordinatesWithoutTheirSource() {
        ApiException error = assertThrows(ApiException.class, () -> locations.createPlace(
                place(BigDecimal.valueOf(30), BigDecimal.valueOf(79), null), UUID.randomUUID()));

        assertEquals(HttpStatus.BAD_REQUEST, error.status());
        verifyNoInteractions(jdbc);
    }

    @Test
    void rejectsCoordinatesOutsideGeographicBounds() {
        ApiException error = assertThrows(ApiException.class, () -> locations.createPlace(
                place(BigDecimal.valueOf(91), BigDecimal.valueOf(79), "https://example.test/map"), UUID.randomUUID()));

        assertEquals(HttpStatus.BAD_REQUEST, error.status());
        verifyNoInteractions(jdbc);
    }

    @Test
    void rejectsNonHttpCoordinateSources() {
        ApiException error = assertThrows(ApiException.class, () -> locations.createPlace(
                place(BigDecimal.valueOf(30), BigDecimal.valueOf(79), "javascript:alert(1)"), UUID.randomUUID()));

        assertEquals(HttpStatus.BAD_REQUEST, error.status());
        verifyNoInteractions(jdbc);
    }

    @Test
    void adminPlaceCannotAttachMediaThatIsNotAnAdminContentPhoto() {
        UUID districtId = UUID.randomUUID(), mediaId = UUID.randomUUID(), actorId = UUID.randomUUID();
        when(jdbc.queryForObject(contains("FROM districts WHERE id=?"), eq(Boolean.class), eq(districtId))).thenReturn(true);
        when(jdbc.queryForObject(contains("media_kind='CONTENT_PHOTO'"), eq(Boolean.class), eq(mediaId), eq(actorId))).thenReturn(false);
        PlaceWrite original = place(null, null, null);
        PlaceWrite withPendingCommunityMedia = new PlaceWrite(districtId, original.slug(), original.name(), original.category(), original.summary(),
                original.description(), original.history(), original.interestingFacts(), original.address(), original.latitude(), original.longitude(),
                original.coordinateSourceUrl(), original.bestTimeToVisit(), original.howToReach(), original.nearbyAttractions(), original.sourceUrl(),
                original.verificationStatus(), original.publicationState(), original.active(), original.hiddenPlace(),
                java.util.List.of(new PlacePhotoWrite(mediaId, "Photo", "", "", "", "")));

        ApiException error = assertThrows(ApiException.class, () -> locations.createPlace(withPendingCommunityMedia, actorId));

        assertEquals(HttpStatus.NOT_FOUND, error.status());
        assertEquals("MEDIA_NOT_FOUND", error.code());
    }

    private static PlaceWrite place(BigDecimal latitude, BigDecimal longitude, String coordinateSource) {
        return new PlaceWrite(UUID.randomUUID(), "test-place", "Test place", "NATURE", "A test summary.", "", "", "", "",
                latitude, longitude, coordinateSource, "", "", "", "", "NEEDS_REVIEW", "DRAFT", true, false, java.util.List.of());
    }
}
