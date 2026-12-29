package io.quarkiverse.modulith.events.jobrunr.runtime;

import java.util.List;

import io.quarkus.arc.BeanCreator;
import io.quarkus.arc.SyntheticCreationalContext;

/**
 * Creates the {@link ExternalizableEventTypes} from the type names the build computed.
 */
public class ExternalizableEventTypesCreator implements BeanCreator<ExternalizableEventTypes> {

    /**
     * The parameter that carries the names of the allowed event types.
     */
    public static final String TYPES = "types";

    @Override
    public ExternalizableEventTypes create(SyntheticCreationalContext<ExternalizableEventTypes> context) {
        return new ExternalizableEventTypes(List.of((String[]) context.getParams().get(TYPES)));
    }
}
