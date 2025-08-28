package com.example.configservice.repository;

import com.example.configservice.entity.ConfigProperty;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConfigPropertyRepo extends JpaRepository<ConfigProperty,Long> {

    List<ConfigProperty> findByApplicationAndProfileAndLabel(String application, String profile, String label);

    List<ConfigProperty> findByApplicationAndProfile(String application, String profile);

    List<ConfigProperty> findByApplication(String application);
}
