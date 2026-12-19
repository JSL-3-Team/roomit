package com.roomit.roomit.payment.lock;

import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PaymentLockManager {

    private final StringRedisTemplate redis;
    private static final RedisScript<Long> UNLOCK =
            RedisScript.of(new ClassPathResource("redis/payment-unlock.lua"), Long.class);

    public String tryLock(String key, Duration ttl) {
        String token = UUID.randomUUID().toString();
        Boolean locked = redis.opsForValue().setIfAbsent(key, token, ttl);

        return Boolean.TRUE.equals(locked) ? token : null;
    }

    public void unlock(String key, String token) {
        redis.execute(UNLOCK, List.of(key), token);
    }


}
