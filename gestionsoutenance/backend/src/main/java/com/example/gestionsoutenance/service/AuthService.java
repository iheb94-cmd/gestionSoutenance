package com.example.gestionsoutenance.service;

import com.example.gestionsoutenance.dto.request.LoginRequest;
import com.example.gestionsoutenance.dto.request.RegisterRequest;
import com.example.gestionsoutenance.dto.response.AuthResponse;
import com.example.gestionsoutenance.entity.AuthLog;
import com.example.gestionsoutenance.entity.User;
import com.example.gestionsoutenance.enums.Role;
import com.example.gestionsoutenance.exception.ConflictException;
import com.example.gestionsoutenance.exception.UnauthorizedException;
import com.example.gestionsoutenance.repository.AuthLogRepository;
import com.example.gestionsoutenance.repository.UserRepository;
import com.example.gestionsoutenance.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private static final long EXPIRES_IN = 86400L; // 24h in seconds

    private final UserRepository userRepository;
    private final AuthLogRepository authLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;

    /**
     * Registers a new student account.
     *
     * @param request the registration data
     * @return an AuthResponse containing the JWT token and user info
     * @throws ConflictException if the email is already in use
     */
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ConflictException("Email déjà utilisé");
        }

        User user = User.builder()
                .nom(request.nom())
                .prenom(request.prenom())
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(Role.STUDENT)
                .build();

        User saved = userRepository.save(user);
        String token = jwtUtil.generateToken(saved);

        log.info("Nouvel étudiant enregistré : {}", saved.getEmail());

        return new AuthResponse(token, saved.getRole(), saved.getId(), EXPIRES_IN);
    }

    /**
     * Authenticates a user and returns a JWT token.
     *
     * @param request   the login credentials
     * @param ipAddress the client IP address (used for auth logging)
     * @return an AuthResponse containing the JWT token and user info
     * @throws UnauthorizedException if the credentials are invalid
     */
    public AuthResponse login(LoginRequest request, String ipAddress) {
        String ip = (ipAddress != null && !ipAddress.isBlank()) ? ipAddress : "unknown";

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email(), request.password())
            );
        } catch (BadCredentialsException e) {
            // Log the failed attempt — userId may be null if the email doesn't exist
            userRepository.findByEmail(request.email()).ifPresentOrElse(
                    user -> saveAuthLog(user.getId(), ip, "FAILURE"),
                    () -> saveAuthLog(null, ip, "FAILURE")
            );
            log.warn("Échec de connexion pour l'email : {}", request.email());
            throw new UnauthorizedException("Identifiants incorrects");
        }

        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new UnauthorizedException("Identifiants incorrects"));

        String token = jwtUtil.generateToken(user);
        saveAuthLog(user.getId(), ip, "SUCCESS");

        log.info("Connexion réussie pour : {}", user.getEmail());

        return new AuthResponse(token, user.getRole(), user.getId(), EXPIRES_IN);
    }

    /**
     * Convenience overload that uses "unknown" as the IP address.
     *
     * @param request the login credentials
     * @return an AuthResponse containing the JWT token and user info
     */
    public AuthResponse login(LoginRequest request) {
        return login(request, "unknown");
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    private void saveAuthLog(Long userId, String ipAddress, String statut) {
        AuthLog log = AuthLog.builder()
                .timestamp(LocalDateTime.now())
                .ipAddress(ipAddress)
                .userId(userId)
                .statut(statut)
                .build();
        authLogRepository.save(log);
    }
}
