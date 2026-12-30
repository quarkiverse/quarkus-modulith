package io.quarkiverse.modulith.core.par.jmolecules.sales;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

import org.jmolecules.event.annotation.DomainEvent;

/**
 * Composed with {@code @DomainEvent}.
 */
@DomainEvent
@Retention(RetentionPolicy.RUNTIME)
public @interface Milestone {
}
