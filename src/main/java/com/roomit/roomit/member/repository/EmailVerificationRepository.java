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
public class EmailVerificationRepository {

    public static final long CODE_TTL_SECONDS = 180;
    public static final long RESEND_SECONDS = 30;
    public static final long VERIFIED_TTL_SECONDS = 600;
    private static final DefaultRedisScript<Long> ISSUE = script("redis/email-issue.lua");
    private static final DefaultRedisScript<Long> VERIFY = script("redis/email-verify.lua");
    private static final DefaultRedisScript<Long> DELETE = script("redis/email-delete-if-match.lua");

    private final StringRedisTemplate redis;

    public boolean issue(String email, String code) {
        String base = base(email);
        Long result = redis.execute(ISSUE,
                List.of(base + "code", base + "attempts", base + "cooldown", base + "hourly", base + "verified"),
                hash(email + ":" + code), Long.toString(CODE_TTL_SECONDS),
                Long.toString(RESEND_SECONDS), "5", "3600");
        return Long.valueOf(1).equals(result);
    }

    public long verify(String email, String code, String token) {
        String base = base(email);
        Long result = redis.execute(VERIFY, List.of(base + "code", base + "attempts", base + "verified"),
                hash(email + ":" + code), "5", hash(token), Long.toString(VERIFIED_TTL_SECONDS));
        if (result == null) {
            throw new IllegalStateException("Redis verification returned no result");
        }
        return result;
    }

    public boolean isVerified(String email, String token) {
        return token != null && hash(token).equals(redis.opsForValue().get(base(email) + "verified"));
    }

    public void deleteVerification(String email, String token) {
        redis.execute(DELETE, List.of(base(email) + "verified"), hash(token));
    }

    public void deleteFailedCode(String email, String code) {
        // 발송 제한은 유지하고, 실패한 발송에 해당하는 번호만 폐기한다.
        redis.execute(DELETE, List.of(base(email) + "code"), hash(email + ":" + code));
    }

    private static String base(String email) {
        return "member:email:{" + hash(email) + "}:";
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static DefaultRedisScript<Long> script(String path) {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource(path));
        script.setResultType(Long.class);
        return script;
    }
}
