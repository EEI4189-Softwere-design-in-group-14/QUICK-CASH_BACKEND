package com.quickcash.security;

import com.quickcash.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    @Autowired(required=false)
    private UserRepository userRepository;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(
                jwtSecret.getBytes(StandardCharsets.UTF_8)
        );
    }

    public String generateToken(UserDetails userDetails) {

        Date now = new Date();

        Date expiration =
                new Date(now.getTime() + jwtExpiration);

        return Jwts.builder()
                .subject(userDetails.getUsername())
                .claim("borrowerAuthVersion", borrowerVersion(userDetails))
                .issuedAt(now)
                .expiration(expiration)
                .signWith(getSigningKey())
                .compact();
    }

    public String extractUsername(String token) {

        return extractAllClaims(token)
                .getSubject();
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

        String username = extractUsername(token);

        return username.equals(userDetails.getUsername())
                && !isTokenExpired(token)
                && bearerVersionMatches(token,userDetails);
    }

    private boolean borrowerRole(UserDetails details){
        return details.getAuthorities().stream().anyMatch(a -> "ROLE_BORROWER".equals(a.getAuthority()));
    }
    private int borrowerVersion(UserDetails details){
        if(!borrowerRole(details)) return 0;
        // Only used without injection by isolated unit tests. Production uses UserRepository.
        if(userRepository==null) return 0;
        return userRepository.findByEmail(details.getUsername())
            .map(com.quickcash.entity.User::getAuthVersion).orElse(-1);
    }
    private boolean bearerVersionMatches(String token,UserDetails details){
        if(!borrowerRole(details)) return true;
        Integer issuedVersion=extractAllClaims(token).get("borrowerAuthVersion",Integer.class);
        return (issuedVersion==null?0:issuedVersion)==borrowerVersion(details);
    }
    private boolean isTokenExpired(String token) {

        Date expiration =
                extractAllClaims(token).getExpiration();

        return expiration.before(new Date());
    }
}