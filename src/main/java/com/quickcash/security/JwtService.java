package com.quickcash.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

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

    private SecretKey getSigningKey() {

        return Keys.hmacShaKeyFor(
                jwtSecret.getBytes(StandardCharsets.UTF_8)
        );
    }

    private String credentialFingerprint(UserDetails userDetails) {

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

                && claims.getExpiration()
                .after(new Date());
    }
}