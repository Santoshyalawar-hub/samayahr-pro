package com.samayahr.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.databind.ObjectMapper;

class RedisEntitlementCacheTest {

    @SuppressWarnings("unchecked")
    @Test
    void tenantEntriesUseDifferentOpaqueKeysAndAOneMinuteTtl() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.get(anyString())).thenReturn(null);
        RedisEntitlementCache cache = new RedisEntitlementCache(redis, new ObjectMapper());
        CompanyEntitlementSnapshot snapshot = new CompanyEntitlementSnapshot(
                "Basic", true, java.util.Map.of("ATTENDANCE", true));

        cache.put("NORTH-01", snapshot);
        cache.put("SOUTH-02", snapshot);

        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> payloads = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Duration> ttls = ArgumentCaptor.forClass(Duration.class);
        verify(values, times(2)).set(keys.capture(), payloads.capture(), ttls.capture());
        List<String> actualKeys = new ArrayList<>(keys.getAllValues());
        assertNotEquals(actualKeys.get(0), actualKeys.get(1));
        assertTrue(actualKeys.stream().noneMatch(key -> key.contains("NORTH-01") || key.contains("SOUTH-02")));
        assertTrue(ttls.getAllValues().stream().allMatch(Duration.ofSeconds(60)::equals));
        assertTrue(payloads.getAllValues().stream().allMatch(value -> value.contains("ATTENDANCE")));

        when(values.get(anyString())).thenAnswer(invocation -> {
            String requestedKey = invocation.getArgument(0);
            int index = actualKeys.indexOf(requestedKey);
            return index < 0 ? null : payloads.getAllValues().get(index);
        });
        assertEquals(snapshot, cache.get("NORTH-01").orElseThrow());
    }

    @Test
    void redisFailureBecomesCacheMissAndDoesNotBreakWrites() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.opsForValue()).thenThrow(new RedisConnectionFailureException("offline"));
        RedisEntitlementCache cache = new RedisEntitlementCache(redis, new ObjectMapper());

        assertTrue(cache.get("NORTH-01").isEmpty());
        assertTrue(cache.get("NORTH-01").isEmpty());
        assertDoesNotThrow(() -> cache.put("NORTH-01",
                new CompanyEntitlementSnapshot("Basic", true, java.util.Map.of())));
        verify(redis, times(1)).opsForValue();
    }

    @SuppressWarnings("unchecked")
    @Test
    void globalInvalidationRunsOnlyAfterTheDatabaseTransactionCommits() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        RedisEntitlementCache cache = new RedisEntitlementCache(redis, new ObjectMapper());

        TransactionSynchronizationManager.initSynchronization();
        try {
            cache.evictAllAfterCommit();
            verify(values, never()).increment("samayahr:entitlements:v1:generation");
            TransactionSynchronizationManager.getSynchronizations().forEach(
                    synchronization -> synchronization.afterCommit());
            verify(values).increment("samayahr:entitlements:v1:generation");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
