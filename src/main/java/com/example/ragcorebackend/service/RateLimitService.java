package com.example.ragcorebackend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

@Service
public class RateLimitService {

    private final StringRedisTemplate redisTemplate;
    private final long dailyAskLimit;

    public RateLimitService(
            StringRedisTemplate redisTemplate,
            @Value("${app.rate-limit.daily-ask-limit}") long dailyAskLimit) {
        this.redisTemplate = redisTemplate;
        this.dailyAskLimit = dailyAskLimit;
    }

    private String buildDailyKey(Long userId) {
        String todayUtc = LocalDate.now(ZoneOffset.UTC).toString();
        return "ratelimit:ask:" + userId + ":" + todayUtc;
    }

    /**
     * Atomically increments the user's daily question count in Redis.
     * Returns remaining questions for today, or throws 429 Too Many Requests.
     */
    public long consumeAskQuota(Long userId) {
        String key = buildDailyKey(userId);
        Long currentCount = redisTemplate.opsForValue().increment(key);
        long count = currentCount != null ? currentCount : 1L;

        // First request of the day -> set 24h TTL so stale daily keys auto-expire
        if (count == 1L) {
            redisTemplate.expire(key, Duration.ofHours(24));
        }

        if (count > dailyAskLimit) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Daily question limit (" + dailyAskLimit + "/day) exceeded. Please try again tomorrow."
            );
        }

        return dailyAskLimit - count;
    }

    public Map<String, Object> getQuotaStatus(Long userId) {
        String key = buildDailyKey(userId);
        String raw = redisTemplate.opsForValue().get(key);
        long used = raw != null ? Long.parseLong(raw) : 0L;
        long remaining = Math.max(0L, dailyAskLimit - used);

        return Map.of(
                "userId", userId,
                "usedToday", used,
                "dailyLimit", dailyAskLimit,
                "remaining", remaining
        );
    }
}