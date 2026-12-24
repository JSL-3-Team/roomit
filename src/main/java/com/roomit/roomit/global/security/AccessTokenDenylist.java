package com.roomit.roomit.global.security;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.Instant;

@Repository
@RequiredArgsConstructor
public class AccessTokenDenylist {

    private final StringRedisTemplate redis;

    public void revoke(Jwt token) {
        String tokenId = token.getId();
        Duration remaining = Duration.between(Instant.now(), token.getExpiresAt());
        if (tokenId != null && remaining.isPositive()) {
            redis.opsForValue().set(key(tokenId), "1", remaining.plusMillis(1));
        }
    }

    public boolean isRevoked(String tokenId) {
        return tokenId != null && Boolean.TRUE.equals(redis.hasKey(key(tokenId)));
    }

    private static String key(String tokenId) {
        return "member:access:revoked:" + tokenId;
    }
}
