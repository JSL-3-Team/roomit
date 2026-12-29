package com.roomit.roomit.member.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class RefreshTokenRepository {

    private static final RedisScript<Long> ISSUE = RedisScript.of(new ClassPathResource("redis/member-refresh-issue.lua"), Long.class);
    private static final RedisScript<Long> ROTATE = RedisScript.of(new ClassPathResource("redis/member-refresh-rotate.lua"), Long.class);
    private static final RedisScript<Long> REVOKE = RedisScript.of(new ClassPathResource("redis/member-refresh-revoke.lua"), Long.class);

    private final StringRedisTemplate redis;

    /**
     * 로그인 시 회원 ID와 리프레시 토큰 해시를 저장하고 세션의 만료 시간을 설정한다.
     * 세션 ID가 이미 사용 중이거나 Redis에서 생성 성공을 확인할 수 없으면 예외를 던진다.
     */
    public void issue(String sessionId, long memberId, String token, long tokenVersion, Duration lifetime) {
        Long result = redis.execute(ISSUE, List.of(key(sessionId)),
                Long.toString(memberId), hash(token), Long.toString(tokenVersion), Long.toString(lifetime.toSeconds()));
        if (!Long.valueOf(1).equals(result)) {
            throw new IllegalStateException("Could not create refresh token session");
        }
    }

    /**
     * 세션 ID로 회원 ID를 조회한다. 세션을 찾을 수 없으면 Optional.empty()를 반환한다.
     */
    public Optional<Long> findMemberId(String sessionId) {
        return Optional.ofNullable(redis.<String, String>opsForHash().get(key(sessionId), "memberId"))
                .map(Long::valueOf);
    }

    /** 세션에 저장된 토큰 버전을 조회한다. */
    public Optional<Long> findTokenVersion(String sessionId) {
        return Optional.ofNullable(redis.<String, String>opsForHash().get(key(sessionId), "tokenVersion"))
                .map(Long::valueOf);
    }

    /**
     * 현재 토큰의 해시가 일치하면 새 토큰으로 교체하고 세션의 만료 시간을 연장한다.
     * 이전 토큰의 사용 기록은 교체 직전에 남아 있던 유효기간까지 보관한다.
     * 이미 사용한 토큰이 다시 들어오면 세션을 삭제한다. 교체에 성공했을 때만 true를 반환한다.
     */
    public boolean rotate(String sessionId, String currentToken, String nextToken, Duration lifetime) {
        Long result = redis.execute(ROTATE, List.of(key(sessionId)),
                hash(currentToken), hash(nextToken), Long.toString(lifetime.toSeconds()));
        if (result == null) {
            throw new IllegalStateException("Redis rotation returned no result");
        }
        return result == 1L;
    }

    /**
     * 요청 토큰이 현재 토큰이거나 사용 기록이 남아 있으면 해당 세션을 삭제한다.
     */
    public void revoke(String sessionId, String token) {
        redis.execute(REVOKE, List.of(key(sessionId)), hash(token));
    }

    /**
     * 로그인 세션 ID에 공통 접두사를 붙여 Redis 키를 만든다.
     */
    private static String key(String sessionId) {
        return "member:refresh:" + sessionId;
    }

    /**
     * 원본 토큰 대신 Redis에 저장하거나 비교할 SHA-256 해시를 16진수 문자열로 반환한다.
     */
    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
