package io.quarkiverse.modulith.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.quarkiverse.modulith.core.ModelData.ModuleData;
import io.quarkiverse.modulith.core.data.DependencyData;
import io.quarkiverse.modulith.core.data.EventSourceData;
import io.quarkiverse.modulith.core.data.EventTypeData;
import io.quarkiverse.modulith.core.fixtures.shop.ShopApplication;
import io.quarkiverse.modulith.core.fixtures.shop.catalog.internal.Stock;
import io.quarkiverse.modulith.core.par.jmolecules.JmoleculesApplication;
import io.quarkiverse.modulith.core.util.ApplicationModulesExporter;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class EqualityTest {

    static final ApplicationModules SHOP = ApplicationModules.of(ShopApplication.class, ClassLocations.TESTS);
    static final String INCLUDE_TEST_CLASSES = "quarkus.modulith.verification.include-test-classes";

    static ApplicationModule module(String name) {
        return SHOP.getModuleByName(name).orElseThrow();
    }

    static ApplicationModuleDependency dependency(int index) {
        return module("order").getDirectDependencies(SHOP).stream().skip(index).findFirst().orElseThrow();
    }

    @AfterEach
    void clearProperties() {
        System.clearProperty(INCLUDE_TEST_CLASSES);
    }

    @Test
    void comparesModulesByIdentifierAndBasePackage() {
        // arrange
        ApplicationModule order = module("order");

        // act
        ApplicationModule copy = Modules.module("order", order.getBasePackage());

        // assert
        assertThat(order).isEqualTo(copy).hasSameHashCodeAs(copy).isNotEqualTo(Modules.module("order", "other"));
    }

    @Test
    void tellsRootModulesFromModules() {
        // arrange
        ApplicationModule order = module("order");

        // act
        ApplicationModule root = new ApplicationModule(new ModuleData("order", "", order.getBasePackage(), false, false,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of()), Map.of(), true);

        // assert
        assertThat(order).isNotEqualTo(root).isNotEqualTo(SHOP.getModuleForPackage(ShopModelTest.BASE).orElseThrow());
    }

    @Test
    void findsTheModuleOfAJavaType() {
        // arrange
        JavaType stock = Types.publicType(Stock.class.getName());

        // act
        boolean contained = SHOP.contains(stock);

        // assert
        assertThat(contained).isTrue();
        assertThat(SHOP.getModuleByType(stock).map(ApplicationModule::getName)).hasValue("catalog");
    }

    @ParameterizedTest
    @CsvSource({ "catalog.Unknown,true", "catalog.pricing.PriceList,false", "order.Unknown,false" })
    void decidesWhetherAModuleCouldContainAType(String type, boolean possible) {
        // act
        boolean result = module("catalog").couldContain(ShopModelTest.BASE + "." + type);

        // assert
        assertThat(result).isEqualTo(possible);
    }

    @Test
    void findsNoViolationsWithoutJMoleculesRules() {
        // act
        Violations violations = SHOP.detectViolations(VerificationOptions.defaults(false));

        // assert
        assertThat(violations.hasViolations()).isFalse();
    }

    @Test
    void declaresNoSystemNameWithoutModulithType() {
        // act
        ModulithMetadata metadata = ApplicationModules.of("io.quarkiverse.modulith.core.fixtures.scan",
                ClassLocations.ALL).getMetadata();

        // assert
        assertThat(metadata.getSystemName()).isEmpty();
    }

    @Test
    void recordsJMoleculesEventsWithoutSources() {
        // arrange
        ApplicationModules modules = ApplicationModules.of(JmoleculesApplication.class, ClassLocations.ALL);

        // act
        List<EventType> events = modules.getModuleByName("delivery").orElseThrow().getPublishedEventTypes();

        // assert
        assertThat(events).singleElement().satisfies(it -> assertThat(it.hasSources()).isFalse());
    }

    @Test
    void describesDependencies() {
        // act
        String described = dependency(0).toString();

        // assert
        assertThat(described).isEqualTo("Component i.q.m.c.f.s.o.OrderManagement using i.q.m.c.f.s.c.a.Products");
    }

    @Test
    void comparesDependenciesByDataAndTarget() {
        // act
        ApplicationModuleDependency again = dependency(0);

        // assert
        assertThat(dependency(0)).isEqualTo(again).hasSameHashCodeAs(again).isNotEqualTo(dependency(1))
                .isNotEqualTo("dependency");
        assertThat(new DefaultApplicationModuleDependency(new DependencyData("a", "b", "DEFAULT", "", ""), null, null,
                module("kernel"))).isNotEqualTo(new DefaultApplicationModuleDependency(
                        new DependencyData("a", "b", "DEFAULT", "", ""), null, null, module("catalog")));
    }

    @Test
    void rendersEmptyDependencies() {
        // act
        ApplicationModuleDependencies entities = module("order").getDirectDependencies(SHOP)
                .withType(DependencyType.ENTITY);

        // assert
        assertThat(entities).hasToString("[]");
    }

    @Test
    void comparesBeansByTypeAndModule() {
        // arrange
        ModuleBean products = module("catalog").getBeans().get(0);

        // act
        boolean equalToOtherModule = products.equals(new ModuleBean(products.getType(), module("order")));

        // assert
        assertThat(equalToOtherModule).isFalse();
        assertThat(products).isNotEqualTo(module("catalog").getBeans().get(1)).isNotEqualTo("bean")
                .isEqualTo(new ModuleBean(products.getType(), module("catalog")));
    }

    @Test
    void comparesAllowedDependenciesByTarget() {
        // act
        AllowedDependencies dependencies = module("order").getAllowedDependencies(SHOP);

        // assert
        assertThat(dependencies).extracting(AllowedDependency::toString).containsExactly("kernel", "catalog :: api");
        List<AllowedDependency> allowed = dependencies.stream().toList();
        assertThat(allowed.get(0)).isEqualTo(AllowedDependency.to(module("kernel")))
                .hasSameHashCodeAs(AllowedDependency.to(module("kernel"))).isNotEqualTo(allowed.get(1))
                .isNotEqualTo(AllowedDependency.to(module("order"))).isNotEqualTo("kernel");
    }

    @ParameterizedTest
    @CsvSource({ "catalog::*,catalog::**", "catalog,catalog::api", "catalog::api,catalog::*" })
    void tellsWildcardsAndInterfacesApart(String left, String right) {
        // act
        AllowedDependencies dependencies = AllowedDependencies.of(module("order"), left, SHOP);

        // assert
        assertThat(dependencies).isNotEqualTo(AllowedDependencies.of(module("order"), right, SHOP));
    }

    @Test
    void expandsTheWildcardIntoTheNamedInterfaces() {
        // act
        AllowedDependencies all = AllowedDependencies.of(module("order"), "catalog::*", SHOP);

        // assert
        assertThat(all).extracting(AllowedDependency::toString).containsExactly("catalog :: api", "catalog :: spi");
        assertThat(all).hasToString("catalog :: api, catalog :: spi");
        assertThat(all.isClosed()).isTrue();
        assertThat(all).extracting(it -> it.getTargetNamedInterface().map(NamedInterface::getName))
                .containsExactly(Optional.of("api"), Optional.of("spi"));
        assertThat(all.isAllowedDependency(Types.publicType(ShopModelTest.BASE + ".catalog.Catalog"))).isFalse();
        assertThat(all.isAllowedDependency(Types.publicType(ShopModelTest.BASE + ".catalog.api.Products"))).isTrue();
    }

    @Test
    void expandsTheDoubleWildcardIntoEverythingAModuleExposes() {
        // act
        AllowedDependencies everything = AllowedDependencies.of(module("order"), "catalog :: **", SHOP);

        // assert
        assertThat(everything).extracting(AllowedDependency::toString).containsExactly("catalog", "catalog :: api",
                "catalog :: spi");
        assertThat(everything.stream().findFirst().flatMap(AllowedDependency::getTargetNamedInterface))
                .hasValueSatisfying(it -> assertThat(it.isUnnamed()).isTrue());
        assertThat(everything.isAllowedDependency(Types.publicType(ShopModelTest.BASE + ".catalog.Catalog"))).isTrue();
        assertThat(everything.isAllowedDependency(Types.publicType(Stock.class.getName()))).isFalse();
    }

    @Test
    void allowsNothingThroughTheWildcardOfAModuleWithoutNamedInterfaces() {
        // act
        AllowedDependencies none = AllowedDependencies.of(module("order"), "inventory::*", SHOP);

        // assert
        assertThat(none).isEmpty();
        assertThat(none.isClosed()).isTrue();
        assertThat(none).hasToString("none").isEqualTo(AllowedDependencies.NONE);
        assertThat(none.isAllowedDependency(Types.publicType(ShopModelTest.BASE + ".inventory.StockRecords"))).isFalse();
        assertThat(AllowedDependencies.of(module("order"), "inventory::**", SHOP)).extracting(AllowedDependency::toString)
                .containsExactly("inventory");
    }

    @Test
    void addsAllowedDependenciesOnce() {
        // arrange
        AllowedDependencies api = AllowedDependencies.of(module("order"), "catalog::api", SHOP);
        AllowedDependencies everything = AllowedDependencies.of(module("order"), "catalog::**", SHOP);

        // act
        AllowedDependencies combined = api.and(everything).and(List.of(AllowedDependency.to(module("kernel"))));

        // assert
        assertThat(combined).extracting(AllowedDependency::toString).containsExactly("catalog :: api", "catalog",
                "catalog :: spi", "kernel");
        assertThat(combined.isClosed()).isTrue();
        assertThat(api).extracting(AllowedDependency::toString).containsExactly("catalog :: api");
    }

    @Test
    void closesOpenDependenciesWhenAddingToThem() {
        // arrange
        AllowedDependencies open = module("inventory").getAllowedDependencies(SHOP);

        // act
        AllowedDependencies closed = open.and(List.of());

        // assert
        assertThat(open.isClosed()).isFalse();
        assertThat(closed.isClosed()).isTrue();
        assertThat(closed).isEmpty();
    }

    @Test
    void rejectsMissingAllowedDependencies() {
        // arrange
        AllowedDependencies api = AllowedDependencies.of(module("order"), "catalog::api", SHOP);
        List<AllowedDependency> withNull = new ArrayList<>();
        withNull.add(null);

        // act & assert
        assertThatNullPointerException().isThrownBy(() -> api.and(null))
                .withMessage("AllowedDependencies must not be null!");
        assertThatNullPointerException().isThrownBy(() -> api.and(withNull))
                .withMessage("AllowedDependency must not be null!");
    }

    @Test
    void readsTheMetadataOfAPackage() {
        // arrange
        System.setProperty(INCLUDE_TEST_CLASSES, "true");

        // act
        ModulithMetadata metadata = ModulithMetadata.of(ShopModelTest.BASE);

        // assert
        assertThat(metadata.getSystemName()).hasValue("Shop");
        assertThat(metadata.getSource()).isEqualTo(ShopApplication.class.getName());
        assertThat(metadata.getBasePackages()).containsExactly(ShopModelTest.BASE);
        assertThat(metadata.getSharedModuleIdentifiers()).containsExactly(ApplicationModuleIdentifier.of("kernel"));
    }

    @Test
    void readsTheDefaultMetadataOfAPackageWithoutModulithType() {
        // arrange
        System.setProperty(INCLUDE_TEST_CLASSES, "true");
        String scan = "io.quarkiverse.modulith.core.fixtures.scan";

        // act
        ModulithMetadata metadata = ModulithMetadata.of(scan);

        // assert
        assertThat(metadata.getSystemName()).isEmpty();
        assertThat(metadata.getSource()).isEqualTo(scan);
        assertThat(metadata.getBasePackages()).containsExactly(scan);
        assertThat(metadata.getSharedModuleIdentifiers()).isEmpty();
        assertThat(metadata.useFullyQualifiedModuleNames()).isFalse();
    }

    @Test
    void rejectsAMissingPackageForTheMetadata() {
        // act & assert
        assertThatNullPointerException().isThrownBy(() -> ModulithMetadata.of((String) null))
                .withMessage("Java package must not be null!");
    }

    @Test
    void comparesEventTypesByTypeAndSources() {
        // arrange
        EventSourceData source = new EventSourceData("a.Publisher", "publish", true);
        EventType event = new EventType(Types.publicType("a.Event"), new EventTypeData("a.Event", List.of(source)));

        // act
        EventType same = new EventType(Types.publicType("a.Event"), new EventTypeData("a.Event", List.of(source)));

        // assert
        assertThat(event).isEqualTo(same).hasSameHashCodeAs(same)
                .isNotEqualTo(new EventType(Types.publicType("a.Other"), new EventTypeData("a.Other", List.of(source))))
                .isNotEqualTo(new EventType(Types.publicType("a.Event"), new EventTypeData("a.Event", List.of())))
                .isNotEqualTo(new EventType(Types.publicType("a.Event"), new EventTypeData("a.Event",
                        List.of(new EventSourceData("a.Publisher", "other", true)))))
                .isNotEqualTo("a.Event");
        assertThat(new EventType(null, new EventTypeData("a.Event", List.of(source))))
                .isEqualTo(new EventType(null, new EventTypeData("a.Event", List.of(source)))).isNotEqualTo(event);
    }

    @Test
    void comparesEventSourcesByTheirPlace() {
        // arrange
        EventSourceData data = new EventSourceData("a.Publisher", "publish", true);

        // act
        AccessSource source = new AccessSource(data);

        // assert
        assertThat(source).isEqualTo(new AccessSource(data)).hasSameHashCodeAs(new AccessSource(data))
                .isNotEqualTo(new AccessSource(new EventSourceData("a.Publisher", "publish", false)))
                .isNotEqualTo("a.Publisher.publish");
    }

    @Test
    void comparesAllowedDependenciesOfModules() {
        // act
        AllowedDependencies order = module("order").getAllowedDependencies(SHOP);

        // assert
        assertThat(order).isNotEqualTo(module("inventory").getAllowedDependencies(SHOP));
    }

    @Test
    void contributesNoModulesByDefault() {
        // act
        List<ApplicationModuleSource> sources = new RootOnlyFactory().getApplicationModuleSources(it -> null, false)
                .toList();

        // assert
        assertThat(sources).isEmpty();
    }

    @Test
    @ResourceLock(Resources.SYSTEM_OUT)
    void printsTheExportToStandardOutput() throws Exception {
        // arrange
        System.setProperty(INCLUDE_TEST_CLASSES, "true");
        String expected = new ApplicationModulesExporter(ApplicationModules.of(ShopModelTest.BASE)).toFullJson();
        PrintStream original = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        // act
        System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
        try {
            ApplicationModulesExporter.main(new String[] { ShopModelTest.BASE });
        } finally {
            System.setOut(original);
        }

        // assert
        assertThat(output.toString(StandardCharsets.UTF_8)).isEqualTo(expected + System.lineSeparator())
                .startsWith("{ \"catalog\" : {");
    }
}
