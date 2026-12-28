package io.quarkiverse.modulith.deployment.fixtures.model.springinit.alpha;

import jakarta.enterprise.context.ApplicationScoped;

import org.springframework.modulith.ApplicationModuleInitializer;

import io.quarkiverse.modulith.deployment.fixtures.model.springinit.Calls;
import io.quarkiverse.modulith.deployment.fixtures.model.springinit.beta.BetaInitializer;

/**
 * Depends on the beta module, so it runs after the initializers of that module.
 */
@ApplicationScoped
public class AlphaInitializer implements ApplicationModuleInitializer {

    BetaInitializer beta;

    @Override
    public void initialize() {
        Calls.CALLS.add("alpha");
    }
}
