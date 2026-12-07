package com.quickcash.security;

import com.quickcash.repository.UserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Date;
import java.util.HexFormat;

/**
 * Combined Owner/Admin and Borrower V2 JWT validation.
 *
 * All roles: tokens are tied to the current password hash, revoking old
 * tokens after a password change. Borrowers additionally carry an auth-version
 * claim, revoking earlier tokens after borrower self-service password changes.
 */
@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    @Autowired(required = false)
    private UserRepository userRepository;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    private String credentialFingerprint(UserDetails details) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String input = "quickcash:credential:" + details.getPassword();
            return HexFormat.of().formatHex(
                    mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Cannot bind JWT to credentials", exception);
        }
    }

    private boolean borrowerRole(UserDetails details) {
        return details.getAuthorities().stream()
                .anyMatch(a -> "ROLE_BORROWER".equals(a.getAuthority()));
    }

    private int borrowerVersion(UserDetails details) {
        if (!borrowerRole(details)) {
            return 0;
        }
        // Without repository injection only in isolated JWT unit tests.
        if (userRepository == null) {
            return 0;
        }
        return userRepository.findByEmail(details.getUsername())
                .map(com.quickcash.entity.User::getAuthVersion)
                .orElse(-1);
    }

    public String generateToken(UserDetails details) {
        Date now = new Date();
        Date expiration = new Date(now.getTime() + jwtExpiration);
        return Jwts.builder()
                .subject(details.getUsername())
                .claim("credential", credentialFingerprint(details))
                .claim("borrowerAuthVersion", borrowerVersion(details))
                .issuedAt(now)
                .expiration(expiration)
                .signWith(getSigningKey())
                .compact();
    }

    public String extractUsername(String token) {
        return extractAllClaims(token).getSubject();
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isTokenValid(String token, UserDetails details) {
        Claims claims = extractAllClaims(token);
        String credential = claims.get("credential", String.class);
        if (credential == null || !details.getUsername().equals(claims.getSubject())
                || !claims.getExpiration().after(new Date())) {
            return false;
        }
        if (!MessageDigest.isEqual(
                credential.getBytes(StandardCharsets.UTF_8),
                credentialFingerprint(details).getBytes(StandardCharsets.UTF_8))) {
            return false;
        }
        if (borrowerRole(details)) {
            Integer issuedVersion = claims.get("borrowerAuthVersion", Integer.class);
            return issuedVersion != null && issuedVersion == borrowerVersion(details);
        }
        return true;
    }
}
