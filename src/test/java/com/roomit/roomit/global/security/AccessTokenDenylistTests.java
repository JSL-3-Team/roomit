package com.roomit.roomit.global.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class AccessTokenDenylistTests {

    @Autowired
    private AccessTokenDenylist denylist;

    @Autowired
    private JwtTokenService tokenService;

    @Autowired
    private JwtDecoder decoder;

    @Autowired
    private StringRedisTemplate redis;

    @Test
    void revokedJwtIsRejectedAndRedisExpiresTheEntryAtTokenExpiry() {
        var token = tokenService.issueAccessToken(42L, "USER");
        String key = "member:access:revoked:" + token.getId();
        try {
            decoder.decode(token.getTokenValue());
            denylist.revoke(token);

            assertThrows(BadJwtException.class, () -> decoder.decode(token.getTokenValue()));
            long ttl = redis.getExpire(key, TimeUnit.MILLISECONDS);
            long expected = Duration.between(Instant.now(), token.getExpiresAt()).toMillis();
            assertTrue(ttl > 0 && Math.abs(ttl - expected) < 5000);
        } finally {
            redis.delete(key);
        }
    }
}
