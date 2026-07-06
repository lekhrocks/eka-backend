package com.eka.auth.infrastructure.security;

import com.eka.common.domain.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

@Service
public class JwtService {

    private static final String ISSUER = "eka-backend";
    private static final String AUDIENCE = "eka-client";

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final PrivateKey privateKey;
    private final PublicKey publicKey;
    private final long ttlHours;

    public JwtService(
            @Value("${eka.jwt.private-key:#{null}}") String privateKeyPem,
            @Value("${eka.jwt.public-key:#{null}}") String publicKeyPem,
            @Value("${eka.jwt.ttl-hours:24}") long ttlHours,
            @Value("${eka.jwt.allow-ephemeral:false}") boolean allowEphemeral) {
        if (privateKeyPem != null && publicKeyPem != null
                && !privateKeyPem.isBlank() && !publicKeyPem.isBlank()) {
            this.privateKey = parsePrivateKey(privateKeyPem);
            this.publicKey = parsePublicKey(publicKeyPem);
        } else if (!allowEphemeral) {
            throw new IllegalStateException(
                    "JWT private/public keys not configured. "
                    + "Set eka.jwt.private-key and eka.jwt.public-key, "
                    + "or set eka.jwt.allow-ephemeral=true for development.");
        } else {
            log.warn("Using ephemeral JWT keys — all tokens invalidated on restart. Set eka.jwt.allow-ephemeral=false in production.");
            var gen = ephemeralKeyPair();
            this.privateKey = gen.getPrivate();
            this.publicKey = gen.getPublic();
        }
        this.ttlHours = ttlHours;
    }

    private static java.security.KeyPair ephemeralKeyPair() {
        try {
            var gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            return gen.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    public String sign(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(ISSUER)
                .audience().add(AUDIENCE).and()
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlHours * 3600)))
                .signWith(privateKey, Jwts.SIG.RS256)
                .compact();
    }

    public Claims validate(String token) {
        return Jwts.parser()
                .verifyWith(publicKey)
                .requireIssuer(ISSUER)
                .requireAudience(AUDIENCE)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    // ponytail: simple PEM strip + decode, no BouncyCastle dependency
    private static PrivateKey parsePrivateKey(String pem) {
        try {
            String content = pem
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            byte[] encoded = Base64.getDecoder().decode(content);
            KeyFactory kf = KeyFactory.getInstance("RSA");
            return kf.generatePrivate(new PKCS8EncodedKeySpec(encoded));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse RSA private key", e);
        }
    }

    private static PublicKey parsePublicKey(String pem) {
        try {
            String content = pem
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");
            byte[] encoded = Base64.getDecoder().decode(content);
            KeyFactory kf = KeyFactory.getInstance("RSA");
            return kf.generatePublic(new X509EncodedKeySpec(encoded));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse RSA public key", e);
        }
    }
}
