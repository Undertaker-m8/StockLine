package com.stockline.security.service;

import com.stockline.security.domain.Role;
import com.stockline.security.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Gives a brand new installation its first account. */
@Component
class BootstrapAdmin implements ApplicationRunner {

    private final AppUserRepository users;
    private final UserService userService;
    private final String email;
    private final String password;

    BootstrapAdmin(AppUserRepository users, UserService userService,
                   @Value("${stockline.bootstrap-admin.email}") String email,
                   @Value("${stockline.bootstrap-admin.password}") String password) {
        this.users = users;
        this.userService = userService;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!email.isBlank() && !password.isBlank() && users.count() == 0) {
            userService.create(email, password, Role.ADMIN, null);
        }
    }
}
