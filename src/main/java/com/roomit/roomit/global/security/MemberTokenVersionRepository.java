package com.roomit.roomit.global.security;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MemberTokenVersionRepository {

    private static final String KEY_PREFIX = "member:token-version:";

    private final StringRedisTemplate redis;

    /** 회원의 현재 토큰 버전을 반환한다. 아직 발급 버전이 없으면 0으로 본다. */
    public long get(long memberId) {
        String version = redis.opsForValue().get(key(memberId));
        return version == null ? 0L : Long.parseLong(version);
    }

    /** 회원의 기존 토큰을 모두 무효화하도록 현재 버전을 1 올린다. */
    public long increment(long memberId) {
        Long version = redis.opsForValue().increment(key(memberId));
        if (version == null) {
            throw new IllegalStateException("Could not increment member token version");
        }
        return version;
    }

    private static String key(long memberId) {
        return KEY_PREFIX + memberId;
    }
}
