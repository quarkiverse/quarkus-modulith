package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.core.EventTypes;
import io.quarkiverse.modulith.events.deployment.guard.Invoiced;
import io.quarkiverse.modulith.events.deployment.guard.Unlistened;
import io.quarkus.test.QuarkusExtensionTest;

public class UnrestrictedEventTypesTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackage(Invoiced.class.getPackage()))
            .overrideConfigKey("quarkus.modulith.base-package", Invoiced.class.getPackageName())
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideRuntimeConfigKey("quarkus.modulith.events.serialization.restrict-types", "false");

    @Test
    void loadsATypeNoListenerTakesWhenTheRestrictionIsOff() {
        // arrange
        String type = Unlistened.class.getName();

        // act
        Class<?> loaded = EventTypes.load(new UUID(0, 42), type);

        // assert
        assertThat(loaded).isEqualTo(Unlistened.class);
    }
}
