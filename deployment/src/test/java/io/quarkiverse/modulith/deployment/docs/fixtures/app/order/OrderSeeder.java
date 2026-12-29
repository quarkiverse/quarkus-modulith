package io.quarkiverse.modulith.deployment.docs.fixtures.app.order;

import jakarta.enterprise.context.ApplicationScoped;

import org.springframework.modulith.ApplicationModuleInitializer;

@ApplicationScoped
public class OrderSeeder implements ApplicationModuleInitializer {

    @Override
    public void initialize() {
    }
}
