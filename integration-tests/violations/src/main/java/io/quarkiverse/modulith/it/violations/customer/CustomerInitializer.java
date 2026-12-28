package io.quarkiverse.modulith.it.violations.customer;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.springframework.modulith.ApplicationModuleInitializer;

import io.quarkiverse.modulith.it.violations.Initializations;

/**
 * Implements Spring Modulith's interface, while {@code BillingInitializer} implements the deprecated Quarkus Modulith
 * one, so the application runs both kinds.
 */
@ApplicationScoped
public class CustomerInitializer implements ApplicationModuleInitializer {

    private final Initializations initializations;

    @Inject
    public CustomerInitializer(Initializations initializations) {
        this.initializations = initializations;
    }

    @Override
    public void initialize() {
        initializations.ran("customer");
    }
}
