package io.quarkiverse.modulith.events.deployment.externalization.fixtures.scan;

/**
 * Carries the routing annotation on a method only, so it is no routed type.
 */
public class RoutedMember {

    @Routed(topic = "member")
    public String id() {
        return "m-1";
    }
}
