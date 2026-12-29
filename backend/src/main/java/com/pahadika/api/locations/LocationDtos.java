package com.pahadika.api.locations;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class LocationDtos {
    private LocationDtos() { }

    public record PageResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages) { }

    public record DistrictDto(UUID id, String slug, String name, String introduction, String history,
            String famousThings, String culturalHighlights, UUID coverMediaId, String coverImageUrl,
            String coverAltText, String coverCreditName, String coverSourceUrl, String coverLicenseName,
            String coverLicenseUrl, String sourceUrl, String verificationStatus, boolean demo,
            String publicationState, boolean active, long placeCount) { }

    public record PlaceSummary(UUID id, String slug, String name, String districtSlug, String districtName,
            String category, String summary, UUID coverMediaId, String coverImageUrl,
            String coverAltText, String coverCreditName, String coverSourceUrl, String coverLicenseName,
            String coverLicenseUrl, String verificationStatus, boolean demo, boolean hiddenPlace) { }

    public record PlacePhoto(UUID id, UUID mediaId, String imageUrl, String altText, String creditName,
            String sourceUrl, String licenseName, String licenseUrl, String mediaType, String contentType) { }

    public record PlaceDto(UUID id, String slug, String name, UUID districtId, String districtSlug,
            String districtName, String category, String summary, String description, String history,
            String interestingFacts, String address, BigDecimal latitude, BigDecimal longitude,
            String coordinateSourceUrl, String bestTimeToVisit, String howToReach, String nearbyAttractions,
            String sourceUrl, String verificationStatus, boolean demo, String publicationState,
            boolean active, boolean hiddenPlace, List<PlacePhoto> photos) { }

    public record PlacePhotoWrite(@NotNull UUID mediaId, @NotBlank @Size(max = 300) String altText,
            @Size(max = 180) String creditName, @Size(max = 800) String sourceUrl,
            @Size(max = 100) String licenseName, @Size(max = 800) String licenseUrl) { }

    public record DistrictWrite(
            @NotBlank @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*", message = "Use a lowercase URL slug with hyphens.")
            @Size(max = 100) String slug,
            @NotBlank @Size(max = 120) String name,
            @Size(max = 5000) String introduction,
            @Size(max = 12000) String history,
            @Size(max = 5000) String famousThings,
            @Size(max = 5000) String culturalHighlights,
            UUID coverMediaId,
            @Size(max = 300) String coverAltText,
            @Size(max = 180) String coverCreditName,
            @Size(max = 800) String coverSourceUrl,
            @Size(max = 100) String coverLicenseName,
            @Size(max = 800) String coverLicenseUrl,
            @Size(max = 800) String sourceUrl,
            @NotBlank @Pattern(regexp = "UNVERIFIED|NEEDS_REVIEW|VERIFIED") String verificationStatus,
            @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState,
            @NotNull Boolean active) { }

    public record PlaceWrite(
            @NotNull UUID districtId,
            @Pattern(regexp = "|[a-z0-9]+(-[a-z0-9]+)*", message = "Use a lowercase URL slug with hyphens.")
            @Size(max = 120) String slug,
            @NotBlank @Size(max = 180) String name,
            @NotBlank @Pattern(regexp = "TEMPLE|LAKE|TREKKING|NATURE|HERITAGE|ADVENTURE|OTHER") String category,
            @NotBlank @Size(max = 500) String summary,
            @Size(max = 12000) String description,
            @Size(max = 12000) String history,
            @Size(max = 8000) String interestingFacts,
            @Size(max = 500) String address,
            @DecimalMin("-90.0") @DecimalMax("90.0") BigDecimal latitude,
            @DecimalMin("-180.0") @DecimalMax("180.0") BigDecimal longitude,
            @Size(max = 800) String coordinateSourceUrl,
            @Size(max = 500) String bestTimeToVisit,
            @Size(max = 8000) String howToReach,
            @Size(max = 5000) String nearbyAttractions,
            @Size(max = 800) String sourceUrl,
            @NotBlank @Pattern(regexp = "UNVERIFIED|NEEDS_REVIEW|VERIFIED") String verificationStatus,
            @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState,
            @NotNull Boolean active,
            Boolean hiddenPlace,
            @Size(max = 10) List<@Valid PlacePhotoWrite> photos) { }
}
