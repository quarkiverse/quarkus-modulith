package io.quarkiverse.modulith.deployment.fixtures.model.spring.target;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.enterprise.context.ApplicationScoped;

import org.springframework.modulith.ApplicationModuleInitializer;

@ApplicationScoped
public class TargetInitializer implements ApplicationModuleInitializer {

    public static final List<String> CALLS = new CopyOnWriteArrayList<>();

    @Override
    public void initialize() {
        CALLS.add("target");
    }
}
