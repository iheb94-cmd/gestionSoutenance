package com.example.gestionsoutenance.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.LocalDateTime;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${FRONTEND_URL:http://localhost:4200}")
    private String frontendUrl;

    private final JwtAuthFilter jwtAuthFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(jsonAuthenticationEntryPoint())
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        // GET /api/v1/enseignants — list available teachers
                        .requestMatchers(HttpMethod.GET, "/api/v1/enseignants").hasAnyRole("STUDENT", "CHEF_DEPT", "ADMIN")
                        // POST /api/v1/enseignants — create teacher
                        .requestMatchers(HttpMethod.POST, "/api/v1/enseignants").hasAnyRole("CHEF_DEPT", "ADMIN")
                        // GET /api/v1/enseignants/{id}/etudiants — teacher with students
                        .requestMatchers(HttpMethod.GET, "/api/v1/enseignants/*/etudiants").hasAnyRole("TEACHER", "ADMIN")
                        // GET /api/v1/enseignants/{id} — get teacher by id
                        .requestMatchers(HttpMethod.GET, "/api/v1/enseignants/*").hasAnyRole("CHEF_DEPT", "ADMIN")
                        // PUT /api/v1/enseignants/{id} — update teacher
                        .requestMatchers(HttpMethod.PUT, "/api/v1/enseignants/*").hasAnyRole("CHEF_DEPT", "ADMIN")
                        // DELETE /api/v1/enseignants/{id} — delete teacher
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/enseignants/*").hasAnyRole("CHEF_DEPT", "ADMIN")
                        .requestMatchers("/api/v1/demandes/**").hasAnyRole("STUDENT", "TEACHER")
                        .requestMatchers("/api/v1/soutenances/**").hasAnyRole("STUDENT", "TEACHER", "CHEF_DEPT", "ADMIN")
                        // GET /api/v1/stats (root) — ADMIN only
                        .requestMatchers(HttpMethod.GET, "/api/v1/stats").hasRole("ADMIN")
                        // GET /api/v1/stats/departements/{id} — ADMIN or CHEF_DEPT
                        .requestMatchers(HttpMethod.GET, "/api/v1/stats/departements/*").hasAnyRole("ADMIN", "CHEF_DEPT")
                        .requestMatchers("/api/v1/users/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(frontendUrl));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setExposedHeaders(List.of("Authorization"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
            throws Exception {
        return config.getAuthenticationManager();
    }

    /**
     * Returns a JSON body with status 401 when an unauthenticated request reaches a protected
     * endpoint.  This ensures every API response — including authentication failures — has
     * {@code Content-Type: application/json}, which is required by the smoke tests and is
     * consistent with the rest of the API error contract.
     */
    @Bean
    public AuthenticationEntryPoint jsonAuthenticationEntryPoint() {
        return (request, response, authException) -> {
            response.setStatus(401);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            // Write a minimal JSON error body without depending on Jackson directly
            String now = LocalDateTime.now().toString();
            String body = String.format(
                    "{\"status\":401,\"message\":\"Authentification requise\",\"timestamp\":\"%s\",\"fieldErrors\":null}",
                    now);
            response.getWriter().write(body);
        };
    }
}
