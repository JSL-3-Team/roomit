package com.roomit.roomit.member.repository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class RefreshTokenRepositoryTests {

    private static final Duration REFRESH_LIFETIME = Duration.ofDays(7);
    private static final RedisScript<Long> FIELD_TTL = RedisScript.of(
            "return redis.call('HPTTL', KEYS[1], 'FIELDS', 1, ARGV[1])[1]", Long.class);
    private static final RedisScript<Long> EXPIRE_FIELD = RedisScript.of(
            "return redis.call('HPEXPIRE', KEYS[1], 0, 'FIELDS', 1, ARGV[1])[1]", Long.class);

    private final String sessionId = UUID.randomUUID().toString();
    private final String key = "member:refresh:" + sessionId;

    @Autowired
    private RefreshTokenRepository repository;

    @Autowired
    private StringRedisTemplate redis;

    @AfterEach
    void deleteTestSession() {
        redis.delete(key);
    }

    @Test
    void rotatesAndRenewsExpiryThenRevokesTheSessionOnReuse() {
        repository.issue(sessionId, 42L, "original", 0L, REFRESH_LIFETIME);
        assertEquals(Optional.of(42L), repository.findMemberId(sessionId));
        assertEquals(Optional.of(0L), repository.findTokenVersion(sessionId));
        Object originalHash = redis.opsForHash().get(key, "current");
        assertNotEquals("original", originalHash);
        assertTrue(redis.expire(key, Duration.ofHours(1)));

        assertFalse(repository.rotate(sessionId, "unknown", "unused", REFRESH_LIFETIME));
        assertTrue(redis.getExpire(key) <= 3600);
        assertTrue(repository.rotate(sessionId, "original", "replacement", REFRESH_LIFETIME));
        long remainingSeconds = redis.getExpire(key);
        long expectedSeconds = REFRESH_LIFETIME.toSeconds();
        assertTrue(remainingSeconds > expectedSeconds - 5 && remainingSeconds <= expectedSeconds);
        assertExpiresWithinOneHour("used:" + originalHash);
        assertTrue(repository.rotate(sessionId, "replacement", "latest", REFRESH_LIFETIME));
        assertExpiresWithinOneHour("used:" + originalHash);

        assertFalse(repository.rotate(sessionId, "original", "unused", REFRESH_LIFETIME));
        assertEquals(Optional.empty(), repository.findMemberId(sessionId));
        assertFalse(repository.rotate(sessionId, "latest", "unused", REFRESH_LIFETIME));
    }

    @Test
    void givesLegacyRecordsAnExpiryAndRejectsExpiredRecordsWithoutRevokingTheSession() {
        repository.issue(sessionId, 42L, "legacy-token", 0L, REFRESH_LIFETIME);
        String legacyUsedField = "used:" + redis.opsForHash().get(key, "current");
        assertTrue(repository.rotate(sessionId, "legacy-token", "current-token", REFRESH_LIFETIME));

        // 이전 버전이 생성한 세션처럼 사용 기록에 개별 만료가 없는 상태를 만든다.
        redis.opsForHash().delete(key, legacyUsedField, "usedExpiryApplied");
        redis.opsForHash().put(key, legacyUsedField, "1");
        assertEquals(-1L, redis.execute(FIELD_TTL, List.of(key), legacyUsedField));
        assertTrue(redis.expire(key, Duration.ofHours(1)));
        assertTrue(repository.rotate(sessionId, "current-token", "next-token", REFRESH_LIFETIME));
        assertExpiresWithinOneHour(legacyUsedField);

        assertEquals(2L, redis.execute(EXPIRE_FIELD, List.of(key), legacyUsedField));
        assertFalse(repository.rotate(sessionId, "legacy-token", "unused", REFRESH_LIFETIME));
        assertTrue(repository.rotate(sessionId, "next-token", "replacement", REFRESH_LIFETIME));
    }

    @Test
    void concurrentUsesOfTheSameTokenCanRotateOnlyOnce() throws Exception {
        repository.issue(sessionId, 42L, "original", 0L, REFRESH_LIFETIME);
        CountDownLatch start = new CountDownLatch(1);

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                start.await();
                return repository.rotate(sessionId, "original", "first", REFRESH_LIFETIME);
            });
            var second = executor.submit(() -> {
                start.await();
                return repository.rotate(sessionId, "original", "second", REFRESH_LIFETIME);
            });
            start.countDown();

            assertNotEquals(first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS));
        }
        assertEquals(Optional.empty(), repository.findMemberId(sessionId));
    }

    @Test
    void logoutRevokesWithAKnownTokenEvenAfterAnotherRequestRotatesIt() {
        repository.issue(sessionId, 42L, "original", 0L, REFRESH_LIFETIME);
        assertTrue(repository.rotate(sessionId, "original", "replacement", REFRESH_LIFETIME));
        repository.revoke(sessionId, "unknown");
        assertEquals(Optional.of(42L), repository.findMemberId(sessionId));

        repository.revoke(sessionId, "original");
        repository.revoke(sessionId, "original");
        assertEquals(Optional.empty(), repository.findMemberId(sessionId));
        assertFalse(repository.rotate(sessionId, "replacement", "unused", REFRESH_LIFETIME));
    }

    private void assertExpiresWithinOneHour(String field) {
        long ttl = redis.execute(FIELD_TTL, List.of(key), field);
        long oneHour = Duration.ofHours(1).toMillis();
        assertTrue(ttl > oneHour - 5000 && ttl <= oneHour);
    }
}
