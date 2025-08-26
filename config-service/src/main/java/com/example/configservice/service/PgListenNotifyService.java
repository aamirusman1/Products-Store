package com.example.configservice.service;

import com.example.configservice.environment.DatabaseEnvironmentRepository;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.postgresql.PGConnection;
import org.postgresql.PGNotification;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.bus.event.RefreshRemoteApplicationEvent;
import org.springframework.cloud.endpoint.event.RefreshEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;

@Component
public class PgListenNotifyService {
    private final DatabaseEnvironmentRepository envRepo;

    private final RestClient restClient;

    @Value("${spring.datasource.url}")      private String url;
    @Value("${spring.datasource.username}") private String user;
    @Value("${spring.datasource.password}") private String pass;

    private Connection conn;
    private volatile boolean running = false;
    private Thread thread;

    public PgListenNotifyService(DatabaseEnvironmentRepository envRepo, RestClient restClient) {
        this.envRepo = envRepo;
        this.restClient = restClient;
    }

    @PostConstruct
    public void start() {
        running = true;
        thread = new Thread(this::loop, "pg-listen-config-changes");
        thread.setDaemon(true);
        thread.start();
    }

    private void loop() {
        try {
            conn = DriverManager.getConnection(url, user, pass);
            conn.setAutoCommit(true);
            try (Statement st = conn.createStatement()) {
                st.execute("LISTEN config_changes");
            }
            PGConnection pg = conn.unwrap(PGConnection.class);

            while (running) {
                // Wait a bit to receive notifications
                // There is no blocking wait in the JDBC driver; we can poll.
                Thread.sleep(Duration.ofSeconds(1).toMillis());

                PGNotification[] notifications = pg.getNotifications();
                if (notifications == null) continue;

                for (PGNotification n : notifications) {
                    String payload = n.getParameter();           // "application|profile|label"
                    System.out.println("Success: Config change detected: " + payload);
                    //caching
                    //clear cache
                    //select all config details
                    //new data in cache
                    String[] parts = payload.split("\\|", 3);
                    String app = parts.length > 0 ? parts[0] : "";
                    String prof = parts.length > 1 ? parts[1] : "";
                    String lbl = parts.length > 2 ? parts[2] : "";



                    // Call busrefresh endpoint using RestClient
                    try {
                        restClient.post()
                                .uri("/actuator/busrefresh")
                                .retrieve()
                                .body(String.class);
                        System.out.println("Success: /actuator/busrefresh called successfully via RestClient");
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
            }
        } catch (Exception e) {
            // log and let Spring restart app or use a backoff/retry strategy
            e.printStackTrace();
        } finally {
            closeQuietly();
        }
    }

    @PreDestroy
    public void stop() {
        running = false;
        if (thread != null) thread.interrupt();
        closeQuietly();
    }

    private void closeQuietly() {
        try { if (conn != null) conn.close(); } catch (Exception ignored) {}
    }
}

//NOTES:
//This service continuously listens to Postgres LISTEN/NOTIFY events without blocking the main Spring Boot thread.
