package com.pahadika.api.locations;

import com.pahadika.api.locations.LocationDtos.DistrictDto;
import com.pahadika.api.locations.LocationDtos.PageResponse;
import com.pahadika.api.locations.LocationDtos.PlaceDto;
import com.pahadika.api.locations.LocationDtos.PlaceSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class LocationController {
    private final LocationService locations;
    public LocationController(LocationService locations) { this.locations = locations; }

    @GetMapping("/districts")
    public PageResponse<DistrictDto> districts(@RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return locations.districts(search, page, size, false);
    }

    @GetMapping("/districts/{slug}")
    public DistrictDto district(@PathVariable String slug) { return locations.district(slug); }

    @GetMapping("/districts/{slug}/places")
    public PageResponse<PlaceSummary> districtPlaces(@PathVariable String slug,
            @RequestParam(required = false) String search, @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return locations.districtPlaces(slug, search, category, page, size, false);
    }

    @GetMapping("/places")
    public PageResponse<PlaceSummary> places(@RequestParam(required = false) String search,
            @RequestParam(required = false) String district, @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "false") Boolean hidden,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return locations.places(search, district, category, page, size, false, hidden);
    }

    @GetMapping("/places/{slug}")
    public PlaceDto place(@PathVariable String slug) { return locations.place(slug); }
}
