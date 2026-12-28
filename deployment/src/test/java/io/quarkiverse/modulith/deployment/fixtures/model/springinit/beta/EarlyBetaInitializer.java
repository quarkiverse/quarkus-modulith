package io.quarkiverse.modulith.deployment.fixtures.model.springinit.beta;

import jakarta.annotation.PreDestroy;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.Dependent;

import org.springframework.modulith.ApplicationModuleInitializer;

import io.quarkiverse.modulith.deployment.fixtures.model.springinit.Calls;

@Dependent
@Priority(-1)
public class EarlyBetaInitializer implements ApplicationModuleInitializer {

    @Override
    public void initialize() {
        Calls.CALLS.add("early beta");
    }

    @PreDestroy
    void destroy() {
        Calls.CALLS.add("early beta destroyed");
    }
}
