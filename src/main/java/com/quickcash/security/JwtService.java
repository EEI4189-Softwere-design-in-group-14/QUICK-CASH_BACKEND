package com.quickcash.security;

import com.quickcash.entity.User;
import com.quickcash.repository.UserRepository;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Date;
import java.util.HexFormat;

@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    @Autowired(required = false)
    private UserRepository userRepository;

    private SecretKey getSigningKey() {

        return Keys.hmacShaKeyFor(
                jwtSecret.getBytes(StandardCharsets.UTF_8)
        );
    }

    // Owner staff password reset protection
    private String credentialFingerprint(
            UserDetails userDetails
    ) {

        try {

            Mac mac = Mac.getInstance("HmacSHA256");

            mac.init(
                    new SecretKeySpec(
                            jwtSecret.getBytes(StandardCharsets.UTF_8),
                            "HmacSHA256"
                    )
            );

            String value =
                    "quickcash:credential:" +
                            userDetails.getPassword();

            return HexFormat.of().formatHex(
                    mac.doFinal(
                            value.getBytes(StandardCharsets.UTF_8)
                    )
            );

        } catch (GeneralSecurityException exception) {

            throw new IllegalStateException(
                    "Cannot bind JWT to credentials"
            );
        }
    }

    public String generateToken(UserDetails userDetails) {

        Date now = new Date();

        Date expiration =
                new Date(now.getTime() + jwtExpiration);

        return Jwts.builder()
                .subject(userDetails.getUsername())
                .claim(
                        "credential",
                        credentialFingerprint(userDetails)
                )
                .claim(
                        "borrowerAuthVersion",
                        borrowerVersion(userDetails)
                )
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

    public boolean isTokenValid(
            String token,
            UserDetails userDetails
    ) {

        Claims claims = extractAllClaims(token);

        String boundCredential =
                claims.get("credential", String.class);

        if (boundCredential == null) {
            return false;
        }

        return claims.getSubject()
                .equals(userDetails.getUsername())

                && MessageDigest.isEqual(
                boundCredential.getBytes(
                        StandardCharsets.UTF_8
                ),
                credentialFingerprint(userDetails)
                        .getBytes(StandardCharsets.UTF_8)
        )

                && claims.getExpiration().after(new Date())

                && borrowerVersionMatches(
                claims,
                userDetails
        );
    }

    // Borrower authentication version protection
    private boolean borrowerRole(UserDetails details) {

        return details.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        "ROLE_BORROWER".equals(
                                authority.getAuthority()
                        )
                );
    }

    private int borrowerVersion(UserDetails details) {

        if (!borrowerRole(details)) {
            return 0;
        }

        // Supports isolated unit tests
        if (userRepository == null) {
            return 0;
        }

        return userRepository
                .findByEmail(details.getUsername())
                .map(User::getAuthVersion)
                .orElse(-1);
    }

    private boolean borrowerVersionMatches(
            Claims claims,
            UserDetails details
    ) {

        if (!borrowerRole(details)) {
            return true;
        }

        Integer issuedVersion = claims.get(
                "borrowerAuthVersion",
                Integer.class
        );

        return (issuedVersion == null ? 0 : issuedVersion)
                == borrowerVersion(details);
    }
}