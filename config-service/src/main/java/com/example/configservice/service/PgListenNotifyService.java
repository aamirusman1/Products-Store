package com.example.configservice.service;

import com.example.configservice.environment.DatabaseEnvironmentRepository;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.postgresql.PGConnection;
import org.postgresql.PGNotification;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cloud.bus.event.RefreshRemoteApplicationEvent;
import org.springframework.cloud.endpoint.event.RefreshEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;

@Slf4j
@Component
public class PgListenNotifyService {
    private final DatabaseEnvironmentRepository envRepo;
    private final RestClient restClient;
    private final ConfigCacheService configCacheService;
    private final CacheManager cacheManager;

    @Value("${spring.datasource.url}")      private String url;
    @Value("${spring.datasource.username}") private String user;
    @Value("${spring.datasource.password}") private String pass;

    private Connection conn;
    private volatile boolean running = false;
    private Thread thread;

    public PgListenNotifyService(DatabaseEnvironmentRepository envRepo, RestClient restClient, ConfigCacheService configCacheService, CacheManager cacheManager) {
        this.envRepo = envRepo;
        this.restClient = restClient;
        this.configCacheService = configCacheService;
        this.cacheManager = cacheManager;
    }

    @PostConstruct
    public void start() {
        running = true;
        thread = new Thread(this::loop, "pg-listen-config-changes");
        thread.setDaemon(true);
        thread.start();
        log.info("PgListenNotifyService started successfully");
    }

    private void loop() {
        try {
            conn = DriverManager.getConnection(url, user, pass);
            conn.setAutoCommit(true);
            try (Statement st = conn.createStatement()) {
                st.execute("LISTEN config_changes");
                log.info("Listening for config_changes notifications");
            }
            PGConnection pg = conn.unwrap(PGConnection.class);

            while (running) {
                // Wait a bit to receive notifications
                Thread.sleep(Duration.ofSeconds(1).toMillis());

                PGNotification[] notifications = pg.getNotifications();
                if (notifications == null) continue;

                for (PGNotification n : notifications) {
                    handleConfigChangeNotification(n);
                }
            }
        } catch (InterruptedException e) {
            log.info("PgListenNotifyService interrupted");
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("Error in PgListenNotifyService loop", e);
        } finally {
            closeQuietly();
        }
    }

    private void handleConfigChangeNotification(PGNotification notification) {
        try {
            String payload = notification.getParameter();
            log.info("Config change detected: {}", payload);

            String[] parts = payload.split("\\|", 3);
            String app = parts.length > 0 ? parts[0] : "";
            String prof = parts.length > 1 ? parts[1] : "";
            String lbl = parts.length > 2 ? parts[2] : "master";

            // ✅ Clear + refresh cache
//            configCacheService.refreshCache(app, prof, lbl);

            // ✅ Evict from the outer configCache managed by EnvironmentRepository
            Cache cache = cacheManager.getCache("config-cache");
            if (cache != null) {
                String cacheKey = app + ":" + prof + ":" + (lbl != null ? lbl : "master");
                cache.evict(cacheKey);
                log.info("Evicted entry from configCache for key: {}", cacheKey);
            }

            // ❌ You no longer need this line. Removing this simplifies the logic.
            // configCacheService.refreshCache(app, prof, lbl);

            // Call bus refresh endpoint
            callBusRefreshEndpoint();

        } catch (Exception e) {
            log.error("Error handling config change notification", e);
        }

    }

//    private void clearCache(String cacheName) {
//        Cache cache = cacheManager.getCache(cacheName);
//        if (cache != null) {
//            cache.clear();
//            log.info("Cleared Redis cache: {}", cacheName);
//        }
//    }

    private void callBusRefreshEndpoint() {
        try {
            restClient.post()
                    .uri("/actuator/busrefresh")
                    .retrieve()
                    .body(String.class);
            log.info("Successfully called /actuator/busrefresh endpoint");
        } catch (Exception ex) {
            log.error("Failed to call /actuator/busrefresh endpoint", ex);
        }
    }

    @PreDestroy
    public void stop() {
        log.info("Stopping PgListenNotifyService");
        running = false;
        if (thread != null) {
            thread.interrupt();
        }
        closeQuietly();
    }

    private void closeQuietly() {
        try {
            if (conn != null && !conn.isClosed()) {
                conn.close();
                log.info("Database connection closed");
            }
        } catch (Exception e) {
            log.warn("Error closing database connection", e);
        }
    }
}

//NOTES:
//This service continuously listens to Postgres LISTEN/NOTIFY events without blocking the main Spring Boot thread.
