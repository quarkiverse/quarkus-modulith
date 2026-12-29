package io.quarkiverse.modulith.flyway.runtime;

import java.util.List;

import io.quarkus.arc.BeanCreator;
import io.quarkus.arc.SyntheticCreationalContext;

/**
 * Creates the synthetic {@link FlywayModules} bean from the module lists the build passes as the {@code modules} and
 * {@code all} parameters.
 */
public class FlywayModulesCreator implements BeanCreator<FlywayModules> {

    public static final String MODULES = "modules";
    public static final String ALL = "all";

    @Override
    public FlywayModules create(SyntheticCreationalContext<FlywayModules> context) {
        return new FlywayModules(List.of((String[]) context.getParams().get(MODULES)),
                List.of((String[]) context.getParams().get(ALL)));
    }
}
