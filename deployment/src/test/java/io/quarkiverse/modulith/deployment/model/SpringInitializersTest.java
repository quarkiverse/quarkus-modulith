package io.quarkiverse.modulith.deployment.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.core.util.ApplicationModulesExporter;
import io.quarkiverse.modulith.deployment.fixtures.model.springinit.Calls;
import io.quarkiverse.modulith.runtime.initializer.InitializerOrder;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * Spring Modulith's {@code ApplicationModuleInitializer} beans run like the ones of the deprecated Quarkus Modulith
 * interface, which extends it: once each, in module order, then by priority.
 */
public class SpringInitializersTest {

    static final String INIT = "io.quarkiverse.modulith.deployment.fixtures.model.springinit";

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, INIT))
            .overrideConfigKey("quarkus.modulith.base-package", INIT)
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.modulith.export.enabled", "true");

    @Inject
    InitializerOrder order;

    @Test
    void runsSpringAndQuarkusInitializersOnceInModuleOrder() {
        // assert
        assertThat(Calls.CALLS).containsExactly("early beta", "early beta destroyed", "beta", "alpha");
    }

    @Test
    void ordersTheConcreteInitializersOfBothInterfacesAtBuildTime() {
        // act
        var classNames = order.classNames();

        // assert
        assertThat(classNames).containsExactly(INIT + ".beta.EarlyBetaInitializer", INIT + ".beta.BetaInitializer",
                INIT + ".alpha.AlphaInitializer");
    }

    @Test
    void exportsTheInitializersOfBothInterfaces() throws IOException {
        // arrange
        ClassLoader loader = Thread.currentThread().getContextClassLoader();

        // act
        String json;
        try (InputStream in = loader.getResourceAsStream(ApplicationModulesExporter.DEFAULT_LOCATION)) {
            json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        // assert
        assertThat(json).isEqualTo("{ \"beta\" : { \"displayName\" : \"Beta\", \"basePackage\" : \"" + INIT + ".beta\","
                + " \"nested\" : [], \"type\" : \"closed\", \"shared\" : false, \"namedInterfaces\" : { \"<<UNNAMED>>\" : [ \""
                + INIT + ".beta.AbstractBetaInitializer\", \"" + INIT + ".beta.BetaInitializer\", \"" + INIT
                + ".beta.EarlyBetaInitializer\" ] }, \"initializers\" : [ \"" + INIT + ".beta.BetaInitializer\", \"" + INIT
                + ".beta.EarlyBetaInitializer\" ], \"dependencies\" : [] }, \"alpha\" : { \"displayName\" : \"Alpha\","
                + " \"basePackage\" : \"" + INIT + ".alpha\", \"nested\" : [], \"type\" : \"closed\", \"shared\" : false,"
                + " \"namedInterfaces\" : { \"<<UNNAMED>>\" : [ \"" + INIT + ".alpha.AlphaInitializer\" ] },"
                + " \"initializers\" : [ \"" + INIT + ".alpha.AlphaInitializer\" ], \"allowedDependencies\" : [ \"beta\" ],"
                + " \"dependencies\" : [ { \"target\" : \"beta\", \"types\" : [ \"DEFAULT\" ] } ] } }");
    }
}
