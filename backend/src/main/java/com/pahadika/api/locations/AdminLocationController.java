package com.pahadika.api.locations;

import com.pahadika.api.locations.LocationDtos.DistrictDto;
import com.pahadika.api.locations.LocationDtos.DistrictWrite;
import com.pahadika.api.locations.LocationDtos.PageResponse;
import com.pahadika.api.locations.LocationDtos.PlaceDto;
import com.pahadika.api.locations.LocationDtos.PlaceSummary;
import com.pahadika.api.locations.LocationDtos.PlaceWrite;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("@permissionAuthorizationService.has('locations.manage')")
public class AdminLocationController {
    private final LocationService locations;
    public AdminLocationController(LocationService locations) { this.locations = locations; }

    @GetMapping("/districts")
    public PageResponse<DistrictDto> districts(@RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return locations.districts(search, page, size, true);
    }

    @GetMapping("/districts/{id}")
    public DistrictDto district(@PathVariable UUID id) { return locations.adminDistrict(id); }

    @PostMapping("/districts")
    public ResponseEntity<DistrictDto> createDistrict(@Valid @RequestBody DistrictWrite body, JwtAuthenticationToken principal) {
        DistrictDto created = locations.createDistrict(body, actor(principal));
        return ResponseEntity.created(URI.create("/api/v1/admin/districts/" + created.id())).body(created);
    }

    @PutMapping("/districts/{id}")
    public DistrictDto updateDistrict(@PathVariable UUID id, @Valid @RequestBody DistrictWrite body, JwtAuthenticationToken principal) {
        return locations.updateDistrict(id, body, actor(principal));
    }

    @DeleteMapping("/districts/{id}")
    public ResponseEntity<Void> deactivateDistrict(@PathVariable UUID id) {
        locations.deactivateDistrict(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/places")
    public PageResponse<PlaceSummary> places(@RequestParam(required = false) String search,
            @RequestParam(required = false) String district, @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean hidden,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return locations.places(search, district, category, page, size, true, hidden);
    }

    @GetMapping("/places/{id}")
    public PlaceDto place(@PathVariable UUID id) { return locations.adminPlace(id); }

    @PostMapping("/places")
    public ResponseEntity<PlaceDto> createPlace(@Valid @RequestBody PlaceWrite body, JwtAuthenticationToken principal) {
        PlaceDto created = locations.createPlace(body, actor(principal));
        return ResponseEntity.status(HttpStatus.CREATED).location(URI.create("/api/v1/admin/places/" + created.id())).body(created);
    }

    @PutMapping("/places/{id}")
    public PlaceDto updatePlace(@PathVariable UUID id, @Valid @RequestBody PlaceWrite body, JwtAuthenticationToken principal) {
        return locations.updatePlace(id, body, actor(principal));
    }

    @DeleteMapping("/places/{id}")
    public ResponseEntity<Void> deactivatePlace(@PathVariable UUID id) {
        locations.deactivatePlace(id);
        return ResponseEntity.noContent().build();
    }

    private static UUID actor(JwtAuthenticationToken principal) { return UUID.fromString(principal.getToken().getSubject()); }
}
