package com.roomit.roomit.payment.lock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;


@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentLockManager {

    private final StringRedisTemplate redis;
    private static final RedisScript<Long> UNLOCK =
            RedisScript.of(new ClassPathResource("redis/payment-unlock.lua"), Long.class);

    public String tryLock(String key, Duration ttl) {
        String token = UUID.randomUUID().toString();
        try {
            Boolean locked = redis.opsForValue().setIfAbsent(key, token, ttl);
            return Boolean.TRUE.equals(locked) ? token : null;
        } catch (DataAccessException e) {
            log.warn("Redis 오류로 락 없이 진행: key={}", key, e);
            return token;
        }
    }

    public void unlock(String key, String token) {
        try {
            redis.execute(UNLOCK, List.of(key), token);
        } catch (DataAccessException e) {
            log.warn("Redis 오류로 결제 락을 풀지 못함: key= {}", key , e);
        }
    }


}
