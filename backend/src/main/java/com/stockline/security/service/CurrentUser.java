package com.stockline.security.service;

import com.stockline.common.api.ApiException;
import com.stockline.security.domain.AppUser;
import com.stockline.security.domain.Role;

/** Authenticated user, with the location rules every module relies on. */
public record CurrentUser(Long id, String email, Role role, Long locationId) {

    public static CurrentUser of(AppUser user) {
        return new CurrentUser(user.getId(), user.getEmail(), user.getRole(), user.getLocationId());
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean canAccess(Long location) {
        return isAdmin() || locationId.equals(location);
    }

    /** Refuses any action on a location the user is not attached to. */
    public void requireLocation(Long location) {
        if (!canAccess(location)) {
            throw ApiException.forbidden("Vous n'avez pas accès à ce lieu");
        }
    }

    /**
     * Location filter to apply to a list: an ADMIN may ask for everything (null),
     * the others are limited to their own location.
     */
    public Long scope(Long requestedLocation) {
        if (requestedLocation == null) {
            return locationId;
        }
        requireLocation(requestedLocation);
        return requestedLocation;
    }
}
