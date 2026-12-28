package com.stockline.security.api;

import com.stockline.common.api.PageResponse;
import com.stockline.security.domain.AppUser;
import com.stockline.security.domain.Role;
import com.stockline.security.service.CurrentUser;
import com.stockline.security.service.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
class UserController {

    private final UserService users;

    UserController(UserService users) {
        this.users = users;
    }

    record UserResponse(Long id, String email, Role role, Long locationId, boolean active) {
        static UserResponse of(AppUser u) {
            return new UserResponse(u.getId(), u.getEmail(), u.getRole(), u.getLocationId(), u.isActive());
        }
    }

    record CreateUserRequest(@NotBlank @Email @Size(max = 255) String email,
                             @NotBlank @Size(min = 8, max = 72) String password,
                             @NotNull Role role,
                             Long locationId) {
    }

    record UpdateUserRequest(Role role, Long locationId, @Size(min = 8, max = 72) String password, Boolean active) {
    }

    @GetMapping
    PageResponse<UserResponse> list(@PageableDefault(size = 20, sort = "email") Pageable pageable) {
        return PageResponse.of(users.list(pageable).map(UserResponse::of));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    UserResponse create(@Valid @RequestBody CreateUserRequest r) {
        return UserResponse.of(users.create(r.email(), r.password(), r.role(), r.locationId()));
    }

    @PatchMapping("/{id}")
    UserResponse update(@AuthenticationPrincipal CurrentUser actor, @PathVariable Long id,
                        @Valid @RequestBody UpdateUserRequest r) {
        return UserResponse.of(users.update(actor, id, r.role(), r.locationId(), r.password(), r.active()));
    }
}
