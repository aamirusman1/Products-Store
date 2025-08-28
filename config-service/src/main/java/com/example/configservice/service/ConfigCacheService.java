package com.example.configservice.service;

import com.example.configservice.entity.ConfigProperty;
import com.example.configservice.repository.ConfigPropertyRepo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
public class ConfigCacheService {

    private final ConfigPropertyRepo configPropertyRepo;
    private final RedisTemplate<String, Object> redisTemplate;
    private final CacheManager cacheManager;

    public ConfigCacheService(ConfigPropertyRepo configPropertyRepo, RedisTemplate<String, Object> redisTemplate, CacheManager cacheManager) {
        this.configPropertyRepo = configPropertyRepo;
        this.redisTemplate = redisTemplate;
        this.cacheManager = cacheManager;
    }

    private String generateCacheKey(String application, String profile, String label) {
        return String.format("config:%s:%s:%s", application, profile, label);
    }

    @Cacheable(value = "config-cache", key = "#application + ':' + #profile + ':' + #label")
    public Map<String, String> getConfigProperties(String application, String profile, String label) {
        log.info("Loading config from database for app:{}, profile:{}, label:{}", application, profile, label);

        List<ConfigProperty> properties = configPropertyRepo
                .findByApplicationAndProfileAndLabel(application, profile, label);

        Map<String, String> configMap = properties.stream()
                .collect(Collectors.toMap(
                        ConfigProperty::getPropertyKey,
                        ConfigProperty::getPropertyValue
                ));

        log.info("Loaded {} properties from database", configMap.size());
        return configMap;
    }

    public void clearCache(String application, String profile, String label) {
        String cacheKey = generateCacheKey(application, profile, label);
        log.info("Clearing cache for key: {}", cacheKey);

        // Clear from Spring Cache
        Cache cache = cacheManager.getCache("config-cache");
        if (cache != null) {
            cache.evict(application + ":" + profile + ":" + label);
        }

        // Clear from Redis directly (as backup)
        redisTemplate.delete(cacheKey);

        log.info("Cache cleared for app:{}, profile:{}, label:{}", application, profile, label);
    }

    public void clearAllCache(String application, String profile) {
        log.info("Clearing all cache for app:{}, profile:{}", application, profile);

        // Clear Spring Cache
        Cache cache = cacheManager.getCache("config-cache");
        if (cache != null) {
            cache.clear();
        }

        // Clear Redis cache with pattern
        String pattern = generateCacheKey(application, profile, "*");
        Set<String> keys = redisTemplate.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
            log.info("Cleared {} cache entries", keys.size());
        }
    }

    public void refreshCache(String application, String profile, String label) {
        log.info("Refreshing cache for app:{}, profile:{}, label:{}", application, profile, label);

        // Clear existing cache
        clearCache(application, profile, label);

        // Load fresh data
        Map<String, String> freshData = getConfigProperties(application, profile, label);

        log.info("Cache refreshed with {} properties", freshData.size());
    }

}
