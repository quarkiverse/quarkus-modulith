package io.quarkiverse.modulith.events.deployment.externalization.fixtures.scan;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

@Routed(topic = "meta-routed", fallback = "{event.id}")
@Retention(RetentionPolicy.RUNTIME)
public @interface RoutedMeta {
}
