package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.core.EventTypes;
import io.quarkiverse.modulith.events.deployment.guard.Invoiced;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * An application that excludes the guard bean reads no stored event, instead of reading every type.
 */
public class ExcludedEventTypeGuardTest {

    static final UUID PUBLICATION = new UUID(0, 42);

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackage(Invoiced.class.getPackage()))
            .overrideConfigKey("quarkus.modulith.base-package", Invoiced.class.getPackageName())
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.arc.exclude-types", "io.quarkiverse.modulith.events.runtime.EventTypeGuard");

    @Test
    void failsClosedWithoutTheGuard() {
        // arrange
        String type = Invoiced.class.getName();

        // act & assert
        assertThatThrownBy(() -> EventTypes.load(PUBLICATION, type))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read event publication " + PUBLICATION + " of type " + type
                        + ": the bean io.quarkiverse.modulith.events.runtime.EventTypeGuard is not part of the"
                        + " application, do not exclude it");
    }
}
