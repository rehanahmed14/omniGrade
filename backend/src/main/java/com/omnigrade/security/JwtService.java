package com.omnigrade.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.omnigrade.domain.UserEntity;
import com.omnigrade.domain.UserRole;
import com.omnigrade.repository.UserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final SecretKey supabaseKey;
    private final String supabaseUrl;
    private final String supabaseAnonKey;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final long expirationMs;

    public JwtService(
            @Value("${omnigrade.jwt.secret}") String secret,
            @Value("${omnigrade.jwt.expiration-ms}") long expirationMs,
            @Value("${omnigrade.supabase.jwt-secret:}") String supabaseJwtSecret,
            @Value("${omnigrade.supabase.url:}") String supabaseUrl,
            @Value("${omnigrade.supabase.anon-key:}") String supabaseAnonKey) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("omnigrade.jwt.secret must be at least 32 bytes");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMs = expirationMs;
        this.supabaseKey = (supabaseJwtSecret != null && supabaseJwtSecret.getBytes(StandardCharsets.UTF_8).length >= 32)
                ? Keys.hmacShaKeyFor(supabaseJwtSecret.getBytes(StandardCharsets.UTF_8))
                : null;
        this.supabaseUrl = supabaseUrl != null ? supabaseUrl.trim().replaceAll("/+$", "") : "";
        this.supabaseAnonKey = supabaseAnonKey != null ? supabaseAnonKey.trim() : "";
    }

    public String generateToken(UserEntity user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public UUID extractUserId(String token) {
        return UUID.fromString(parseToken(token).getSubject());
    }

    public UserEntity resolveUser(String token, UserRepository userRepository) {
        try {
            UUID userId = extractUserId(token);
            return userRepository.findById(userId).orElse(null);
        } catch (Exception ignored) {
            // Fall through to Supabase JWT verification if configured
        }

        if (supabaseKey != null) {
            Claims claims = Jwts.parser()
                    .verifyWith(supabaseKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String email = claims.get("email", String.class);
            if (email != null && !email.isBlank()) {
                Object metaObj = claims.get("user_metadata");
                String fullName = email.split("@")[0];
                UserRole role = UserRole.STUDENT;
                if (metaObj instanceof Map<?, ?> meta) {
                    Object fn = meta.get("full_name");
                    if (fn != null && !fn.toString().isBlank()) fullName = fn.toString().trim();
                    Object r = meta.get("role");
                    if (r != null && "TEACHER".equalsIgnoreCase(r.toString().trim())) role = UserRole.TEACHER;
                }
                return findOrCreateUser(userRepository, email, fullName, role);
            }
        }

        if (!supabaseUrl.isBlank() && !supabaseAnonKey.isBlank()) {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(supabaseUrl + "/auth/v1/user"))
                        .timeout(Duration.ofSeconds(10))
                        .header("apikey", supabaseAnonKey)
                        .header("Authorization", "Bearer " + token)
                        .GET()
                        .build();
                HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() == 200) {
                    JsonNode root = objectMapper.readTree(res.body());
                    String email = root.path("email").asText("");
                    if (!email.isBlank()) {
                        JsonNode meta = root.path("user_metadata");
                        String fullName = meta.path("full_name").asText(email.split("@")[0]);
                        String roleStr = meta.path("role").asText("STUDENT");
                        UserRole role = "TEACHER".equalsIgnoreCase(roleStr) ? UserRole.TEACHER : UserRole.STUDENT;
                        return findOrCreateUser(userRepository, email, fullName, role);
                    }
                }
            } catch (Exception ignored) {
                return null;
            }
        }
        return null;
    }

    private UserEntity findOrCreateUser(UserRepository userRepository, String email, String fullName, UserRole role) {
        String normalizedEmail = email.trim().toLowerCase();
        return userRepository.findByEmailIgnoreCase(normalizedEmail).orElseGet(() -> userRepository.save(new UserEntity(
                UUID.randomUUID(),
                normalizedEmail,
                new BCryptPasswordEncoder().encode(UUID.randomUUID().toString()),
                fullName,
                role,
                Instant.now())));
    }
}
