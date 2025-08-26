package com.example.configservice.environment;

import com.example.configservice.entity.ConfigProperty;
import com.example.configservice.repository.ConfigPropertyRepo;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cloud.config.environment.Environment;
import org.springframework.cloud.config.environment.PropertySource;
import org.springframework.cloud.config.server.environment.EnvironmentRepository;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Properties;

@Component
public class DatabaseEnvironmentRepository implements EnvironmentRepository {

    private final ConfigPropertyRepo repo;

    public DatabaseEnvironmentRepository(ConfigPropertyRepo repo) {
        this.repo = repo;
    }

    @Override
    public Environment findOne(String application, String profile, String label) {
        // If no label given, default to "master"
        if (label == null || label.isEmpty()) {
            label = "master";
        }

        Environment environment = new Environment(application, profile, label, null, null);

        List<ConfigProperty> props =
                repo.findByApplicationAndProfileAndLabel(application, profile, label);

        Properties properties = new Properties();
        for (ConfigProperty prop : props) {
            properties.put(prop.getPropertyKey(), prop.getPropertyValue());
        }

        environment.add(new PropertySource("database", properties));
        return environment;
    }


}
