package com.haui.FoodApp.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.concurrent.TimeUnit;

@Service
public class JwtService {
    private final SecretKey key;
    private final JwtParser parser;
    private final long lifetimeMs;

    public JwtService(@Value("${jwt.secret}") String secret, @Value("${jwt.expiration}") long lifetimeMs) {
        if (lifetimeMs < 1000) {
            throw new IllegalArgumentException("JWT_EXPIRATION_MS phải từ 1000 ms");
        }
        this.lifetimeMs = lifetimeMs;
        key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret));
        parser = Jwts.parser().verifyWith(key)
                .sig().clear().add(Jwts.SIG.HS256).and().build();
    }

    public long getExpirationSeconds() {
        return TimeUnit.MILLISECONDS.toSeconds(lifetimeMs);
    }

    public String generateToken(AccountPrincipal account) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(account.getUsername())
                .claim("uid", account.id())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(lifetimeMs)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public Claims verify(String token) {
        Jws<Claims> signed = parser.parseSignedClaims(token);
        Claims claims = signed.getPayload();
        String signature = Base64.getUrlEncoder().withoutPadding().encodeToString(signed.getDigest());
        if (!token.endsWith("." + signature) || claims.getSubject() == null || claims.getSubject().isBlank()
                || claims.getExpiration() == null || !claims.getExpiration().after(new Date())) {
            throw new JwtException("Token không hợp lệ");
        }
        return claims;
    }

    public boolean isValidFor(Claims claims, AccountPrincipal account) {
        return account.isEnabled() && account.getUsername().equals(claims.getSubject())
                && account.id().equals(claims.get("uid", Long.class));
    }
}
