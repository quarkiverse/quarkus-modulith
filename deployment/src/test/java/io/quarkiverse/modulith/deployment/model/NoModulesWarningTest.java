package io.quarkiverse.modulith.deployment.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.logging.LogRecord;

import jakarta.inject.Inject;

import org.jboss.logmanager.Level;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.core.ApplicationModuleIdentifiers;
import io.quarkiverse.modulith.deployment.fixtures.model.flat.Lonely;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * Spring Modulith warns "No application modules detected!" when it bootstraps the model of an application without
 * modules. The build does, once.
 */
public class NoModulesWarningTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClass(Lonely.class))
            .overrideConfigKey("quarkus.modulith.base-package", Lonely.class.getPackageName())
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .setLogRecordPredicate(it -> it.getLoggerName().equals(ModelLoggingTest.PROCESSOR)
                    && it.getLevel().intValue() >= Level.WARN.intValue())
            .assertLogRecords(records -> assertThat(records).extracting(NoModulesWarningTest::message)
                    .containsExactly("No application modules detected! By default the modules are the direct"
                            + " sub-packages of the base package, which is " + Lonely.class.getPackageName() + "."));

    @Inject
    ApplicationModuleIdentifiers identifiers;

    @Test
    void warnsOnceAndHasNoModuleIdentifiers() {
        // act
        long count = identifiers.stream().count();

        // assert
        assertThat(count).isZero();
    }

    private static String message(LogRecord record) {
        return String.format(record.getMessage(), record.getParameters());
    }
}
