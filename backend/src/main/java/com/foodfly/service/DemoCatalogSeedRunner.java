package com.foodfly.service;

import com.foodfly.config.FoodFlyConfig;
import io.quarkus.runtime.StartupEvent;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

/**
 * Triggers idempotent Chennai demo catalog seeding on startup when enabled.
 */
@ApplicationScoped
public class DemoCatalogSeedRunner {

    @Inject
    FoodFlyConfig foodFlyConfig;

    @Inject
    DemoCatalogSeeder demoCatalogSeeder;

    void onStart(@Observes @Priority(2100) StartupEvent event) {
        if (!foodFlyConfig.demoSeed().enabled()) {
            return;
        }
        demoCatalogSeeder.seedCatalog();
    }
}
