package com.roomit.roomit.global.security;

import com.roomit.roomit.member.domain.Member;
import com.roomit.roomit.member.repository.MemberRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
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

    @Autowired
    private MemberRepository memberRepository;

    @Test
    @Transactional
    void revokedJwtIsRejectedAndRedisExpiresTheEntryAtTokenExpiry() {
        Member member = memberRepository.saveAndFlush(new Member(
                UUID.randomUUID() + "@example.com", "Member", "unused-password-hash", null));
        var token = tokenService.issueAccessToken(member.getId(), member.getRole().name(), 0L);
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
