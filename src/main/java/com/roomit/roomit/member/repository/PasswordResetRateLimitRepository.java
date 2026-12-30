package com.roomit.roomit.member.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class PasswordResetRateLimitRepository {

    private static final DefaultRedisScript<Long> RESERVE = script();
    private final StringRedisTemplate redis;

    /** 이메일별 비밀번호 재설정 메일을 30초당 1회, 1시간당 최대 5회 허용한다. */
    public boolean reserve(String email) {
        String base = "member:password-reset:{" + hash(email.strip().toLowerCase()) + "}:";
        Long result = redis.execute(RESERVE, List.of(base + "cooldown", base + "hourly"), "30", "5", "3600");
        return Long.valueOf(1).equals(result);
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static DefaultRedisScript<Long> script() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("redis/password-reset-limit.lua"));
        script.setResultType(Long.class);
        return script;
    }
}
