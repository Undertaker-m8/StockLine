package com.stockline.security.service;

import com.stockline.common.api.ApiException;
import com.stockline.location.service.LocationService;
import com.stockline.security.domain.AppUser;
import com.stockline.security.domain.Role;
import com.stockline.security.repository.AppUserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@Transactional
public class UserService {

    private final AppUserRepository users;
    private final LocationService locations;
    private final PasswordEncoder passwordEncoder;

    UserService(AppUserRepository users, LocationService locations, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.locations = locations;
        this.passwordEncoder = passwordEncoder;
    }

    static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public Page<AppUser> list(Pageable pageable) {
        return users.findAll(pageable);
    }

    public AppUser create(String email, String password, Role role, Long locationId) {
        String normalized = normalize(email);
        if (users.existsByEmail(normalized)) {
            throw ApiException.conflict("EMAIL_TAKEN", "Cet e-mail est déjà utilisé");
        }
        checkLocation(role, locationId);
        return users.save(new AppUser(normalized, passwordEncoder.encode(password), role, locationId));
    }

    /** Null means "leave unchanged". */
    public AppUser update(CurrentUser actor, Long id, Role role, Long locationId, String password, Boolean active) {
        AppUser user = users.findById(id).orElseThrow(() -> ApiException.notFound("Utilisateur", id));
        boolean losesAdmin = (role != null && role != Role.ADMIN) || Boolean.FALSE.equals(active);
        if (actor.id().equals(id) && losesAdmin) {
            throw ApiException.rule("SELF_LOCKOUT", "Vous ne pouvez pas retirer vos propres droits");
        }
        if (role != null || locationId != null) {
            Role newRole = role != null ? role : user.getRole();
            Long newLocation = locationId != null ? locationId : user.getLocationId();
            checkLocation(newRole, newLocation);
            user.assign(newRole, newLocation);
        }
        if (password != null) {
            user.changePassword(passwordEncoder.encode(password));
        }
        if (active != null) {
            user.setActive(active);
        }
        return user;
    }

    private void checkLocation(Role role, Long locationId) {
        if (role == Role.ADMIN) {
            return;
        }
        if (locationId == null) {
            throw ApiException.rule("LOCATION_REQUIRED", "Ce rôle doit être rattaché à un lieu");
        }
        locations.requireActive(locationId);
    }
}
