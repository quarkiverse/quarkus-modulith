package io.quarkiverse.modulith.moments.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.moments.deployment.fixtures.OwnProperties;
import io.quarkiverse.modulith.moments.support.Granularity;
import io.quarkiverse.modulith.moments.support.Moments;
import io.quarkiverse.modulith.moments.support.MomentsProperties;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The {@code MomentsProperties} bean of the extension is a default bean, so the one an application produces wins
 * instead of making the resolution ambiguous.
 */
class OwnPropertiesTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(OwnProperties.class))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.http.test-port", "0")
            .overrideConfigKey("quarkus.modulith.moments.granularity", "seconds");

    @Inject
    MomentsProperties properties;

    @Inject
    Moments moments;

    @Test
    void usesThePropertiesOfTheApplication() {
        // act
        Granularity granularity = properties.getGranularity();

        // assert
        assertThat(granularity).isEqualTo(Granularity.DAYS);
        assertThat(moments.getTasksToBeScheduled()).hasSize(1);
    }
}
