package com.stockline.security.service;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.stockline.common.api.ApiError;
import com.stockline.security.domain.AppUser;
import com.stockline.security.repository.AppUserRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(SecurityProperties.class)
class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AppUserRepository users, JsonMapper json) {
        return http
                // Stateless API with a bearer token: no cookie, so no CSRF risk.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/login", "/actuator/health/**", "/actuator/info",
                                "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/error").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(authenticationConverter(users)))
                        .authenticationEntryPoint((request, response, e) ->
                                write(json, response, 401, "UNAUTHENTICATED", "Connexion requise")))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((request, response, ex) ->
                                write(json, response, 401, "UNAUTHENTICATED", "Connexion requise"))
                        .accessDeniedHandler((request, response, ex) ->
                                write(json, response, 403, "FORBIDDEN", "Action non autorisée")))
                .build();
    }

    /**
     * The user is read again on each request: a disabled account or a changed role
     * takes effect immediately instead of when the token expires.
     */
    private static Converter<Jwt, AbstractAuthenticationToken> authenticationConverter(AppUserRepository users) {
        return jwt -> {
            AppUser user = users.findById(Long.valueOf(jwt.getSubject()))
                    .filter(AppUser::isActive)
                    .orElseThrow(() -> new InvalidBearerTokenException("Unknown or disabled user"));
            return UsernamePasswordAuthenticationToken.authenticated(CurrentUser.of(user), jwt,
                    List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())));
        };
    }

    private static void write(JsonMapper json, HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(json.writeValueAsString(new ApiError(code, message, Map.of())));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    JwtEncoder jwtEncoder(SecurityProperties properties) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key(properties)));
    }

    @Bean
    JwtDecoder jwtDecoder(SecurityProperties properties) {
        return NimbusJwtDecoder.withSecretKey(key(properties)).macAlgorithm(MacAlgorithm.HS256).build();
    }

    private static SecretKey key(SecurityProperties properties) {
        return new SecretKeySpec(properties.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }
}
