package org.springframework.modulith.events;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Stands in for Spring Modulith's annotation, which the build and the runtime read by name. The real one lives in
 * {@code spring-modulith-events-api}, which needs Spring Framework, and marks its attributes as aliases of each other.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Externalized {

    String value() default "";

    String target() default "";
}
