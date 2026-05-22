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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuthLogRepository authLogRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtUtil jwtUtil;

    @InjectMocks
    private AuthService authService;

    // ── register ─────────────────────────────────────────────────────────────

    @Test
    void register_duplicateEmail_throwsConflictException() {
        RegisterRequest request = new RegisterRequest(
                "Dupont", "Jean", "jean@test.com", "password123", null, null);

        when(userRepository.existsByEmail("jean@test.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(ConflictException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    void register_success_returnsAuthResponseWithStudentRole() {
        RegisterRequest request = new RegisterRequest(
                "Dupont", "Jean", "jean@test.com", "password123", "Informatique", 3);

        User savedUser = User.builder()
                .id(1L)
                .nom("Dupont")
                .prenom("Jean")
                .email("jean@test.com")
                .passwordHash("hashed")
                .role(Role.STUDENT)
                .build();

        when(userRepository.existsByEmail("jean@test.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenReturn(savedUser);
        when(jwtUtil.generateToken(savedUser)).thenReturn("token");

        AuthResponse response = authService.register(request);

        assertThat(response.token()).isEqualTo("token");
        assertThat(response.role()).isEqualTo(Role.STUDENT);
        assertThat(response.userId()).isEqualTo(1L);
    }

    // ── login ─────────────────────────────────────────────────────────────────

    @Test
    void login_wrongPassword_throwsUnauthorizedException() {
        LoginRequest request = new LoginRequest("jean@test.com", "wrongpassword");

        doThrow(new BadCredentialsException("Bad credentials"))
                .when(authenticationManager)
                .authenticate(any(UsernamePasswordAuthenticationToken.class));

        // User not found scenario (email doesn't exist) — saveAuthLog with null userId
        when(userRepository.findByEmail("jean@test.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(UnauthorizedException.class);

        // Verify a FAILURE auth log was saved
        ArgumentCaptor<AuthLog> logCaptor = ArgumentCaptor.forClass(AuthLog.class);
        verify(authLogRepository).save(logCaptor.capture());
        assertThat(logCaptor.getValue().getStatut()).isEqualTo("FAILURE");
    }

    @Test
    void login_success_returnsAuthResponse() {
        LoginRequest request = new LoginRequest("jean@test.com", "password123");

        User user = User.builder()
                .id(2L)
                .email("jean@test.com")
                .passwordHash("hashed")
                .role(Role.STUDENT)
                .build();

        when(userRepository.findByEmail("jean@test.com")).thenReturn(Optional.of(user));
        when(jwtUtil.generateToken(user)).thenReturn("token");

        AuthResponse response = authService.login(request);

        assertThat(response.token()).isEqualTo("token");
        assertThat(response.role()).isEqualTo(Role.STUDENT);

        // Verify a SUCCESS auth log was saved
        ArgumentCaptor<AuthLog> logCaptor = ArgumentCaptor.forClass(AuthLog.class);
        verify(authLogRepository).save(logCaptor.capture());
        assertThat(logCaptor.getValue().getStatut()).isEqualTo("SUCCESS");
    }
}
