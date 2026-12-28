package com.samayahr.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.databind.ObjectMapper;

/** Redis cache for company plan entitlements. Redis errors always fall back to MySQL. */
@Component
public class RedisEntitlementCache {
    private static final Logger log = LoggerFactory.getLogger(RedisEntitlementCache.class);
    private static final String PREFIX = "samayahr:entitlements:v1:";
    private static final String GENERATION_KEY = PREFIX + "generation";
    private static final Duration TTL = Duration.ofSeconds(60);
    private static final long RETRY_COOLDOWN_NANOS = Duration.ofSeconds(5).toNanos();

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final AtomicBoolean unavailableWarningLogged = new AtomicBoolean();
    private final AtomicLong retryAfterNanos = new AtomicLong();

    public RedisEntitlementCache(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    public Optional<CompanyEntitlementSnapshot> get(String tenantCode) {
        if (tenantCode == null || tenantCode.isBlank()) return Optional.empty();
        if (isInRetryCooldown()) return Optional.empty();
        try {
            String key = tenantKey(tenantCode, generation());
            String value = redis.opsForValue().get(key);
            markAvailable();
            if (value == null) return Optional.empty();
            return Optional.of(objectMapper.readValue(value, CompanyEntitlementSnapshot.class));
        } catch (Exception error) {
            warnOnce(error);
            return Optional.empty();
        }
    }

    public void put(String tenantCode, CompanyEntitlementSnapshot snapshot) {
        if (tenantCode == null || tenantCode.isBlank() || snapshot == null) return;
        if (isInRetryCooldown()) return;
        try {
            String value = objectMapper.writeValueAsString(snapshot);
            redis.opsForValue().set(tenantKey(tenantCode, generation()), value, TTL);
            markAvailable();
        } catch (Exception error) {
            warnOnce(error);
        }
    }

    public void evictTenantAfterCommit(String tenantCode) {
        if (tenantCode == null || tenantCode.isBlank()) return;
        afterCommit(() -> evictTenant(tenantCode));
    }

    /** One version bump invalidates every tenant entry without scanning Redis keys. */
    public void evictAllAfterCommit() {
        afterCommit(this::evictAll);
    }

    private void evictTenant(String tenantCode) {
        if (isInRetryCooldown()) return;
        try {
            redis.delete(tenantKey(tenantCode, generation()));
            markAvailable();
        } catch (Exception error) {
            warnOnce(error);
        }
    }

    private void evictAll() {
        if (isInRetryCooldown()) return;
        try {
            redis.opsForValue().increment(GENERATION_KEY);
            markAvailable();
        } catch (Exception error) {
            warnOnce(error);
        }
    }

    private long generation() {
        ValueOperations<String, String> values = redis.opsForValue();
        String value = values.get(GENERATION_KEY);
        return value == null ? 0L : Long.parseLong(value);
    }

    private String tenantKey(String tenantCode, long generation) {
        return PREFIX + "g:" + generation + ":tenant:" + tenantHash(tenantCode);
    }

    private String tenantHash(String tenantCode) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(tenantCode.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { action.run(); }
            });
        } else {
            action.run();
        }
    }

    private void markAvailable() {
        retryAfterNanos.set(0L);
        unavailableWarningLogged.set(false);
    }

    private void warnOnce(Exception error) {
        retryAfterNanos.set(System.nanoTime() + RETRY_COOLDOWN_NANOS);
        if (unavailableWarningLogged.compareAndSet(false, true)) {
            log.warn("Redis entitlement cache unavailable; continuing with MySQL", error);
        }
    }

    private boolean isInRetryCooldown() {
        long retryAfter = retryAfterNanos.get();
        return retryAfter != 0L && System.nanoTime() < retryAfter;
    }
}
