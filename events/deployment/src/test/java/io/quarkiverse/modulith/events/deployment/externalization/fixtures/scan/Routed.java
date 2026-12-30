package io.quarkiverse.modulith.events.deployment.externalization.fixtures.scan;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

@Retention(RetentionPolicy.RUNTIME)
public @interface Routed {

    String topic() default "routed::{event.id}";

    String fallback() default "";

    int partitions() default 1;
}
