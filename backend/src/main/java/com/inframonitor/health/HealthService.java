package com.inframonitor.health;

import org.springframework.stereotype.Service;

@Service
public class HealthService {
    private final HealthRepository repository;

    public HealthService(HealthRepository repository) {
        this.repository = repository;
    }

    public void checkConnection() {
        repository.checkConnection();
    }
}
