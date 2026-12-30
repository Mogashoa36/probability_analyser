package com.betanalyzer.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

import static org.springframework.security.web.util.matcher.AntPathRequestMatcher.antMatcher;

/**
 * Access control for the API.
 *
 * <p>Reading data and analysing a slip stay public. Everything that changes
 * stored data or talks to an external provider (fixture sync, team and result
 * edits, eSoccer imports), the H2 console and the operational Actuator
 * endpoints need the administrator account.
 *
 * <p>The administrator is configured with {@code app.security.admin-username}
 * and {@code app.security.admin-password} (environment variables
 * {@code APP_ADMIN_USERNAME} and {@code APP_ADMIN_PASSWORD}). With no password
 * set, no administrator exists and those endpoints are simply closed. Clients
 * authenticate with HTTP Basic; the API is stateless, so there is no session
 * cookie and no CSRF exposure.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(Customizer.withDefaults())
                // The H2 console renders in a frame served by this application.
                .headers(h -> h.frameOptions(f -> f.sameOrigin()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(antMatcher(HttpMethod.OPTIONS, "/**")).permitAll()
                        .requestMatchers(antMatcher("/actuator/health"), antMatcher("/actuator/health/**"), antMatcher("/actuator/info")).permitAll()
                        .requestMatchers(antMatcher("/actuator/**"), antMatcher("/h2-console/**")).hasRole("ADMIN")
                        // Read-only data and the two analysis calls that store nothing the caller can reuse.
                        .requestMatchers(antMatcher(HttpMethod.GET, "/api/**")).permitAll()
                        .requestMatchers(antMatcher(HttpMethod.POST, "/api/slips/analyze"), antMatcher(HttpMethod.POST, "/api/recommendations/from-list")).permitAll()
                        // Sync, imports, team and result writes, and anything not listed above.
                        .requestMatchers(antMatcher("/api/**")).hasRole("ADMIN")
                        .anyRequest().permitAll())
                .build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(
            PasswordEncoder encoder,
            @Value("${app.security.admin-username:admin}") String username,
            @Value("${app.security.admin-password:}") String password) {
        if (password == null || password.isBlank()) {
            return new InMemoryUserDetailsManager(List.<UserDetails>of());
        }
        return new InMemoryUserDetailsManager(
                User.withUsername(username).password(encoder.encode(password)).roles("ADMIN").build());
    }
}
