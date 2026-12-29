package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.core.EventTypes;
import io.quarkiverse.modulith.events.deployment.guard.Invoiced;
import io.quarkiverse.modulith.events.deployment.guard.Unlistened;
import io.quarkus.test.QuarkusExtensionTest;

public class AdditionalEventTypesTest {

    static final UUID PUBLICATION = new UUID(0, 42);

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackage(Invoiced.class.getPackage()))
            .overrideConfigKey("quarkus.modulith.base-package", Invoiced.class.getPackageName())
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideRuntimeConfigKey("quarkus.modulith.events.serialization.additional-types",
                    Unlistened.class.getName() + ",java.lang.CharSequence");

    @Test
    void loadsAdditionalTypesAndTheirSubtypesBesidesTheListenedOnes() {
        // act
        Class<?> additional = EventTypes.load(PUBLICATION, Unlistened.class.getName());
        Class<?> subtype = EventTypes.load(PUBLICATION, String.class.getName());
        Class<?> listened = EventTypes.load(PUBLICATION, Invoiced.class.getName());

        // assert
        assertThat(additional).isEqualTo(Unlistened.class);
        assertThat(subtype).isEqualTo(String.class);
        assertThat(listened).isEqualTo(Invoiced.class);
    }

    @Test
    void stillRejectsOtherTypes() {
        // act & assert
        assertThatThrownBy(() -> EventTypes.load(PUBLICATION, "java.lang.ProcessBuilder"))
                .isInstanceOf(IllegalStateException.class);
    }
}
