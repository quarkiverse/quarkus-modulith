package io.quarkiverse.modulith.core.fixtures.meta;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Carries {@link Tag} as a meta-annotation.
 */
@Tag("composed")
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PACKAGE)
public @interface Composed {
}
