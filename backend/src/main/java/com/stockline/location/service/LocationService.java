package com.stockline.location.service;

import com.stockline.common.api.ApiException;
import com.stockline.location.domain.Location;
import com.stockline.location.domain.LocationType;
import com.stockline.location.repository.LocationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class LocationService {

    private final LocationRepository locations;

    LocationService(LocationRepository locations) {
        this.locations = locations;
    }

    @Transactional(readOnly = true)
    public Page<Location> list(Pageable pageable) {
        return locations.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public List<Location> listActive() {
        return locations.findByActiveTrueOrderByCode();
    }

    @Transactional(readOnly = true)
    public Location get(Long id) {
        return locations.findById(id).orElseThrow(() -> ApiException.notFound("Lieu", id));
    }

    /** New operations are refused on a closed location. */
    @Transactional(readOnly = true)
    public Location requireActive(Long id) {
        Location location = get(id);
        if (!location.isActive()) {
            throw ApiException.rule("LOCATION_INACTIVE", "Ce lieu est désactivé");
        }
        return location;
    }

    public Location create(String code, String name, LocationType type, String address) {
        String normalized = code.strip().toUpperCase(Locale.ROOT);
        if (locations.existsByCode(normalized)) {
            throw ApiException.conflict("CODE_TAKEN", "Ce code de lieu existe déjà");
        }
        return locations.save(new Location(normalized, name.strip(), type, address));
    }

    /** Null means "leave unchanged". */
    public Location update(Long id, String name, String address, Boolean active) {
        Location location = get(id);
        if (name != null) {
            location.setName(name.strip());
        }
        if (address != null) {
            location.setAddress(address);
        }
        if (active != null) {
            location.setActive(active);
        }
        return location;
    }
}
