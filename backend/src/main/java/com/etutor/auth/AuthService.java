package com.etutor.auth;

import com.etutor.auth.dto.AuthResponse;
import com.etutor.auth.dto.LoginRequest;
import com.etutor.auth.dto.RegisterRequest;
import com.etutor.auth.security.JwtService;
import com.etutor.auth.security.JwtUserPrincipal;
import com.etutor.common.config.AppProperties;
import com.etutor.common.exception.BadRequestException;
import com.etutor.common.exception.ConflictException;
import com.etutor.common.exception.UnauthorizedException;
import com.etutor.user.Role;
import com.etutor.user.User;
import com.etutor.user.UserRepository;
import com.etutor.user.dto.UserResponse;
import com.etutor.user.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserMapper userMapper;
    private final AppProperties appProperties;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            UserMapper userMapper,
            AppProperties appProperties
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userMapper = userMapper;
        this.appProperties = appProperties;
    }

    public record AuthResult(AuthResponse response, String rawRefreshToken) {
    }

    @Transactional
    public AuthResult register(RegisterRequest request) {
        if (request.role() == Role.ADMIN) {
            throw new BadRequestException("Cannot self-register as ADMIN");
        }

        String normalizedEmail = request.email().trim().toLowerCase();
        String normalizedUsername = request.username().trim();

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("Email is already registered");
        }
        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new ConflictException("Username is already taken");
        }

        String passwordHash = passwordEncoder.encode(request.password());
        User user = userRepository.save(new User(normalizedEmail, normalizedUsername, passwordHash, request.role()));

        return issueTokens(user, UUID.randomUUID());
    }

    @Transactional
    public AuthResult login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.identifier().trim(), request.password())
        );

        JwtUserPrincipal principal = (JwtUserPrincipal) authentication.getPrincipal();
        User user = userRepository.findById(principal.id())
                .orElseThrow(() -> new UnauthorizedException("Invalid credentials"));

        return issueTokens(user, UUID.randomUUID());
    }

    /**
     * Rotates the refresh token. If a previously revoked token is presented,
     * reuse is detected and the entire token family is revoked immediately.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new UnauthorizedException("Refresh token is missing");
        }

        String tokenHash = sha256Hex(rawRefreshToken);
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (existing.isRevoked()) {
            log.warn("Refresh token reuse detected for familyId={}, userId={}",
                    existing.getFamilyId(), existing.getUser().getId());
            refreshTokenRepository.revokeAllByFamilyId(existing.getFamilyId());
            throw new UnauthorizedException("Refresh token reuse detected; session revoked");
        }

        if (existing.getExpiresAt().isBefore(Instant.now())) {
            existing.revoke();
            throw new UnauthorizedException("Refresh token has expired");
        }

        User user = existing.getUser();
        if (!user.isEnabled()) {
            refreshTokenRepository.revokeAllByFamilyId(existing.getFamilyId());
            throw new UnauthorizedException("User account is disabled");
        }

        existing.revoke();
        return issueTokens(user, existing.getFamilyId());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String tokenHash = sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token ->
                refreshTokenRepository.revokeAllByFamilyId(token.getFamilyId())
        );
    }

    private AuthResult issueTokens(User user, UUID familyId) {
        String accessToken = jwtService.generateAccessToken(
                user.getId(), user.getEmail(), user.getUsername(), user.getRole()
        );

        String rawRefreshToken = generateOpaqueToken();
        String refreshTokenHash = sha256Hex(rawRefreshToken);
        Instant expiresAt = Instant.now().plus(appProperties.jwt().refreshExpirationDays(), ChronoUnit.DAYS);

        refreshTokenRepository.save(new RefreshToken(user, refreshTokenHash, familyId, expiresAt));

        UserResponse userResponse = userMapper.toResponse(user);
        AuthResponse authResponse = AuthResponse.bearer(
                accessToken, jwtService.getAccessExpirationSeconds(), userResponse
        );
        return new AuthResult(authResponse, rawRefreshToken);
    }

    private static String generateOpaqueToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
