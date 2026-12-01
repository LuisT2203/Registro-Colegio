package com.colegio.demo.service;


import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import io.jsonwebtoken.Claims;


import java.util.Base64;
import java.util.function.Function;

import javax.crypto.SecretKey;

import java.util.Date;

@Service
public class JwtUtilService {
    /** Base64 de al menos 32 bytes. En producción llega por variable de entorno. */
    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private static final long JWT_TIME_VALIDITY = 1000 * 60 * 60; // 1 hora
    private static final long JWT_TIME_REFRESH_VALIDATE = 1000 * 60 * 60 * 24 * 7; // 7 días

    public String generateToken(UserDetails userDetails,String tipo) {
        return Jwts.builder()
            .subject(userDetails.getUsername())
            .claim("tipo", tipo)
            .issuedAt(new Date(System.currentTimeMillis()))
            .expiration(new Date(System.currentTimeMillis() + JWT_TIME_VALIDITY))
            .signWith(getSigningKey())
            .compact();
    }

    public String generateRefreshToken(UserDetails userDetails, String tipo) {
        return Jwts.builder()
            .subject(userDetails.getUsername())
            .claim("tipo", tipo)
            .issuedAt(new Date(System.currentTimeMillis()))
            .expiration(new Date(System.currentTimeMillis() + JWT_TIME_REFRESH_VALIDATE))
            .signWith(getSigningKey())
            .compact();
    }

    public boolean validateToken(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        return (username.equals(userDetails.getUsername()) && !isTokenExpired(token));
    }

    private <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    private boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    private Claims extractAllClaims(String token) {
        try {
            return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
        } catch (ExpiredJwtException e) {
            return e.getClaims();
        }
    }

    private SecretKey getSigningKey() {
        byte[] keyBytes = Base64.getDecoder().decode(jwtSecret);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}