package com.pahadika.api.locations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.pahadika.api.common.api.ApiException;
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

    private static PlaceWrite place(BigDecimal latitude, BigDecimal longitude, String coordinateSource) {
        return new PlaceWrite(UUID.randomUUID(), "test-place", "Test place", "NATURE", "A test summary.", "", "", "", "",
                latitude, longitude, coordinateSource, "", "", "", "", "NEEDS_REVIEW", "DRAFT", true, java.util.List.of());
    }
}
