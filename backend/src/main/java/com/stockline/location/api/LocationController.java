package com.stockline.location.api;

import com.stockline.common.api.PageResponse;
import com.stockline.location.domain.Location;
import com.stockline.location.domain.LocationType;
import com.stockline.location.service.LocationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/locations")
class LocationController {

    private final LocationService locations;

    LocationController(LocationService locations) {
        this.locations = locations;
    }

    record LocationResponse(Long id, String code, String name, LocationType type, String address, boolean active) {
        static LocationResponse of(Location l) {
            return new LocationResponse(l.getId(), l.getCode(), l.getName(), l.getType(), l.getAddress(), l.isActive());
        }
    }

    record CreateLocationRequest(@NotBlank @Size(max = 50) String code,
                                 @NotBlank @Size(max = 150) String name,
                                 @NotNull LocationType type,
                                 @Size(max = 500) String address) {
    }

    record UpdateLocationRequest(@Size(max = 150) @Pattern(regexp = ".*\\S.*") String name,
                                 @Size(max = 500) String address, Boolean active) {
    }

    @GetMapping
    PageResponse<LocationResponse> list(@PageableDefault(size = 100, sort = "code") Pageable pageable) {
        return PageResponse.of(locations.list(pageable).map(LocationResponse::of));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    LocationResponse create(@Valid @RequestBody CreateLocationRequest r) {
        return LocationResponse.of(locations.create(r.code(), r.name(), r.type(), r.address()));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    LocationResponse update(@PathVariable Long id, @Valid @RequestBody UpdateLocationRequest r) {
        return LocationResponse.of(locations.update(id, r.name(), r.address(), r.active()));
    }
}
