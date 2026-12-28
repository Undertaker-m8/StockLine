package com.stockline.security.service;

import com.stockline.common.api.ApiException;
import com.stockline.security.domain.AppUser;
import com.stockline.security.repository.AppUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final SecurityProperties properties;
    private final String unknownUserHash;

    AuthService(AppUserRepository users, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
                SecurityProperties properties) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.unknownUserHash = passwordEncoder.encode("unknown-user");
    }

    public record Session(String token, Instant expiresAt, CurrentUser user) {
    }

    public Session login(String email, String password) {
        Optional<AppUser> user = users.findByEmail(UserService.normalize(email)).filter(AppUser::isActive);
        // The hash is always checked, so response time does not reveal which e-mails exist.
        boolean matches = passwordEncoder.matches(password,
                user.map(AppUser::getPasswordHash).orElse(unknownUserHash));
        if (user.isEmpty() || !matches) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS",
                    "E-mail ou mot de passe incorrect", Map.of());
        }
        Instant now = Instant.now();
        Instant expiresAt = now.plus(properties.tokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.get().getId().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new Session(token, expiresAt, CurrentUser.of(user.get()));
    }
}
